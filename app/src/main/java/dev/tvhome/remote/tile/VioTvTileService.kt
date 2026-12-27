package dev.tvhome.remote.tile

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import dev.tvhome.remote.MainActivity
import dev.tvhome.remote.R
import dev.tvhome.remote.VioTvApplication
import dev.tvhome.remote.data.ConnectionStatus

class VioTvTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        refresh()
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        if (Build.VERSION.SDK_INT >= 34) {
            val pending = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun refresh() {
        val tile = qsTile ?: return
        val snapshot = (application as? VioTvApplication)?.session?.snapshot?.value
        val connected = snapshot?.status == ConnectionStatus.CONNECTED
        tile.state = if (connected) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.tile_label)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (connected) {
                snapshot?.activeDevice?.name?.ifBlank { getString(R.string.tile_connected) }
                    ?: getString(R.string.tile_connected)
            } else {
                getString(R.string.tile_tap_to_open)
            }
        }
        tile.updateTile()
    }

    companion object {
        fun requestUpdate(context: android.content.Context) {
            runCatching {
                requestListeningState(context, android.content.ComponentName(context, VioTvTileService::class.java))
            }
        }
    }
}
