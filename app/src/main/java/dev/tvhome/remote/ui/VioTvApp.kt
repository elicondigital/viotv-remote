package dev.tvhome.remote.ui

import android.Manifest
import android.content.pm.PackageManager
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tvhome.remote.MicAction
import dev.tvhome.remote.data.ConnectionStatus
import dev.tvhome.remote.protocol.RemoteKeyCode

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VioTvApp(
    viewModel: RemoteViewModel,
    onNeedMic: (MicAction) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val view = LocalView.current
    val context = LocalContext.current
    var manualIp by remember { mutableStateOf("") }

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Header(
                state = state,
                onPower = if (state.snapshot.status == ConnectionStatus.CONNECTED) {
                    {
                        haptic()
                        viewModel.key(RemoteKeyCode.POWER)
                    }
                } else {
                    null
                },
            )
            if (state.snapshot.status != ConnectionStatus.CONNECTED) {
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
            } else {
                RemotePad(
                    state = state,
                    onKey = {
                        haptic()
                        viewModel.key(it)
                    },
                    onTrackpad = { viewModel.toggleTrackpad() },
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
            state.banner?.let {
                Text(it, color = Warn, fontSize = 13.sp)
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
                    placeholder = { Text("https://… or app://") },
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
            onDictate = {
                requestMic(MicAction.PHONE_DICTATION) { viewModel.startPhoneDictation() }
            },
            onDismiss = { viewModel.openKeyboard(false) },
        )
    }
}

@Composable
private fun Header(state: RemoteScreenState, onPower: (() -> Unit)? = null) {
    val status = state.snapshot.status
    val color = when (status) {
        ConnectionStatus.CONNECTED -> Mint
        ConnectionStatus.RECONNECTING, ConnectionStatus.CONNECTING, ConnectionStatus.PAIRING -> Warn
        else -> TextMuted
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text("VioTV", color = TextPrimary, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text(
                state.snapshot.activeDevice?.name ?: "Google TV companion",
                color = TextMuted,
                fontSize = 13.sp,
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(Panel)
                .border(1.dp, Line, RoundedCornerShape(20.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color),
            )
            Spacer(Modifier.width(8.dp))
            Text(state.snapshot.statusDetail, color = color, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
        if (onPower != null) {
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Panel)
                    .border(1.dp, Line, CircleShape)
                    .clickable(onClick = onPower),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.PowerSettingsNew, contentDescription = "Power", tint = Ice)
            }
        }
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
            Text("Scanning the local network…", color = TextMuted, fontSize = 13.sp)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RemotePad(
    state: RemoteScreenState,
    onKey: (Int) -> Unit,
    onTrackpad: () -> Unit,
    onTrackpadAction: (TrackpadAction) -> Unit,
    onLaunch: (dev.tvhome.remote.protocol.AppShortcut) -> Unit,
    onCustom: () -> Unit,
    onKeyboard: () -> Unit,
    onTvVoiceStart: () -> Unit,
    onTvVoiceStop: () -> Unit,
    onPhoneDictation: () -> Unit,
    onDisconnect: () -> Unit,
) {
    PanelCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(if (state.trackpadEnabled) "Trackpad" else "D-pad", color = TextPrimary, fontWeight = FontWeight.SemiBold)
            TextButton(onClick = onTrackpad) {
                Text(if (state.trackpadEnabled) "Use D-pad" else "Use trackpad", color = Ice)
            }
        }
        if (state.trackpadEnabled) {
            Trackpad(onTrackpadAction)
        } else {
            Dpad(onKey)
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        RoundIcon(Icons.AutoMirrored.Filled.ArrowBack, "Back") { onKey(RemoteKeyCode.BACK) }
        RoundIcon(Icons.Default.Home, "Home") { onKey(RemoteKeyCode.HOME) }
        RoundIcon(Icons.Default.Menu, "Menu") { onKey(RemoteKeyCode.MENU) }
        RoundIcon(Icons.Default.Settings, "Settings") { onKey(RemoteKeyCode.SETTINGS) }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Pill("Vol −", Modifier.weight(1f)) { onKey(RemoteKeyCode.VOLUME_DOWN) }
        Pill(if (state.snapshot.volumeMuted) "Unmute" else "Mute", Modifier.weight(1f)) { onKey(RemoteKeyCode.VOLUME_MUTE) }
        Pill("Vol +", Modifier.weight(1f)) { onKey(RemoteKeyCode.VOLUME_UP) }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Pill("Rewind", Modifier.weight(1f)) { onKey(RemoteKeyCode.MEDIA_REWIND) }
        Pill("Play/Pause", Modifier.weight(1f)) { onKey(RemoteKeyCode.MEDIA_PLAY_PAUSE) }
        Pill("Forward", Modifier.weight(1f)) { onKey(RemoteKeyCode.MEDIA_FAST_FORWARD) }
    }

    Text("Apps", color = TextMuted, fontSize = 12.sp)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        state.shortcuts.forEach { shortcut ->
            Pill(shortcut.label) { onLaunch(shortcut) }
        }
        Pill("Custom link", onClick = onCustom)
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Pill("Keyboard", Modifier.weight(1f), icon = Icons.Default.Keyboard, onClick = onKeyboard)
        MicButton(
            active = state.tvVoiceActive,
            label = "TV mic",
            onPress = onTvVoiceStart,
            onRelease = onTvVoiceStop,
        )
        MicButton(
            active = state.phoneDictationActive,
            label = "Dictate",
            onPress = onPhoneDictation,
            onRelease = {},
        )
    }
    TextButton(onClick = onDisconnect) { Text("Disconnect", color = TextMuted) }
}

@Composable
private fun Dpad(onKey: (Int) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        DpadKey("▲") { onKey(RemoteKeyCode.DPAD_UP) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            DpadKey("◀") { onKey(RemoteKeyCode.DPAD_LEFT) }
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(Ice)
                    .clickable { onKey(RemoteKeyCode.DPAD_CENTER) },
                contentAlignment = Alignment.Center,
            ) {
                Text("OK", color = Night, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            }
            DpadKey("▶") { onKey(RemoteKeyCode.DPAD_RIGHT) }
        }
        DpadKey("▼") { onKey(RemoteKeyCode.DPAD_DOWN) }
    }
}

