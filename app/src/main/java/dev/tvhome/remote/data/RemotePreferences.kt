package dev.tvhome.remote.data

import android.content.Context
import android.content.SharedPreferences

class RemotePreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    var hardwareVolumeEnabled: Boolean
        get() = prefs.getBoolean(KEY_HARDWARE_VOLUME, true)
        set(value) {
            prefs.edit().putBoolean(KEY_HARDWARE_VOLUME, value).apply()
        }

    var autoPauseOnCall: Boolean
        get() = prefs.getBoolean(KEY_AUTO_PAUSE, false)
        set(value) {
            prefs.edit().putBoolean(KEY_AUTO_PAUSE, value).apply()
        }

    var askedNotifications: Boolean
        get() = prefs.getBoolean(KEY_ASKED_NOTIFICATIONS, false)
        set(value) {
            prefs.edit().putBoolean(KEY_ASKED_NOTIFICATIONS, value).apply()
        }

    companion object {
        private const val PREFS = "viotv_remote_prefs"
        private const val KEY_HARDWARE_VOLUME = "hardware_volume"
        private const val KEY_AUTO_PAUSE = "auto_pause_on_call"
        private const val KEY_ASKED_NOTIFICATIONS = "asked_notifications"
    }
}
