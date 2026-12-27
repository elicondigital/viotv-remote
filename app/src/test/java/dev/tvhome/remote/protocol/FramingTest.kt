package dev.tvhome.remote.protocol

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class FramingTest {
    @Test
    fun varintRoundTripSmallAndLarge() {
        listOf(0L, 1L, 127L, 128L, 255L, 300L, 16_384L, 1_048_575L).forEach { value ->
            val encoded = Varint.encode(value)
            val (decoded, next) = Varint.read(encoded)
            assertEquals(value, decoded)
            assertEquals(encoded.size, next)
        }
    }

    @Test
    fun framesAndReadsSinglePayload() {
        val payload = "viotv-frame".toByteArray()
        val framed = VarintFraming.frame(payload)
        assertEquals(payload.size, framed[0].toInt())
        val read = VarintFraming.readFrame(ByteArrayInputStream(framed))
        assertArrayEquals(payload, read)
    }

    @Test
    fun writesLengthPrefixedFrame() {
        val payload = ByteArray(200) { it.toByte() }
        val out = ByteArrayOutputStream()
        VarintFraming.writeFrame(out, payload)
        val framed = out.toByteArray()
        val (length, header) = Varint.read(framed)
        assertEquals(200L, length)
        assertTrue(header > 1)
        assertArrayEquals(payload, framed.copyOfRange(header, framed.size))
    }

    @Test
    fun deframerHandlesSplitAndStickyPackets() {
        val first = VarintFraming.frame(byteArrayOf(1, 2, 3))
        val second = VarintFraming.frame(ByteArray(180) { 9 })
        val joined = first + second
        val deframer = FrameDeframer()
        val partA = deframer.feed(joined.copyOfRange(0, 2))
        assertTrue(partA.isEmpty())
        val partB = deframer.feed(joined.copyOfRange(2, first.size + 10))
        assertEquals(1, partB.size)
        assertArrayEquals(byteArrayOf(1, 2, 3), partB[0])
        val partC = deframer.feed(joined.copyOfRange(first.size + 10, joined.size))
        assertEquals(1, partC.size)
        assertEquals(180, partC[0].size)
        assertEquals(0, deframer.leftover().size)
    }
}
