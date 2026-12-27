package dev.tvhome.remote.ui

import android.app.StatusBarManager
import android.content.ComponentName
import android.graphics.drawable.Icon
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.tvhome.remote.R
import dev.tvhome.remote.sleep.SleepTimer
import dev.tvhome.remote.tile.VioTvTileService

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RemoteOptionsSheet(
    hardwareVolumeEnabled: Boolean,
    autoPauseOnCall: Boolean,
    sleepMinutes: Int?,
    onHardwareVolume: (Boolean) -> Unit,
    onAutoPause: (Boolean) -> Unit,
    onSleep: (Int) -> Unit,
    onCancelSleep: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = Panel) {
        Column(
            Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Remote Options", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
            OptionToggle(
                title = "Hardware Volume",
                subtitle = "Phone volume keys control the TV while VioTV is open",
                checked = hardwareVolumeEnabled,
                onChecked = onHardwareVolume,
            )
            OptionToggle(
                title = "Auto-pause TV on incoming call",
                subtitle = "Pauses the TV once when a call rings",
                checked = autoPauseOnCall,
                onChecked = onAutoPause,
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Sleep Timer", color = TextPrimary, fontWeight = FontWeight.Medium, fontSize = 15.sp)
                Text(
                    if (sleepMinutes != null) "TV turns off in ${sleepMinutes}m" else "Turn the TV off after a delay",
                    color = TextMuted,
                    fontSize = 12.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    SleepTimer.PRESETS.forEach { minutes ->
                        SleepChip(
                            label = "${minutes}m",
                            selected = false,
                            modifier = Modifier.weight(1f),
                        ) { onSleep(minutes) }
                    }
                }
                if (sleepMinutes != null) {
                    SleepChip(label = "Cancel", selected = true, modifier = Modifier.fillMaxWidth(), onClick = onCancelSleep)
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(PanelAlt)
                    .border(1.dp, Line, RoundedCornerShape(16.dp))
                    .clickable {
                        requestQuickSettingsTile(context)
                    }
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text("Quick Settings tile", color = TextPrimary, fontWeight = FontWeight.Medium, fontSize = 15.sp)
                Text(
                    "Add the VioTV tile to the pull-down shade for one-tap access.",
                    color = TextMuted,
                    fontSize = 12.sp,
                )
                Text("Add tile", color = Ice, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun OptionToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChecked: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontWeight = FontWeight.Medium, fontSize = 15.sp)
            Text(subtitle, color = TextMuted, fontSize = 12.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChecked,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Night,
                checkedTrackColor = Ice,
                uncheckedThumbColor = TextMuted,
                uncheckedTrackColor = PanelAlt,
            ),
        )
    }
}

@Composable
private fun SleepChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Text(
        label,
        color = if (selected) Night else TextPrimary,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) Ice else PanelAlt)
            .border(1.dp, Line, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
    )
}

private fun requestQuickSettingsTile(context: android.content.Context) {
    if (Build.VERSION.SDK_INT >= 33) {
        val manager = context.getSystemService(StatusBarManager::class.java)
        if (manager != null) {
            manager.requestAddTileService(
                ComponentName(context, VioTvTileService::class.java),
                context.getString(R.string.tile_label),
                Icon.createWithResource(context, R.drawable.ic_tile_viotv),
                context.mainExecutor,
            ) { }
            return
        }
    }
    Toast.makeText(
        context,
        "Open Quick Settings, tap edit, and add the VioTV tile.",
        Toast.LENGTH_LONG,
    ).show()
}
