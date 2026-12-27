package dev.tvhome.remote.sleep

class SleepTimer(
    private val nowMs: () -> Long = { System.currentTimeMillis() },
) {
    var endsAtMs: Long? = null
        private set

    val active: Boolean
        get() = endsAtMs != null

    fun start(minutes: Int) {
        require(minutes > 0) { "Sleep timer minutes must be positive" }
        endsAtMs = nowMs() + minutes * MINUTE_MS
    }

    fun cancel() {
        endsAtMs = null
    }

    fun remainingMs(): Long {
        val end = endsAtMs ?: return 0L
        return (end - nowMs()).coerceAtLeast(0L)
    }

    fun remainingMinutes(): Int {
        if (endsAtMs == null) return 0
        val ms = remainingMs()
        if (ms <= 0L) return 0
        return ((ms + MINUTE_MS - 1) / MINUTE_MS).toInt()
    }

    fun isExpired(): Boolean {
        val end = endsAtMs ?: return false
        return nowMs() >= end
    }

    companion object {
        const val MINUTE_MS = 60_000L
        val PRESETS = listOf(15, 30, 45, 60)
    }
}