@Composable
private fun Trackpad(onAction: (TrackpadAction) -> Unit) {
    val density = LocalDensity.current
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val swipeThresholdPx = with(density) { TrackpadGesture.DEFAULT_SWIPE_THRESHOLD_DP.dp.toPx() }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(PanelAlt)
            .border(1.dp, Line, RoundedCornerShape(24.dp))
            .pointerInput(touchSlop, swipeThresholdPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var dx = 0f
                    var dy = 0f
                    val pointerId = down.id
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        val delta = change.positionChange()
                        dx += delta.x
                        dy += delta.y
                        change.consume()
                        if (change.changedToUp() || !change.pressed) {
                            onAction(
                                TrackpadGesture.resolve(
                                    dx = dx,
                                    dy = dy,
                                    tapSlopPx = touchSlop,
                                    swipeThresholdPx = swipeThresholdPx,
                                ),
                            )
                            break
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text("Swipe to move · tap for OK", color = TextMuted, textAlign = TextAlign.Center)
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
                if (busy) Text("Waiting for the TV…", color = Warn)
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
                Pill("Enter / Search", Modifier.weight(1f), onClick = onEnter)
                Pill(if (dictating) "Listening…" else "Dictate", Modifier.weight(1f), icon = Icons.Default.Mic, onClick = onDictate)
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
private fun RoundIcon(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(Panel)
                .border(1.dp, Line, CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = label, tint = Ice)
        }
        Text(label, color = TextMuted, fontSize = 10.sp)
    }
}

@Composable
private fun DpadKey(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .padding(6.dp)
            .size(64.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(PanelAlt)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = TextPrimary, fontSize = 22.sp)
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

@Composable
private fun MicButton(active: Boolean, label: String, onPress: () -> Unit, onRelease: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(if (active) Mint else PanelAlt)
                .pointerInput(active) {
                    detectDragGestures(
                        onDragStart = { onPress() },
                        onDragEnd = { onRelease() },
                        onDragCancel = { onRelease() },
                        onDrag = { change, _ -> change.consume() },
                    )
                }
                .clickable {
                    if (active) onRelease() else onPress()
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Default.Mic, contentDescription = label, tint = if (active) Night else Ice)
        }
        Text(label, color = TextMuted, fontSize = 10.sp)
    }
}
