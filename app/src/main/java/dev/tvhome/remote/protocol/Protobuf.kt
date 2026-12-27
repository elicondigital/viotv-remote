package dev.tvhome.remote.protocol

import java.io.ByteArrayOutputStream

class ProtoWriter {
    private val out = ByteArrayOutputStream()

    fun varint(field: Int, value: Long): ProtoWriter {
        writeKey(field, 0)
        Varint.write(out, value)
        return this
    }

    fun varint(field: Int, value: Int): ProtoWriter = varint(field, value.toLong() and 0xFFFFFFFFL)

    fun varint(field: Int, value: Boolean): ProtoWriter = varint(field, if (value) 1L else 0L)

    fun bytes(field: Int, value: ByteArray): ProtoWriter {
        writeKey(field, 2)
        Varint.write(out, value.size.toLong())
        out.write(value)
        return this
    }

    fun string(field: Int, value: String): ProtoWriter = bytes(field, value.toByteArray(Charsets.UTF_8))

    fun message(field: Int, nested: ByteArray): ProtoWriter = bytes(field, nested)

    fun message(field: Int, nested: ProtoWriter): ProtoWriter = bytes(field, nested.toByteArray())

    fun toByteArray(): ByteArray = out.toByteArray()

    private fun writeKey(field: Int, wireType: Int) {
        Varint.write(out, ((field shl 3) or wireType).toLong())
    }
}

data class ProtoField(
    val number: Int,
    val wireType: Int,
    val varint: Long = 0L,
    val bytes: ByteArray = ByteArray(0),
) {
    fun asInt(): Int = varint.toInt()
    fun asBoolean(): Boolean = varint != 0L
    fun asString(): String = bytes.toString(Charsets.UTF_8)
    fun asMessage(): List<ProtoField> = ProtoReader.parse(bytes)
}

object ProtoReader {
    fun parse(data: ByteArray): List<ProtoField> {
        val fields = mutableListOf<ProtoField>()
        var offset = 0
        while (offset < data.size) {
            val (key, afterKey) = Varint.read(data, offset)
            offset = afterKey
            val number = (key ushr 3).toInt()
            val wireType = (key and 0x7).toInt()
            when (wireType) {
                0 -> {
                    val (value, next) = Varint.read(data, offset)
                    offset = next
                    fields += ProtoField(number, wireType, varint = value)
                }
                1 -> {
                    if (offset + 8 > data.size) throw ProtocolException("Truncated 64-bit field")
                    fields += ProtoField(number, wireType, bytes = data.copyOfRange(offset, offset + 8))
                    offset += 8
                }
                2 -> {
                    val (len, afterLen) = Varint.read(data, offset)
                    offset = afterLen
                    val size = len.toInt()
                    if (size < 0 || offset + size > data.size) throw ProtocolException("Truncated length-delimited field")
                    fields += ProtoField(number, wireType, bytes = data.copyOfRange(offset, offset + size))
                    offset += size
                }
                5 -> {
                    if (offset + 4 > data.size) throw ProtocolException("Truncated 32-bit field")
                    fields += ProtoField(number, wireType, bytes = data.copyOfRange(offset, offset + 4))
                    offset += 4
                }
                else -> throw ProtocolException("Unsupported wire type $wireType")
            }
        }
        return fields
    }

    fun first(fields: List<ProtoField>, number: Int): ProtoField? = fields.firstOrNull { it.number == number }

    fun all(fields: List<ProtoField>, number: Int): List<ProtoField> = fields.filter { it.number == number }

    fun has(fields: List<ProtoField>, number: Int): Boolean = fields.any { it.number == number }

    fun varint(fields: List<ProtoField>, number: Int, default: Long = 0L): Long =
        first(fields, number)?.varint ?: default

    fun int(fields: List<ProtoField>, number: Int, default: Int = 0): Int =
        first(fields, number)?.asInt() ?: default

    fun bool(fields: List<ProtoField>, number: Int, default: Boolean = false): Boolean =
        first(fields, number)?.asBoolean() ?: default

    fun string(fields: List<ProtoField>, number: Int, default: String = ""): String =
        first(fields, number)?.asString() ?: default

    fun bytes(fields: List<ProtoField>, number: Int): ByteArray =
        first(fields, number)?.bytes ?: ByteArray(0)

    fun message(fields: List<ProtoField>, number: Int): List<ProtoField>? =
        first(fields, number)?.asMessage()
}
