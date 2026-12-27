package dev.tvhome.remote.pairing

import dev.tvhome.remote.protocol.PairingMessages
import dev.tvhome.remote.protocol.PairingSecret
import dev.tvhome.remote.protocol.PairingStatus
import dev.tvhome.remote.protocol.ProtocolException
import dev.tvhome.remote.protocol.VarintFraming
import java.io.InputStream
import java.net.InetSocketAddress
import java.security.cert.X509Certificate
import javax.net.ssl.SSLSocket

class PairingClient(
    private val certificates: ClientCertificateStore,
) {
    fun begin(host: String, port: Int = 6467, clientName: String = "VioTV"): PairingSession {
        val ssl = certificates.sslContext(pinnedFingerprint = null)
        val socket = ssl.socketFactory.createSocket() as SSLSocket
        socket.soTimeout = 12_000
        socket.connect(InetSocketAddress(host, port), 8_000)
        socket.enabledProtocols = socket.enabledProtocols.filter { it == "TLSv1.2" || it == "TLSv1.3" }.toTypedArray()
        socket.startHandshake()

        val output = socket.outputStream
        val input = socket.inputStream
        VarintFraming.writeFrame(output, PairingMessages.pairingRequest(clientName))
        expect(input, "pairing request ack") { it.hasRequestAck }
        VarintFraming.writeFrame(output, PairingMessages.options())
        expect(input, "pairing options") { it.hasOptions }
        VarintFraming.writeFrame(output, PairingMessages.configuration())
        expect(input, "configuration ack") { it.hasConfigurationAck }

        val serverCert = socket.session.peerCertificates.first() as X509Certificate
        return PairingSession(
            socket = socket,
            input = input,
            certificates = certificates,
            serverCertificate = serverCert,
        )
    }

    private fun expect(
        input: InputStream,
        step: String,
        predicate: (dev.tvhome.remote.protocol.ParsedPairingMessage) -> Boolean,
    ) {
        val parsed = PairingMessages.parse(VarintFraming.readFrame(input))
        if (parsed.status != PairingStatus.OK) {
            throw ProtocolException("TV rejected $step with status ${parsed.status}")
        }
        if (!predicate(parsed)) {
            throw ProtocolException("Unexpected pairing response during $step")
        }
    }
}

class PairingSession(
    private val socket: SSLSocket,
    private val input: InputStream,
    private val certificates: ClientCertificateStore,
    val serverCertificate: X509Certificate,
) : AutoCloseable {
    val serverFingerprint: String = certificates.fingerprintOf(serverCertificate)

    fun submitPin(pin: String) {
        val identity = certificates.ensure()
        val (clientMod, clientExp) = PairingSecret.rsaParams(identity.certificate)
        val (serverMod, serverExp) = PairingSecret.rsaParams(serverCertificate)
        val hash = PairingSecret.computeAndVerify(clientMod, clientExp, serverMod, serverExp, pin)
        VarintFraming.writeFrame(socket.outputStream, PairingMessages.secret(hash))
        val ack = PairingMessages.parse(VarintFraming.readFrame(input))
        if (ack.status == PairingStatus.BAD_SECRET) {
            throw ProtocolException("The TV rejected the pairing code")
        }
        if (ack.status != PairingStatus.OK || !ack.hasSecretAck) {
            throw ProtocolException("Pairing failed with status ${ack.status}")
        }
    }

    override fun close() {
        runCatching { socket.close() }
    }
}
