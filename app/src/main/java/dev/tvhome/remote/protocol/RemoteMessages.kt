package dev.tvhome.remote.protocol

object RemoteFeature {
    const val PING = 1
    const val KEY = 1 shl 1
    const val IME = 1 shl 2
    const val VOICE = 1 shl 3
    const val POWER = 1 shl 5
    const val VOLUME = 1 shl 6
    const val APP_LINK = 1 shl 9

    const val REQUESTED = PING or KEY or IME or VOICE or POWER or VOLUME or APP_LINK
}

object RemoteField {
    const val CONFIGURE = 1
    const val SET_ACTIVE = 2
    const val ERROR = 3
    const val PING_REQUEST = 8
    const val PING_RESPONSE = 9
    const val KEY_INJECT = 10
    const val IME_KEY_INJECT = 20
    const val IME_BATCH_EDIT = 21
    const val IME_SHOW_REQUEST = 22
    const val VOICE_BEGIN = 30
    const val VOICE_PAYLOAD = 31
    const val VOICE_END = 32
    const val START = 40
    const val SET_VOLUME_LEVEL = 50
    const val APP_LINK_LAUNCH_REQUEST = 90
}

object RemoteDirection {
    const val START_LONG = 1
    const val END_LONG = 2
    const val SHORT = 3
}

object RemoteKeyCode {
    const val HOME = 3
    const val BACK = 4
    const val DPAD_UP = 19
    const val DPAD_DOWN = 20
    const val DPAD_LEFT = 21
    const val DPAD_RIGHT = 22
    const val DPAD_CENTER = 23
    const val VOLUME_UP = 24
    const val VOLUME_DOWN = 25
    const val POWER = 26
    const val ENTER = 66
    const val DEL = 67
    const val MENU = 82
    const val SEARCH = 84
    const val MEDIA_PLAY_PAUSE = 85
    const val MEDIA_PAUSE = 127
    const val MEDIA_REWIND = 89
    const val MEDIA_FAST_FORWARD = 90
    const val VOLUME_MUTE = 164
    const val SETTINGS = 176
    const val VOICE_ASSIST = 231
}

data class DeviceIdentity(
    val model: String,
    val vendor: String,
    val osVersion: String,
    val appName: String = "VioTV",
    val appVersion: String = "1.2.1",
)

object RemoteMessages {
    const val VOICE_CHUNK_MAX = 20 * 1024
    const val VOICE_CHUNK_MIN = 8 * 1024
    const val VOICE_SAMPLE_RATE = 8000

    fun configure(features: Int, identity: DeviceIdentity): ByteArray {
        val info = ProtoWriter()
            .string(1, identity.model)
            .string(2, identity.vendor)
            .varint(3, 1)
            .string(4, identity.osVersion)
            .string(5, identity.appName)
            .string(6, identity.appVersion)
            .toByteArray()
        val body = ProtoWriter()
            .varint(1, features)
            .message(2, info)
            .toByteArray()
        return ProtoWriter().message(RemoteField.CONFIGURE, body).toByteArray()
    }

    fun setActive(features: Int): ByteArray {
        val body = ProtoWriter().varint(1, features).toByteArray()
        return ProtoWriter().message(RemoteField.SET_ACTIVE, body).toByteArray()
    }

    fun pingResponse(value: Int): ByteArray {
        val body = ProtoWriter().varint(1, value).toByteArray()
        return ProtoWriter().message(RemoteField.PING_RESPONSE, body).toByteArray()
    }

    fun keyInject(keyCode: Int, direction: Int = RemoteDirection.SHORT): ByteArray {
        val body = ProtoWriter()
            .varint(1, keyCode)
            .varint(2, direction)
            .toByteArray()
        return ProtoWriter().message(RemoteField.KEY_INJECT, body).toByteArray()
    }

    fun appLinkLaunch(appLink: String): ByteArray {
        val body = ProtoWriter().string(1, appLink).toByteArray()
        return ProtoWriter().message(RemoteField.APP_LINK_LAUNCH_REQUEST, body).toByteArray()
    }

