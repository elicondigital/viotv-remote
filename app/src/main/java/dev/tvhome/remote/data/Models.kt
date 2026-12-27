package dev.tvhome.remote.data

data class SavedDevice(
    val id: String,
    val name: String,
    val host: String,
    val remotePort: Int = 6466,
    val pairingPort: Int = 6467,
    val paired: Boolean = false,
    val serverCertSha256: String? = null,
    val lastConnectedAt: Long = 0L,
    val manufacturer: String = "",
    val model: String = "",
)

enum class ConnectionStatus {
    DISCONNECTED,
    DISCOVERING,
    PAIRING,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
}

data class RemoteUiSnapshot(
    val status: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val statusDetail: String = "Disconnected",
    val activeDevice: SavedDevice? = null,
    val currentApp: String = "",
    val volumeLevel: Int = 0,
    val volumeMax: Int = 0,
    val volumeMuted: Boolean = false,
    val poweredOn: Boolean? = null,
    val imeFieldLabel: String? = null,
    val imeFieldValue: String = "",
    val customKeyboardLikely: Boolean = false,
    val pairingPinRequested: Boolean = false,
    val errorMessage: String? = null,
)
