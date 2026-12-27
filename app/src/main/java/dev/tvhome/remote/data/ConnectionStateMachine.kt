package dev.tvhome.remote.data

enum class ConnectionEvent {
    START_DISCOVERY,
    START_PAIRING,
    START_CONNECT,
    CONNECTED,
    CONNECTION_LOST,
    RETRY,
    DISCONNECT,
    PAIRING_FAILED,
    FATAL,
}

class ConnectionStateMachine(
    initial: ConnectionStatus = ConnectionStatus.DISCONNECTED,
) {
    var status: ConnectionStatus = initial
        private set

    fun on(event: ConnectionEvent): ConnectionStatus {
        status = reduce(status, event)
        return status
    }

    companion object {
        fun reduce(current: ConnectionStatus, event: ConnectionEvent): ConnectionStatus = when (event) {
            ConnectionEvent.START_DISCOVERY -> ConnectionStatus.DISCOVERING
            ConnectionEvent.START_PAIRING -> ConnectionStatus.PAIRING
            ConnectionEvent.START_CONNECT -> when (current) {
                ConnectionStatus.CONNECTED, ConnectionStatus.RECONNECTING -> ConnectionStatus.RECONNECTING
                else -> ConnectionStatus.CONNECTING
            }
            ConnectionEvent.CONNECTED -> ConnectionStatus.CONNECTED
            ConnectionEvent.CONNECTION_LOST -> when (current) {
                ConnectionStatus.CONNECTED, ConnectionStatus.CONNECTING, ConnectionStatus.RECONNECTING ->
                    ConnectionStatus.RECONNECTING
                else -> current
            }
            ConnectionEvent.RETRY -> ConnectionStatus.RECONNECTING
            ConnectionEvent.DISCONNECT, ConnectionEvent.PAIRING_FAILED, ConnectionEvent.FATAL ->
                ConnectionStatus.DISCONNECTED
        }

        fun label(status: ConnectionStatus): String = when (status) {
            ConnectionStatus.DISCONNECTED -> "Disconnected"
            ConnectionStatus.DISCOVERING -> "Discovering"
            ConnectionStatus.PAIRING -> "Pairing"
            ConnectionStatus.CONNECTING -> "Connecting"
            ConnectionStatus.CONNECTED -> "Connected"
            ConnectionStatus.RECONNECTING -> "Reconnecting"
        }
    }
}
