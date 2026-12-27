package dev.tvhome.remote.protocol

object PairingStatus {
    const val OK = 200
    const val ERROR = 400
    const val BAD_CONFIGURATION = 401
    const val BAD_SECRET = 402
}

object PairingField {
    const val PROTOCOL_VERSION = 1
    const val STATUS = 2
    const val PAIRING_REQUEST = 10
    const val PAIRING_REQUEST_ACK = 11
    const val OPTIONS = 20
    const val CONFIGURATION = 30
    const val CONFIGURATION_ACK = 31
    const val SECRET = 40
    const val SECRET_ACK = 41
}

object PairingMessages {
    const val PROTOCOL_VERSION = 2
    const val SERVICE_NAME = "androidtvremote"
    const val ENCODING_HEXADECIMAL = 3
    const val ROLE_INPUT = 1
    const val CODE_LENGTH = 6

    fun pairingRequest(clientName: String, serviceName: String = SERVICE_NAME): ByteArray {
        val body = ProtoWriter()
            .string(1, serviceName)
            .string(2, clientName)
            .toByteArray()
        return envelope(PairingField.PAIRING_REQUEST, body)
    }

    fun options(): ByteArray {
        val encoding = ProtoWriter()
            .varint(1, ENCODING_HEXADECIMAL)
            .varint(2, CODE_LENGTH)
            .toByteArray()
        val body = ProtoWriter()
            .message(1, encoding)
            .varint(3, ROLE_INPUT)
            .toByteArray()
        return envelope(PairingField.OPTIONS, body)
    }

    fun configuration(): ByteArray {
        val encoding = ProtoWriter()
            .varint(1, ENCODING_HEXADECIMAL)
            .varint(2, CODE_LENGTH)
            .toByteArray()
        val body = ProtoWriter()
            .message(1, encoding)
            .varint(2, ROLE_INPUT)
            .toByteArray()
        return envelope(PairingField.CONFIGURATION, body)
    }

    fun secret(hash: ByteArray): ByteArray {
        val body = ProtoWriter().bytes(1, hash).toByteArray()
        return envelope(PairingField.SECRET, body)
    }

    fun parse(raw: ByteArray): ParsedPairingMessage {
        val fields = ProtoReader.parse(raw)
        return ParsedPairingMessage(
            protocolVersion = ProtoReader.int(fields, PairingField.PROTOCOL_VERSION, 1),
            status = ProtoReader.int(fields, PairingField.STATUS, 0),
            hasRequestAck = ProtoReader.has(fields, PairingField.PAIRING_REQUEST_ACK),
            hasOptions = ProtoReader.has(fields, PairingField.OPTIONS),
            hasConfigurationAck = ProtoReader.has(fields, PairingField.CONFIGURATION_ACK),
            hasSecretAck = ProtoReader.has(fields, PairingField.SECRET_ACK),
            serverName = ProtoReader.message(fields, PairingField.PAIRING_REQUEST_ACK)
                ?.let { ProtoReader.string(it, 1) }
                .orEmpty(),
            secretAck = ProtoReader.message(fields, PairingField.SECRET_ACK)
                ?.let { ProtoReader.bytes(it, 1) },
        )
    }

    private fun envelope(field: Int, body: ByteArray): ByteArray =
        ProtoWriter()
            .varint(PairingField.PROTOCOL_VERSION, PROTOCOL_VERSION)
            .varint(PairingField.STATUS, PairingStatus.OK)
            .message(field, body)
            .toByteArray()
}

data class ParsedPairingMessage(
    val protocolVersion: Int,
    val status: Int,
    val hasRequestAck: Boolean,
    val hasOptions: Boolean,
    val hasConfigurationAck: Boolean,
    val hasSecretAck: Boolean,
    val serverName: String,
    val secretAck: ByteArray?,
)
