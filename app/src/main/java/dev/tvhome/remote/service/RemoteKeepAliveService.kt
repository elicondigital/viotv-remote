package dev.tvhome.remote.service

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import dev.tvhome.remote.VioTvApplication
import dev.tvhome.remote.call.CallPauseHandler
import dev.tvhome.remote.data.ConnectionStatus
import dev.tvhome.remote.protocol.RemoteKeyCode
import dev.tvhome.remote.tile.VioTvTileService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class RemoteKeepAliveService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val callHandler = CallPauseHandler()
    private var snapshotJob: Job? = null
    private var sleepJob: Job? = null
    private var callMonitor: CallStateMonitor? = null
    private var startedForeground = false

    private val app: VioTvApplication
        get() = application as VioTvApplication

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> app.session.sendShortKey(RemoteKeyCode.MEDIA_PLAY_PAUSE)
            ACTION_MUTE -> app.session.sendShortKey(RemoteKeyCode.VOLUME_MUTE)
            ACTION_VOL_DOWN -> app.session.sendShortKey(RemoteKeyCode.VOLUME_DOWN)
            ACTION_VOL_UP -> app.session.sendShortKey(RemoteKeyCode.VOLUME_UP)
            ACTION_DISCONNECT -> {
                app.session.disconnect(userInitiated = true)
                stopKeepAlive()
                return START_MODE
            }
            ACTION_SLEEP_START -> {
                val minutes = intent.getIntExtra(EXTRA_SLEEP_MINUTES, 0)
                if (minutes > 0) app.keepAlive.startSleep(minutes)
            }
            ACTION_SLEEP_CANCEL -> app.keepAlive.cancelSleep()
            ACTION_STOP -> {
                stopKeepAlive()
                return START_MODE
            }
        }
        if (!shouldStayAlive()) {
            stopKeepAlive()
            return START_MODE
        }
        if (!promoteToForeground()) {
            stopSelf()
            return START_MODE
        }
        watchSession()
        watchSleep()
        syncCallMonitor()
        return START_MODE
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        KeepAliveTaskCleanup(taskRemovedActions()).handleTaskRemoved()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        snapshotJob?.cancel()
        sleepJob?.cancel()
        snapshotJob = null
        sleepJob = null
        callMonitor?.stop()
        callMonitor = null
        clearForegroundNotification()
        scope.cancel()
        super.onDestroy()
    }

    private fun shouldStayAlive(): Boolean {
        val status = app.session.snapshot.value.status
        return status == ConnectionStatus.CONNECTED || status == ConnectionStatus.RECONNECTING
    }

    private fun promoteToForeground(): Boolean {
        val notification = currentNotification()
        return try {
            if (Build.VERSION.SDK_INT >= 34) {
                ServiceCompat.startForeground(
                    this,
                    KeepAliveNotifications.NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )
            } else {
                startForeground(KeepAliveNotifications.NOTIFICATION_ID, notification)
            }
            startedForeground = true
            true
        } catch (_: SecurityException) {
            startedForeground = false
            false
        } catch (_: Exception) {
            startedForeground = false
            false
        }
    }

    private fun currentNotification() = KeepAliveNotifications.build(
        context = this,
        tvName = app.session.snapshot.value.activeDevice?.name ?: "TV",
        sleepMinutes = app.keepAlive.sleepMinutes.value,
        statusText = app.session.snapshot.value.statusDetail.ifBlank { "Connected" },
    )

    private fun refreshNotification() {
        if (!startedForeground) return
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        runCatching {
            manager.notify(KeepAliveNotifications.NOTIFICATION_ID, currentNotification())
        }
    }

    private fun watchSession() {
        if (snapshotJob?.isActive == true) return
        snapshotJob = scope.launch {
            app.session.snapshot.collectLatest { snapshot ->
                val alive = snapshot.status == ConnectionStatus.CONNECTED ||
                    snapshot.status == ConnectionStatus.RECONNECTING
                if (!alive) {
                    stopKeepAlive()
                    return@collectLatest
                }
                refreshNotification()
                syncCallMonitor()
                app.keepAlive.onConnectionSnapshot(snapshot)
            }
        }
        scope.launch {
            app.keepAlive.sleepMinutes.collectLatest { refreshNotification() }
        }
        scope.launch {
            app.keepAlive.autoPause.collectLatest { syncCallMonitor() }
        }
    }

    private fun watchSleep() {
        if (sleepJob?.isActive == true) return
        sleepJob = scope.launch {
            while (isActive) {
                app.keepAlive.tickSleep()
                if (app.keepAlive.consumeSleepExpiry()) {
                    expireSleep()
                    return@launch
                }
                delay(1_000L)
            }
        }
    }

    private suspend fun expireSleep() {
        if (app.session.snapshot.value.status == ConnectionStatus.CONNECTED) {
            app.session.sendShortKey(RemoteKeyCode.POWER)
            delay(500L)
        }
        app.session.disconnect(userInitiated = true)
        stopKeepAlive()
    }

    private fun syncCallMonitor() {
        val enabled = app.preferences.autoPauseOnCall
        val connected = app.session.snapshot.value.status == ConnectionStatus.CONNECTED
        if (enabled && connected) {
            if (callMonitor == null) {
                callMonitor = CallStateMonitor(this) { state ->
                    val pause = callHandler.onCallState(
                        state = state,
                        enabled = app.preferences.autoPauseOnCall,
                        connected = app.session.snapshot.value.status == ConnectionStatus.CONNECTED,
                    )
                    if (pause) {
                        app.session.sendShortKey(RemoteKeyCode.MEDIA_PAUSE)
                    }
                }
            }
            callMonitor?.start()
        } else {
            callMonitor?.stop()
            if (!enabled) callHandler.reset()
        }
    }

    private fun stopKeepAlive() {
        snapshotJob?.cancel()
        sleepJob?.cancel()
        snapshotJob = null
        sleepJob = null
        callMonitor?.stop()
        callMonitor = null
        app.keepAlive.cancelSleep()
        clearForegroundNotification()
        stopSelf()
    }

    private fun taskRemovedActions(): KeepAliveTaskCleanup.Actions {
        return object : KeepAliveTaskCleanup.Actions {
            override fun cancelSleepTimer() {
                snapshotJob?.cancel()
                sleepJob?.cancel()
                snapshotJob = null
                sleepJob = null
                app.keepAlive.cancelSleep()
            }

            override fun disconnectRemoteSession() {
                app.session.disconnect(userInitiated = true)
            }

            override fun clearForegroundNotification() {
                this@RemoteKeepAliveService.clearForegroundNotification()
            }

            override fun refreshQuickSettingsTile() {
                VioTvTileService.requestUpdate(this@RemoteKeepAliveService)
            }

            override fun stopKeepAliveService() {
                callMonitor?.stop()
                callMonitor = null
                stopSelf()
            }
        }
    }

    private fun clearForegroundNotification() {
        if (startedForeground) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
            startedForeground = false
        } else {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        KeepAliveNotifications.cancel(this)
    }

    companion object {
        const val START_MODE = KeepAliveTaskCleanup.START_MODE
        const val ACTION_START = "dev.tvhome.remote.action.KEEPALIVE_START"
        const val ACTION_STOP = "dev.tvhome.remote.action.KEEPALIVE_STOP"
        const val ACTION_PLAY_PAUSE = "dev.tvhome.remote.action.PLAY_PAUSE"
        const val ACTION_MUTE = "dev.tvhome.remote.action.MUTE"
        const val ACTION_VOL_DOWN = "dev.tvhome.remote.action.VOL_DOWN"
        const val ACTION_VOL_UP = "dev.tvhome.remote.action.VOL_UP"
        const val ACTION_DISCONNECT = "dev.tvhome.remote.action.DISCONNECT"
        const val ACTION_SLEEP_START = "dev.tvhome.remote.action.SLEEP_START"
        const val ACTION_SLEEP_CANCEL = "dev.tvhome.remote.action.SLEEP_CANCEL"
        const val EXTRA_SLEEP_MINUTES = "sleep_minutes"

        fun start(context: Context) {
            val intent = Intent(context, RemoteKeepAliveService::class.java).setAction(ACTION_START)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, RemoteKeepAliveService::class.java).setAction(ACTION_STOP)
            runCatching { context.startService(intent) }
        }

        fun startSleep(context: Context, minutes: Int) {
            val intent = Intent(context, RemoteKeepAliveService::class.java)
                .setAction(ACTION_SLEEP_START)
                .putExtra(EXTRA_SLEEP_MINUTES, minutes)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun cancelSleep(context: Context) {
            val intent = Intent(context, RemoteKeepAliveService::class.java).setAction(ACTION_SLEEP_CANCEL)
            runCatching { context.startService(intent) }
        }
    }
}