    fun imeBatchEdit(
        imeCounter: Int,
        fieldCounter: Int,
        start: Int,
        end: Int,
        text: String,
        insert: Int = 1,
    ): ByteArray {
        val imeObject = ProtoWriter()
            .varint(1, start)
            .varint(2, end)
            .string(3, text)
            .toByteArray()
        val edit = ProtoWriter()
            .varint(1, insert)
            .message(2, imeObject)
            .toByteArray()
        val body = ProtoWriter()
            .varint(1, imeCounter)
            .varint(2, fieldCounter)
            .message(3, edit)
            .toByteArray()
        return ProtoWriter().message(RemoteField.IME_BATCH_EDIT, body).toByteArray()
    }

    fun imeKeyInject(keyCode: Int): ByteArray {
        val body = ProtoWriter().varint(1, keyCode).toByteArray()
        return ProtoWriter().message(RemoteField.IME_KEY_INJECT, body).toByteArray()
    }

    fun voiceBegin(sessionId: Int, packageName: String = ""): ByteArray {
        val writer = ProtoWriter().varint(1, sessionId)
        if (packageName.isNotEmpty()) writer.string(2, packageName)
        return ProtoWriter().message(RemoteField.VOICE_BEGIN, writer.toByteArray()).toByteArray()
    }

    fun voicePayload(sessionId: Int, samples: ByteArray): ByteArray {
        val padded = padVoiceChunk(samples)
        val body = ProtoWriter()
            .varint(1, sessionId)
            .bytes(2, padded)
            .toByteArray()
        return ProtoWriter().message(RemoteField.VOICE_PAYLOAD, body).toByteArray()
    }

    fun voiceEnd(sessionId: Int): ByteArray {
        val body = ProtoWriter().varint(1, sessionId).toByteArray()
        return ProtoWriter().message(RemoteField.VOICE_END, body).toByteArray()
    }

    fun padVoiceChunk(samples: ByteArray): ByteArray {
        if (samples.size >= VOICE_CHUNK_MIN) return samples
        return samples.copyOf(VOICE_CHUNK_MIN)
    }

    fun splitVoiceChunks(pcm: ByteArray): List<ByteArray> {
        if (pcm.isEmpty()) return emptyList()
        val chunks = mutableListOf<ByteArray>()
        var offset = 0
        while (offset < pcm.size) {
            val end = minOf(offset + VOICE_CHUNK_MAX, pcm.size)
            chunks += padVoiceChunk(pcm.copyOfRange(offset, end))
            offset = end
        }
        return chunks
    }

