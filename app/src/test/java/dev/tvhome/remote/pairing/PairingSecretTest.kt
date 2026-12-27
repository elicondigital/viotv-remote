package dev.tvhome.remote.pairing

import dev.tvhome.remote.protocol.PairingSecret
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigInteger
import java.security.MessageDigest

class PairingSecretTest {
    @Test
    fun stripsLeadingZeroFromSignedBigIntegerBytes() {
        val modulus = BigInteger("FF" + "11".repeat(255), 16)
        val bytes = PairingSecret.unsignedBytes(modulus)
        assertEquals(256, bytes.size)
        assertEquals(0xFF.toByte(), bytes[0])
    }

    @Test
    fun sha256UsesClientThenServerParamsAndPinNonce() {
        val clientMod = byteArrayOf(0x11, 0x22, 0x33)
        val clientExp = byteArrayOf(0x01, 0x00, 0x01)
        val serverMod = byteArrayOf(0x44, 0x55)
        val serverExp = byteArrayOf(0x01, 0x00, 0x01)
        val pin = "A1B2C3"

        val expected = MessageDigest.getInstance("SHA-256").run {
            update(clientMod)
            update(clientExp)
            update(serverMod)
            update(serverExp)
            update(byteArrayOf(0xB2.toByte(), 0xC3.toByte()))
            digest()
        }
        val actual = PairingSecret.compute(clientMod, clientExp, serverMod, serverExp, pin)
        assertArrayEquals(expected, actual)
        assertEquals(32, actual.size)
    }

    @Test
    fun checksumUsesFirstPinByteAgainstHashPrefix() {
        val hash = ByteArray(32) { 0x5A }
        assertTrue(PairingSecret.verifyChecksum(hash, "5A9999"))
        assertFalse(PairingSecret.verifyChecksum(hash, "5B9999"))
    }

    @Test
    fun pinMustBeSixHexCharacters() {
        try {
            PairingSecret.normalizePin("12")
            throw AssertionError("expected failure")
        } catch (error: Exception) {
            assertTrue(error.message!!.contains("hexadecimal"))
        }
        assertEquals("A1B2C3", PairingSecret.normalizePin(" a1b2c3 "))
    }
}
