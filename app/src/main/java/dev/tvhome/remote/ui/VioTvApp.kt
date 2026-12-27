package dev.tvhome.remote.ui

import android.Manifest
import android.content.pm.PackageManager
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tvhome.remote.MicAction
import dev.tvhome.remote.data.ConnectionStatus
import dev.tvhome.remote.protocol.RemoteKeyCode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VioTvApp(
    viewModel: RemoteViewModel,
    onNeedMic: (MicAction) -> Unit,
    onNeedNotifications: () -> Unit = {},
    onNeedPhoneState: () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val view = LocalView.current
    val context = LocalContext.current
    var manualIp by remember { mutableStateOf("") }
    val connected = state.snapshot.status == ConnectionStatus.CONNECTED
    LaunchedEffect(connected) {
        if (connected) onNeedNotifications()
    }

    fun haptic() {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    fun requestMic(action: MicAction, start: () -> Unit) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) start() else onNeedMic(action)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Night, Color(0xFF0B1220), Night))),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Header(
                state = state,
                onOpenOptions = {
                    haptic()
                    viewModel.openOptions(true)
                },
                onMute = if (connected) {
                    {
                        haptic()
                        viewModel.key(RemoteKeyCode.VOLUME_MUTE)
                    }
                } else {
                    null
                },
                onPower = if (connected) {
                    {
                        haptic()
                        viewModel.key(RemoteKeyCode.POWER)
                    }
                } else {
                    null
                },
            )
            UpdateBanner(
                state = state.updateBanner,
                onUpdate = { viewModel.startUpdate() },
                onDismiss = { viewModel.dismissUpdate() },
            )
            if (connected) {
                state.banner?.let {
                    Text(it, color = Warn, fontSize = 12.sp, maxLines = 1)
                }
            }
            if (!connected) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    DiscoveryPanel(
                        state = state,
                        manualIp = manualIp,
                        onManualIp = { manualIp = it },
                        onConnectManual = {
                            haptic()
                            viewModel.addManualIp(manualIp)
                        },
                        onSelectDiscovered = {
                            haptic()
                            viewModel.selectDiscovered(it)
                        },
                        onSelectSaved = {
                            haptic()
                            viewModel.selectSaved(it)
                        },
                        onRefresh = { viewModel.startDiscovery() },
                    )
                    state.banner?.let {
                        Text(it, color = Warn, fontSize = 13.sp)
                    }
                }
            } else {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                RemotePad(
                    state = state,
                    onKey = {
                        haptic()
                        viewModel.key(it)
                    },
                    onTrackpadMode = { viewModel.setTrackpadEnabled(it) },
                    onTrackpadAction = { action ->
                        haptic()
                        viewModel.trackpad(action)
                    },
                    onLaunch = {
                        haptic()
                        viewModel.launch(it)
                    },
                    onCustom = { viewModel.toggleCustomLink(true) },
                    onKeyboard = { viewModel.openKeyboard(true) },
                    onTvVoiceStart = {
                        haptic()
                        requestMic(MicAction.TV_VOICE) { viewModel.startTvVoice() }
                    },
                    onTvVoiceStop = { viewModel.stopTvVoice() },
                    onPhoneDictation = {
                        haptic()
                        requestMic(MicAction.PHONE_DICTATION) { viewModel.startPhoneDictation() }
                    },
                    onDisconnect = { viewModel.disconnect() },
                )
                }
            }
        }
    }

    if (state.pairingDevice != null) {
        PairingDialog(
            deviceName = state.pairingDevice?.name ?: "TV",
            busy = state.pairingBusy,
            error = state.pairingError,
            onSubmit = { viewModel.submitPin(it) },
            onDismiss = { viewModel.cancelPairing() },
        )
    }

    if (state.showCustomLink) {
        AlertDialog(
            onDismissRequest = { viewModel.toggleCustomLink(false) },
            title = { Text("Launch a deep link") },
            text = {
                OutlinedTextField(
                    value = state.customLinkDraft,
                    onValueChange = viewModel::setCustomLinkDraft,
                    placeholder = { Text("https://... or app://") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.launchCustom() }) { Text("Launch") }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.toggleCustomLink(false) }) { Text("Cancel") }
            },
        )
    }

    if (state.keyboardOpen) {
        KeyboardSheet(
            draft = state.keyboardDraft,
            fieldLabel = state.snapshot.imeFieldLabel,
            customKeyboard = state.snapshot.customKeyboardLikely,
            dictating = state.phoneDictationActive,
            onDraft = viewModel::setKeyboardDraft,
            onSend = { viewModel.sendKeyboard() },
            onBackspace = { viewModel.keyboardBackspace() },
            onClear = { viewModel.keyboardClear() },
            onEnter = { viewModel.keyboardEnter() },
            onPaste = { viewModel.pasteClipboard() },
            onDictate = {
                requestMic(MicAction.PHONE_DICTATION) { viewModel.startPhoneDictation() }
            },
            onDismiss = { viewModel.openKeyboard(false) },
        )
    }

    if (state.optionsOpen) {
        RemoteOptionsSheet(
            hardwareVolumeEnabled = state.hardwareVolumeEnabled,
            autoPauseOnCall = state.autoPauseOnCall,
            sleepMinutes = state.sleepMinutes,
            onHardwareVolume = viewModel::setHardwareVolumeEnabled,
            onAutoPause = { enabled ->
                if (enabled) {
                    viewModel.setAutoPauseOnCall(true)
                    onNeedPhoneState()
                } else {
                    viewModel.setAutoPauseOnCall(false)
                }
            },
            onSleep = viewModel::startSleepTimer,
            onCancelSleep = viewModel::cancelSleepTimer,
            onDismiss = { viewModel.openOptions(false) },
        )
    }
}

