package dev.tvhome.remote.service

import android.content.Context
import dev.tvhome.remote.data.ConnectionStatus
import dev.tvhome.remote.data.RemoteUiSnapshot
import dev.tvhome.remote.sleep.SleepTimer
import dev.tvhome.remote.tile.VioTvTileService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class KeepAliveController(
    private val context: Context,
    private val sleepTimer: SleepTimer = SleepTimer(),
) {
    private val _sleepMinutes = MutableStateFlow<Int?>(null)
    val sleepMinutes: StateFlow<Int?> = _sleepMinutes

    private val _hardwareVolume = MutableStateFlow(true)
    val hardwareVolume: StateFlow<Boolean> = _hardwareVolume

    private val _autoPause = MutableStateFlow(false)
    val autoPause: StateFlow<Boolean> = _autoPause

    @Volatile
    var pendingShareUrl: String? = null

    fun bindPreferences(hardwareVolume: Boolean, autoPause: Boolean) {
        _hardwareVolume.value = hardwareVolume
        _autoPause.value = autoPause
    }

    fun setHardwareVolume(enabled: Boolean) {
        _hardwareVolume.value = enabled
    }

    fun setAutoPause(enabled: Boolean) {
        _autoPause.value = enabled
    }

    fun onConnectionSnapshot(snapshot: RemoteUiSnapshot) {
        VioTvTileService.requestUpdate(context)
        val connected = snapshot.status == ConnectionStatus.CONNECTED ||
            snapshot.status == ConnectionStatus.RECONNECTING
        if (connected) {
            RemoteKeepAliveService.start(context)
        } else if (snapshot.status == ConnectionStatus.DISCONNECTED) {
            cancelSleep()
            RemoteKeepAliveService.stop(context)
        }
    }

    fun startSleep(minutes: Int) {
        sleepTimer.start(minutes)
        publishSleep()
        RemoteKeepAliveService.start(context)
    }

    fun cancelSleep() {
        sleepTimer.cancel()
        publishSleep()
    }

    fun tickSleep() {
        if (!sleepTimer.active) {
            if (_sleepMinutes.value != null) publishSleep()
            return
        }
        publishSleep()
    }

    fun consumeSleepExpiry(): Boolean {
        if (!sleepTimer.isExpired()) return false
        sleepTimer.cancel()
        publishSleep()
        return true
    }

    private fun publishSleep() {
        _sleepMinutes.value = if (sleepTimer.active) sleepTimer.remainingMinutes().coerceAtLeast(1) else null
        if (sleepTimer.active && sleepTimer.remainingMs() <= 0L) {
            _sleepMinutes.value = 0
        }
        VioTvTileService.requestUpdate(context)
    }
}
