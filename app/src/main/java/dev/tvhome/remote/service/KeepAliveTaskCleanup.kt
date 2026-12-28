package dev.tvhome.remote.service

/**
 * Cleans up keep-alive state when the user removes VioTV from Recents.
 * Home, app switching, and screen lock do not use this path, so the
 * foreground service and sticky notification stay alive while watching TV.
 */
class KeepAliveTaskCleanup(
    private val actions: Actions,
) {
    companion object {
        /** Matches [android.app.Service.START_NOT_STICKY] so Recents clear cannot restart the service. */
        const val START_MODE = 2
    }

    interface Actions {
        fun cancelSleepTimer()
        fun disconnectRemoteSession()
        fun clearForegroundNotification()
        fun refreshQuickSettingsTile()
        fun stopKeepAliveService()
    }

    fun handleTaskRemoved() {
        actions.cancelSleepTimer()
        actions.disconnectRemoteSession()
        actions.clearForegroundNotification()
        actions.refreshQuickSettingsTile()
        actions.stopKeepAliveService()
    }
}