@Composable
private fun Header(
    state: RemoteScreenState,
    onOpenOptions: () -> Unit,
    onMute: (() -> Unit)? = null,
    onPower: (() -> Unit)? = null,
) {
    val status = state.snapshot.status
    val color = when (status) {
        ConnectionStatus.CONNECTED -> Mint
        ConnectionStatus.RECONNECTING, ConnectionStatus.CONNECTING, ConnectionStatus.PAIRING -> Warn
        else -> TextMuted
    }
    val pill = if (status == ConnectionStatus.CONNECTED) "Connected" else state.snapshot.statusDetail
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text("VioTV", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(
                state.snapshot.activeDevice?.name ?: "Google TV companion",
                color = TextMuted,
                fontSize = 12.sp,
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(Panel)
                .border(1.dp, Line, RoundedCornerShape(20.dp))
                .clickable(onClick = onOpenOptions)
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color),
            )
            Spacer(Modifier.width(6.dp))
            Text(pill, color = color, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.width(4.dp))
            Icon(
                Icons.Default.Tune,
                contentDescription = "Remote Options",
                tint = color,
                modifier = Modifier.size(14.dp),
            )
            Icon(
                Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(14.dp),
            )
        }
        state.sleepMinutes?.let { minutes ->
            Spacer(Modifier.width(6.dp))
            Text(
                "${minutes}m",
                color = Night,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Mint)
                    .padding(horizontal = 7.dp, vertical = 4.dp),
            )
        }
        if (onMute != null) {
            Spacer(Modifier.width(8.dp))
            HeaderIconButton(
                icon = Icons.AutoMirrored.Filled.VolumeOff,
                label = "Mute",
                tint = Ice,
                onClick = onMute,
            )
        }
        if (onPower != null) {
            Spacer(Modifier.width(8.dp))
            HeaderIconButton(
                icon = Icons.Default.PowerSettingsNew,
                label = "Power",
                tint = Color(0xFFE07A86),
                onClick = onPower,
            )
        }
    }
}

@Composable
private fun HeaderIconButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Panel)
            .border(1.dp, Line, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = tint)
    }
}

