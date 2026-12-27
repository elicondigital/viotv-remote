package dev.tvhome.remote.protocol

import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream

object Varint {
    fun encode(value: Long): ByteArray {
        val out = ByteArrayOutputStream(10)
        write(out, value)
        return out.toByteArray()
    }

    fun write(out: OutputStream, value: Long) {
        var remaining = value
        while (true) {
            if (remaining and 0x7FL.inv() == 0L) {
                out.write(remaining.toInt())
                return
            }
            out.write(((remaining and 0x7F) or 0x80).toInt())
            remaining = remaining ushr 7
        }
    }

    fun read(input: InputStream): Long {
        var result = 0L
        var shift = 0
        while (shift < 64) {
            val b = input.read()
            if (b < 0) throw EOFException("Unexpected end of stream while reading varint")
            result = result or ((b.toLong() and 0x7F) shl shift)
            if (b and 0x80 == 0) return result
            shift += 7
        }
        throw ProtocolException("Varint is too long")
    }

    fun read(data: ByteArray, offset: Int = 0): Pair<Long, Int> {
        var result = 0L
        var shift = 0
        var index = offset
        while (shift < 64) {
            if (index >= data.size) throw ProtocolException("Truncated varint")
            val b = data[index].toInt() and 0xFF
            index++
            result = result or ((b.toLong() and 0x7F) shl shift)
            if (b and 0x80 == 0) return result to index
            shift += 7
        }
        throw ProtocolException("Varint is too long")
    }
}

object VarintFraming {
    const val MAX_FRAME_BYTES = 1_048_576

    fun frame(payload: ByteArray): ByteArray {
        val prefix = Varint.encode(payload.size.toLong())
        return prefix + payload
    }

    fun writeFrame(out: OutputStream, payload: ByteArray) {
        Varint.write(out, payload.size.toLong())
        out.write(payload)
        out.flush()
    }

    fun readFrame(input: InputStream): ByteArray {
        val length = Varint.read(input)
        if (length < 0 || length > MAX_FRAME_BYTES) {
            throw ProtocolException("Invalid frame length: $length")
        }
        val payload = ByteArray(length.toInt())
        var read = 0
        while (read < payload.size) {
            val n = input.read(payload, read, payload.size - read)
            if (n < 0) throw EOFException("Unexpected end of stream while reading frame")
            read += n
        }
        return payload
    }
}

class FrameDeframer {
    private val buffer = ArrayList<Byte>(256)

    fun feed(chunk: ByteArray): List<ByteArray> {
        for (b in chunk) buffer.add(b)
        val frames = mutableListOf<ByteArray>()
        while (true) {
            val decoded = tryDecodeLength() ?: break
            val (length, headerSize) = decoded
            if (length < 0 || length > VarintFraming.MAX_FRAME_BYTES) {
                throw ProtocolException("Invalid frame length: $length")
            }
            if (buffer.size < headerSize + length) break
            val payload = ByteArray(length)
            for (i in 0 until length) {
                payload[i] = buffer[headerSize + i]
            }
            repeat(headerSize + length) { buffer.removeAt(0) }
            frames += payload
        }
        return frames
    }

    fun leftover(): ByteArray = ByteArray(buffer.size) { buffer[it] }

    private fun tryDecodeLength(): Pair<Int, Int>? {
        var result = 0L
        var shift = 0
        var index = 0
        while (index < buffer.size && shift < 64) {
            val b = buffer[index].toInt() and 0xFF
            index++
            result = result or ((b.toLong() and 0x7F) shl shift)
            if (b and 0x80 == 0) return result.toInt() to index
            shift += 7
        }
        if (shift >= 64) throw ProtocolException("Varint is too long")
        return null
    }
}

class ProtocolException(message: String, cause: Throwable? = null) : Exception(message, cause)