    fun parse(raw: ByteArray): ParsedRemoteMessage {
        val fields = ProtoReader.parse(raw)
        return when {
            ProtoReader.has(fields, RemoteField.CONFIGURE) -> {
                val configure = ProtoReader.message(fields, RemoteField.CONFIGURE).orEmpty()
                val info = ProtoReader.message(configure, 2).orEmpty()
                ParsedRemoteMessage.Configure(
                    features = ProtoReader.int(configure, 1),
                    model = ProtoReader.string(info, 1),
                    vendor = ProtoReader.string(info, 2),
                    appName = ProtoReader.string(info, 5),
                    appVersion = ProtoReader.string(info, 6),
                )
            }
            ProtoReader.has(fields, RemoteField.SET_ACTIVE) -> ParsedRemoteMessage.SetActive(
                features = ProtoReader.int(ProtoReader.message(fields, RemoteField.SET_ACTIVE).orEmpty(), 1),
            )
            ProtoReader.has(fields, RemoteField.ERROR) -> {
                val error = ProtoReader.message(fields, RemoteField.ERROR).orEmpty()
                ParsedRemoteMessage.Error(code = ProtoReader.int(error, 1))
            }
            ProtoReader.has(fields, RemoteField.PING_REQUEST) -> {
                val ping = ProtoReader.message(fields, RemoteField.PING_REQUEST).orEmpty()
                ParsedRemoteMessage.PingRequest(
                    value = ProtoReader.int(ping, 1),
                    uptime = ProtoReader.int(ping, 2),
                )
            }
            ProtoReader.has(fields, RemoteField.IME_KEY_INJECT) -> {
                val inject = ProtoReader.message(fields, RemoteField.IME_KEY_INJECT).orEmpty()
                val app = ProtoReader.message(inject, 1).orEmpty()
                val status = ProtoReader.message(inject, 2)
                ParsedRemoteMessage.ImeKeyInject(
                    imeCounter = ProtoReader.int(app, 1),
                    appPackage = ProtoReader.string(app, 12),
                    appLabel = ProtoReader.string(app, 10),
                    fieldCounter = status?.let { ProtoReader.int(it, 1) },
                    fieldValue = status?.let { ProtoReader.string(it, 2) },
                    selectionStart = status?.let { ProtoReader.int(it, 3) },
                    selectionEnd = status?.let { ProtoReader.int(it, 4) },
                    fieldLabel = status?.let { ProtoReader.string(it, 6) },
                    hasTextField = status != null,
                )
            }
            ProtoReader.has(fields, RemoteField.IME_BATCH_EDIT) -> {
                val edit = ProtoReader.message(fields, RemoteField.IME_BATCH_EDIT).orEmpty()
                ParsedRemoteMessage.ImeBatchEdit(
                    imeCounter = ProtoReader.int(edit, 1),
                    fieldCounter = ProtoReader.int(edit, 2),
                )
            }
            ProtoReader.has(fields, RemoteField.IME_SHOW_REQUEST) -> {
                val show = ProtoReader.message(fields, RemoteField.IME_SHOW_REQUEST).orEmpty()
                val status = ProtoReader.message(show, 2)
                ParsedRemoteMessage.ImeShowRequest(
                    fieldCounter = status?.let { ProtoReader.int(it, 1) } ?: 0,
                    fieldValue = status?.let { ProtoReader.string(it, 2) }.orEmpty(),
                    fieldLabel = status?.let { ProtoReader.string(it, 6) }.orEmpty(),
                )
            }
            ProtoReader.has(fields, RemoteField.VOICE_BEGIN) -> {
                val begin = ProtoReader.message(fields, RemoteField.VOICE_BEGIN).orEmpty()
                ParsedRemoteMessage.VoiceBegin(
                    sessionId = ProtoReader.int(begin, 1),
                    packageName = ProtoReader.string(begin, 2),
                )
            }
            ProtoReader.has(fields, RemoteField.START) -> {
                val start = ProtoReader.message(fields, RemoteField.START).orEmpty()
                ParsedRemoteMessage.Power(on = ProtoReader.bool(start, 1))
            }
            ProtoReader.has(fields, RemoteField.SET_VOLUME_LEVEL) -> {
                val volume = ProtoReader.message(fields, RemoteField.SET_VOLUME_LEVEL).orEmpty()
                ParsedRemoteMessage.Volume(
                    max = ProtoReader.int(volume, 6),
                    level = ProtoReader.int(volume, 7),
                    muted = ProtoReader.bool(volume, 8),
                )
            }
            else -> ParsedRemoteMessage.Unknown
        }
    }
}

sealed class ParsedRemoteMessage {
    data class Configure(
        val features: Int,
        val model: String,
        val vendor: String,
        val appName: String,
        val appVersion: String,
    ) : ParsedRemoteMessage()

    data class SetActive(val features: Int) : ParsedRemoteMessage()
    data class Error(val code: Int) : ParsedRemoteMessage()
    data class PingRequest(val value: Int, val uptime: Int) : ParsedRemoteMessage()
    data class ImeKeyInject(
        val imeCounter: Int,
        val appPackage: String,
        val appLabel: String,
        val fieldCounter: Int?,
        val fieldValue: String?,
        val selectionStart: Int?,
        val selectionEnd: Int?,
        val fieldLabel: String?,
        val hasTextField: Boolean,
    ) : ParsedRemoteMessage()

    data class ImeBatchEdit(val imeCounter: Int, val fieldCounter: Int) : ParsedRemoteMessage()
    data class ImeShowRequest(
        val fieldCounter: Int,
        val fieldValue: String,
        val fieldLabel: String,
    ) : ParsedRemoteMessage()

    data class VoiceBegin(val sessionId: Int, val packageName: String) : ParsedRemoteMessage()
    data class Power(val on: Boolean) : ParsedRemoteMessage()
    data class Volume(val max: Int, val level: Int, val muted: Boolean) : ParsedRemoteMessage()
    data object Unknown : ParsedRemoteMessage()
}
