package dev.tvhome.remote.protocol

import java.math.BigInteger
import java.security.MessageDigest
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey

object PairingSecret {
    private val PIN_REGEX = Regex("^[0-9A-Fa-f]{6}$")

    fun unsignedBytes(value: BigInteger): ByteArray {
        val raw = value.toByteArray()
        return if (raw.isNotEmpty() && raw[0] == 0.toByte()) {
            raw.copyOfRange(1, raw.size)
        } else {
            raw
        }
    }

    fun rsaParams(certificate: X509Certificate): Pair<ByteArray, ByteArray> {
        val key = certificate.publicKey as? RSAPublicKey
            ?: throw ProtocolException("Certificate public key is not RSA")
        return unsignedBytes(key.modulus) to unsignedBytes(key.publicExponent)
    }

    fun compute(
        clientModulus: ByteArray,
        clientExponent: ByteArray,
        serverModulus: ByteArray,
        serverExponent: ByteArray,
        pin: String,
    ): ByteArray {
        val normalized = normalizePin(pin)
        val nonce = hexToBytes(normalized.substring(2))
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(clientModulus)
        digest.update(clientExponent)
        digest.update(serverModulus)
        digest.update(serverExponent)
        digest.update(nonce)
        return digest.digest()
    }

    fun verifyChecksum(hash: ByteArray, pin: String): Boolean {
        val normalized = normalizePin(pin)
        val expected = normalized.substring(0, 2).toInt(16)
        val actual = hash[0].toInt() and 0xFF
        return actual == expected
    }

    fun computeAndVerify(
        clientModulus: ByteArray,
        clientExponent: ByteArray,
        serverModulus: ByteArray,
        serverExponent: ByteArray,
        pin: String,
    ): ByteArray {
        val hash = compute(clientModulus, clientExponent, serverModulus, serverExponent, pin)
        if (!verifyChecksum(hash, pin)) {
            throw ProtocolException("Pairing code checksum does not match")
        }
        return hash
    }

    fun normalizePin(pin: String): String {
        val cleaned = pin.trim().uppercase()
        if (!PIN_REGEX.matches(cleaned)) {
            throw ProtocolException("PIN must be 6 hexadecimal characters")
        }
        return cleaned
    }

    fun hexToBytes(hex: String): ByteArray {
        require(hex.length % 2 == 0) { "Hex string must have even length" }
        return ByteArray(hex.length / 2) { index ->
            hex.substring(index * 2, index * 2 + 2).toInt(16).toByte()
        }
    }
}
