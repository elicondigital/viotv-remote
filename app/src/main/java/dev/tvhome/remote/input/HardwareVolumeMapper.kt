package dev.tvhome.remote.input

import dev.tvhome.remote.protocol.RemoteKeyCode

object HardwareVolumeMapper {
    const val KEYCODE_VOLUME_UP = 24
    const val KEYCODE_VOLUME_DOWN = 25

    fun tvKeyForPhoneKey(keyCode: Int): Int? = when (keyCode) {
        KEYCODE_VOLUME_UP -> RemoteKeyCode.VOLUME_UP
        KEYCODE_VOLUME_DOWN -> RemoteKeyCode.VOLUME_DOWN
        else -> null
    }

    fun shouldIntercept(
        keyCode: Int,
        hardwareVolumeEnabled: Boolean,
        connected: Boolean,
        inForeground: Boolean,
    ): Boolean {
        if (!hardwareVolumeEnabled || !connected || !inForeground) return false
        return tvKeyForPhoneKey(keyCode) != null
    }
}