@Composable
private fun DiscoveryPanel(
    state: RemoteScreenState,
    manualIp: String,
    onManualIp: (String) -> Unit,
    onConnectManual: () -> Unit,
    onSelectDiscovered: (dev.tvhome.remote.discovery.DiscoveredTv) -> Unit,
    onSelectSaved: (dev.tvhome.remote.data.SavedDevice) -> Unit,
    onRefresh: () -> Unit,
) {
    PanelCard {
        Text("Find your TV", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        Text(
            "VioTV looks for _androidtvremote2._tcp on this Wi-Fi. You can also type the TV IP.",
            color = TextMuted,
            fontSize = 13.sp,
        )
        Spacer(Modifier.height(8.dp))
        if (state.saved.isNotEmpty()) {
            Text("Paired", color = Ice, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            state.saved.forEach { device ->
                DeviceRow(device.name, "${device.host} · ${if (device.paired) "saved" else "new"}") {
                    onSelectSaved(device)
                }
            }
        }
        Text("Nearby", color = Ice, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        if (state.discovered.isEmpty()) {
            Text("Scanning the local network...", color = TextMuted, fontSize = 13.sp)
        } else {
            state.discovered.forEach { tv ->
                DeviceRow(tv.name, "${tv.host}:${tv.port}") { onSelectDiscovered(tv) }
            }
        }
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = manualIp,
            onValueChange = onManualIp,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("TV IP address") },
            singleLine = true,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onConnectManual, colors = ButtonDefaults.buttonColors(containerColor = Ice, contentColor = Night)) {
                Text("Connect")
            }
            TextButton(onClick = onRefresh) { Text("Scan again", color = Ice) }
        }
    }
}

@Composable
private fun PairingDialog(
    deviceName: String,
    busy: Boolean,
    error: String?,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pair with $deviceName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Enter the 6-character code shown on the TV.", color = TextMuted)
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it.uppercase().filter { ch -> ch.isDigit() || ch in 'A'..'F' }.take(6) },
                    singleLine = true,
                    label = { Text("TV code") },
                )
                if (busy) Text("Waiting for the TV...", color = Warn)
                error?.let { Text(it, color = Danger) }
            }
        },
        confirmButton = {
            TextButton(enabled = pin.length == 6 && !busy, onClick = { onSubmit(pin) }) { Text("Pair") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KeyboardSheet(
    draft: String,
    fieldLabel: String?,
    customKeyboard: Boolean,
    dictating: Boolean,
    onDraft: (String) -> Unit,
    onSend: () -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onEnter: () -> Unit,
    onPaste: () -> Unit,
    onDictate: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = Panel) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("TV keyboard", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
            Text(
                fieldLabel?.let { "Focused field: $it" } ?: "Type with the phone keyboard. Text is injected into the TV.",
                color = TextMuted,
                fontSize = 13.sp,
            )
            if (customKeyboard) {
                Text(
                    "This app may be using a custom on-screen keyboard that ignores system IME. Try D-pad entry, or tap the search field on the TV first.",
                    color = Warn,
                    fontSize = 12.sp,
                )
            }
            OutlinedTextField(
                value = draft,
                onValueChange = onDraft,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus),
                placeholder = { Text("Type to send to the TV") },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Send,
                ),
                keyboardActions = KeyboardActions(onSend = { onSend() }),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("Send", Modifier.weight(1f), onClick = onSend)
                Pill("Backspace", Modifier.weight(1f), onClick = onBackspace)
                Pill("Clear", Modifier.weight(1f), onClick = onClear)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("Paste", Modifier.weight(1f), icon = Icons.Default.ContentPaste, onClick = onPaste)
                Pill("Enter / Search", Modifier.weight(1f), onClick = onEnter)
                Pill(if (dictating) "Listening..." else "Dictate", Modifier.weight(1f), icon = Icons.Default.Mic, onClick = onDictate)
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun PanelCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Panel)
            .border(1.dp, Line, RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = { content() },
    )
}

@Composable
private fun DeviceRow(title: String, subtitle: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(PanelAlt)
            .clickable(onClick = onClick)
            .padding(12.dp),
    ) {
        Text(title, color = TextPrimary, fontWeight = FontWeight.Medium)
        Text(subtitle, color = TextMuted, fontSize = 12.sp)
    }
}

@Composable
private fun Pill(
    label: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(PanelAlt)
            .border(1.dp, Line, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = Ice, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}
