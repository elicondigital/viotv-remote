package dev.tvhome.remote.service

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import dev.tvhome.remote.call.PhoneCallState

class CallStateMonitor(
    private val context: Context,
    private val onState: (PhoneCallState) -> Unit,
) {
    private val telephony = context.getSystemService(TelephonyManager::class.java)
    private var callback: TelephonyCallback? = null
    @Suppress("DEPRECATION")
    private var legacyListener: PhoneStateListener? = null
    private var started = false

    fun start() {
        if (started) return
        if (!hasPermission()) return
        val manager = telephony ?: return
        started = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val next = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                override fun onCallStateChanged(state: Int) {
                    onState(mapState(state))
                }
            }
            callback = next
            runCatching { manager.registerTelephonyCallback(context.mainExecutor, next) }
                .onFailure { started = false }
        } else {
            @Suppress("DEPRECATION")
            val listener = object : PhoneStateListener() {
                @Deprecated("Deprecated in Java")
                override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                    onState(mapState(state))
                }
            }
            legacyListener = listener
            @Suppress("DEPRECATION")
            runCatching { manager.listen(listener, PhoneStateListener.LISTEN_CALL_STATE) }
                .onFailure { started = false }
        }
    }

    fun stop() {
        if (!started) return
        started = false
        val manager = telephony ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            callback?.let { runCatching { manager.unregisterTelephonyCallback(it) } }
            callback = null
        } else {
            @Suppress("DEPRECATION")
            legacyListener?.let { runCatching { manager.listen(it, PhoneStateListener.LISTEN_NONE) } }
            legacyListener = null
        }
    }

    @SuppressLint("MissingPermission")
    fun hasPermission(): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) ==
            PackageManager.PERMISSION_GRANTED
    }

    companion object {
        fun mapState(state: Int): PhoneCallState = when (state) {
            TelephonyManager.CALL_STATE_RINGING -> PhoneCallState.RINGING
            TelephonyManager.CALL_STATE_OFFHOOK -> PhoneCallState.OFFHOOK
            else -> PhoneCallState.IDLE
        }
    }
}
