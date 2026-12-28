package dev.tvhome.remote.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import dev.tvhome.remote.MainActivity
import dev.tvhome.remote.R

object KeepAliveNotifications {
    const val CHANNEL_ID = "viotv_remote_keepalive"
    const val NOTIFICATION_ID = 1201

    fun cancel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        runCatching { manager.cancel(NOTIFICATION_ID) }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.keepalive_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.keepalive_channel_desc)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    fun title(tvName: String, sleepMinutes: Int?): String {
        val name = tvName.ifBlank { "TV" }
        return if (sleepMinutes != null && sleepMinutes > 0) {
            "$name · Sleep in ${sleepMinutes}m"
        } else {
            "VioTV · $name"
        }
    }

    fun build(
        context: Context,
        tvName: String,
        sleepMinutes: Int?,
        statusText: String,
    ): Notification {
        ensureChannel(context)
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            pendingFlags(),
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_viotv)
            .setContentTitle(title(tvName, sleepMinutes))
            .setContentText(statusText)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setShowWhen(false)
            .addAction(action(context, R.drawable.ic_action_play_pause, "Play/Pause", RemoteKeepAliveService.ACTION_PLAY_PAUSE, 1))
            .addAction(action(context, R.drawable.ic_action_mute, "Mute", RemoteKeepAliveService.ACTION_MUTE, 2))
            .addAction(action(context, R.drawable.ic_action_vol_down, "Vol -", RemoteKeepAliveService.ACTION_VOL_DOWN, 3))
            .addAction(action(context, R.drawable.ic_action_vol_up, "Vol +", RemoteKeepAliveService.ACTION_VOL_UP, 4))
            .addAction(action(context, R.drawable.ic_action_disconnect, "Disconnect", RemoteKeepAliveService.ACTION_DISCONNECT, 5))
        return builder.build()
    }

    private fun action(
        context: Context,
        icon: Int,
        label: String,
        serviceAction: String,
        requestCode: Int,
    ): NotificationCompat.Action {
        val intent = Intent(context, RemoteKeepAliveService::class.java).setAction(serviceAction)
        val pending = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            PendingIntent.getForegroundService(context, requestCode, intent, pendingFlags())
        } else {
            PendingIntent.getService(context, requestCode, intent, pendingFlags())
        }
        return NotificationCompat.Action.Builder(icon, label, pending).build()
    }

    private fun pendingFlags(): Int {
        return PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    }
}
