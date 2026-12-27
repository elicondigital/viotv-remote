package dev.tvhome.remote.remote

import dev.tvhome.remote.data.SavedDevice
import dev.tvhome.remote.pairing.ClientCertificateStore
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import javax.net.ssl.SSLSocket

internal interface RemoteTransport {
    val inputStream: InputStream
    val outputStream: OutputStream
    val isClosed: Boolean
    fun close()
}

internal fun interface RemoteTransportFactory {
    fun open(device: SavedDevice): RemoteTransport
}

internal class SslRemoteTransport(
    private val socket: SSLSocket,
) : RemoteTransport {
    override val inputStream: InputStream
        get() = socket.inputStream
    override val outputStream: OutputStream
        get() = socket.outputStream
    override val isClosed: Boolean
        get() = socket.isClosed

    override fun close() {
        socket.close()
    }
}

internal class SslRemoteTransportFactory(
    private val certificates: ClientCertificateStore,
) : RemoteTransportFactory {
    override fun open(device: SavedDevice): RemoteTransport {
        val ssl = certificates.sslContext(device.serverCertSha256)
        val next = ssl.socketFactory.createSocket() as SSLSocket
        next.soTimeout = 20_000
        next.tcpNoDelay = true
        next.connect(InetSocketAddress(device.host, device.remotePort), 8_000)
        next.enabledProtocols = next.enabledProtocols.filter { it == "TLSv1.2" || it == "TLSv1.3" }.toTypedArray()
        next.startHandshake()
        return SslRemoteTransport(next)
    }
}
