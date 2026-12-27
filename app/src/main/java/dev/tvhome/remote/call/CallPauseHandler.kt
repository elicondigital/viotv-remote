package dev.tvhome.remote.call

enum class PhoneCallState {
    IDLE,
    RINGING,
    OFFHOOK,
}

class CallPauseHandler {
    private var pausedThisCall: Boolean = false

    fun onCallState(
        state: PhoneCallState,
        enabled: Boolean,
        connected: Boolean,
    ): Boolean {
        if (state == PhoneCallState.IDLE) {
            pausedThisCall = false
            return false
        }
        if (!enabled || !connected) return false
        if (state == PhoneCallState.RINGING && !pausedThisCall) {
            pausedThisCall = true
            return true
        }
        return false
    }

    fun reset() {
        pausedThisCall = false
    }
}
