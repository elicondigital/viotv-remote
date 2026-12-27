package dev.tvhome.remote.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.tvhome.remote.protocol.AppShortcut
import dev.tvhome.remote.protocol.RemoteKeyCode
import kotlinx.coroutines.withTimeoutOrNull

@Composable
internal fun RemotePad(
    state: RemoteScreenState,
    onKey: (Int) -> Unit,
    onTrackpadMode: (Boolean) -> Unit,
    onTrackpadAction: (TrackpadAction) -> Unit,
    onLaunch: (AppShortcut) -> Unit,
    onCustom: () -> Unit,
    onKeyboard: () -> Unit,
    onTvVoiceStart: () -> Unit,
    onTvVoiceStop: () -> Unit,
    onPhoneDictation: () -> Unit,
    onDisconnect: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ShortcutRow(
            shortcuts = state.shortcuts,
            onLaunch = onLaunch,
            onCustom = onCustom,
        )
        ModeToggle(
            trackpadEnabled = state.trackpadEnabled,
            onTrackpadMode = onTrackpadMode,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                if (state.trackpadEnabled) {
                    Trackpad(onTrackpadAction, Modifier.fillMaxSize())
                } else {
                    Dpad(onKey, Modifier.fillMaxSize())
                }
            }
            VolumeRocker(
                modifier = Modifier
                    .width(68.dp)
                    .fillMaxHeight(),
                onVolumeUp = { onKey(RemoteKeyCode.VOLUME_UP) },
                onVolumeDown = { onKey(RemoteKeyCode.VOLUME_DOWN) },
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            RoundIcon(Icons.AutoMirrored.Filled.ArrowBack, "Back") { onKey(RemoteKeyCode.BACK) }
            RoundIcon(Icons.Default.Home, "Home") { onKey(RemoteKeyCode.HOME) }
            RoundIcon(Icons.Default.Menu, "Menu") { onKey(RemoteKeyCode.MENU) }
            RoundIcon(Icons.Default.Settings, "Settings") { onKey(RemoteKeyCode.SETTINGS) }
        }
        MediaRow(onKey)
        BottomActionRow(
            tvVoiceActive = state.tvVoiceActive,
            dictationActive = state.phoneDictationActive,
            onKeyboard = onKeyboard,
            onTvVoiceStart = onTvVoiceStart,
            onTvVoiceStop = onTvVoiceStop,
            onPhoneDictation = onPhoneDictation,
            onDisconnect = onDisconnect,
        )
    }
}

@Composable
private fun ShortcutRow(
    shortcuts: List<AppShortcut>,
    onLaunch: (AppShortcut) -> Unit,
    onCustom: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        shortcuts.forEach { shortcut ->
            ShortcutTile(
                label = shortcutLabel(shortcut),
                tint = shortcutTint(shortcut.id),
                mark = shortcutMark(shortcut.id),
                modifier = Modifier.weight(1f),
            ) { onLaunch(shortcut) }
        }
        ShortcutTile(
            label = "Link",
            tint = Ice,
            icon = Icons.Default.Link,
            modifier = Modifier.weight(1f),
            onClick = onCustom,
        )
    }
}

@Composable
private fun ShortcutTile(
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
    mark: String? = null,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(PanelAlt)
                .border(1.dp, Line, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
            } else {
                Text(mark ?: label.take(1), color = tint, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
        Text(
            label,
            color = TextMuted,
            fontSize = 9.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ModeToggle(trackpadEnabled: Boolean, onTrackpadMode: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Panel)
            .border(1.dp, Line, RoundedCornerShape(20.dp))
            .padding(3.dp),
    ) {
        ModeChip("Trackpad", selected = trackpadEnabled, Modifier.weight(1f)) { onTrackpadMode(true) }
        ModeChip("D-pad", selected = !trackpadEnabled, Modifier.weight(1f)) { onTrackpadMode(false) }
    }
}

@Composable
private fun ModeChip(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) Ice else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (selected) Night else TextMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun Trackpad(onAction: (TrackpadAction) -> Unit, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val swipeThresholdPx = with(density) { TrackpadGesture.DEFAULT_SWIPE_THRESHOLD_DP.dp.toPx() }
    Box(
        modifier = modifier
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
        Canvas(Modifier.fillMaxSize()) {
            val step = 18.dp.toPx()
            val radius = 1.5.dp.toPx()
            var y = step
            while (y < size.height - step / 2f) {
                var x = step
                while (x < size.width - step / 2f) {
                    drawCircle(Line.copy(alpha = 0.7f), radius = radius, center = Offset(x, y))
                    x += step
                }
                y += step
            }
        }
        Text("Swipe to move · tap for OK", color = TextMuted, textAlign = TextAlign.Center, fontSize = 13.sp)
    }
}

@Composable
private fun Dpad(onKey: (Int) -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth, maxHeight)
        val key = (side * 0.28f).coerceIn(44.dp, 68.dp)
        val ok = (side * 0.34f).coerceIn(56.dp, 84.dp)
        Box(
            modifier = Modifier
                .size(side)
                .clip(CircleShape)
                .background(Panel)
                .border(1.dp, Line, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                DpadKey("▲", key) { onKey(RemoteKeyCode.DPAD_UP) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DpadKey("◀", key) { onKey(RemoteKeyCode.DPAD_LEFT) }
                    Box(
                        modifier = Modifier
                            .size(ok)
                            .clip(CircleShape)
                            .background(Ice)
                            .clickable { onKey(RemoteKeyCode.DPAD_CENTER) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("OK", color = Night, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                    DpadKey("▶", key) { onKey(RemoteKeyCode.DPAD_RIGHT) }
                }
                DpadKey("▼", key) { onKey(RemoteKeyCode.DPAD_DOWN) }
            }
        }
    }
}

@Composable
private fun VolumeRocker(
    modifier: Modifier,
    onVolumeUp: () -> Unit,
    onVolumeDown: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(32.dp))
            .background(Panel)
            .border(1.dp, Line, RoundedCornerShape(32.dp)),
    ) {
        VolumeHalf(
            icon = RemoteIcons.VolumeUp,
            label = "Volume up",
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            onStep = onVolumeUp,
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Line),
        )
        VolumeHalf(
            icon = RemoteIcons.VolumeDown,
            label = "Volume down",
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            onStep = onVolumeDown,
        )
    }
}

@Composable
private fun VolumeHalf(
    icon: ImageVector,
    label: String,
    modifier: Modifier,
    onStep: () -> Unit,
) {
    Box(
        modifier = modifier
            .semantics { contentDescription = label }
            .pointerInput(label) {
                awaitEachGesture {
                    awaitFirstDown()
                    onStep()
                    var repeating = false
                    while (true) {
                        val wait = if (repeating) 150L else 380L
                        val event = withTimeoutOrNull(wait) { awaitPointerEvent() }
                        if (event == null) {
                            repeating = true
                            onStep()
                            continue
                        }
                        val change = event.changes.firstOrNull() ?: break
                        if (change.changedToUp() || !change.pressed) break
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = Ice, modifier = Modifier.size(26.dp))
    }
}

@Composable
private fun MediaRow(onKey: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MediaButton(
            icon = Icons.Default.FastRewind,
            label = "Rewind",
            modifier = Modifier.weight(1f),
        ) { onKey(RemoteKeyCode.MEDIA_REWIND) }
        Box(
            modifier = Modifier
                .weight(1.35f)
                .height(48.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Ice)
                .clickable { onKey(RemoteKeyCode.MEDIA_PLAY_PAUSE) }
                .semantics { contentDescription = "Play or pause" },
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Night)
                Icon(Icons.Default.Pause, contentDescription = null, tint = Night)
            }
        }
        MediaButton(
            icon = Icons.Default.FastForward,
            label = "Fast forward",
            modifier = Modifier.weight(1f),
        ) { onKey(RemoteKeyCode.MEDIA_FAST_FORWARD) }
    }
}

@Composable
private fun MediaButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(PanelAlt)
            .border(1.dp, Line, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = Ice)
    }
}

@Composable
private fun BottomActionRow(
    tvVoiceActive: Boolean,
    dictationActive: Boolean,
    onKeyboard: () -> Unit,
    onTvVoiceStart: () -> Unit,
    onTvVoiceStop: () -> Unit,
    onPhoneDictation: () -> Unit,
    onDisconnect: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SquareIconButton(
            icon = Icons.Default.Keyboard,
            label = "Keyboard",
            tint = Ice,
            background = PanelAlt,
            onClick = onKeyboard,
        )
        Spacer(Modifier.weight(1f))
        HoldCircleButton(
            icon = RemoteIcons.TvMic,
            label = "TV Mic",
            active = tvVoiceActive,
            idleFill = Ice,
            idleTint = Night,
            onPress = onTvVoiceStart,
            onRelease = onTvVoiceStop,
        )
        Spacer(Modifier.width(16.dp))
        HoldCircleButton(
            icon = RemoteIcons.Dictate,
            label = "Dictate",
            active = dictationActive,
            idleFill = Mint,
            idleTint = Night,
            onPress = onPhoneDictation,
            onRelease = {},
        )
        Spacer(Modifier.weight(1f))
        SquareIconButton(
            icon = RemoteIcons.Unplug,
            label = "Disconnect",
            tint = Color(0xFFD7A0A8),
            background = Color(0xFF1A1520),
            border = Color(0xFF4A3040),
            onClick = onDisconnect,
        )
    }
}

@Composable
private fun SquareIconButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    background: Color,
    onClick: () -> Unit,
    border: Color = Line,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(background)
            .border(1.dp, border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = tint)
    }
}

@Composable
private fun HoldCircleButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    idleFill: Color,
    idleTint: Color,
    onPress: () -> Unit,
    onRelease: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(58.dp)
            .clip(CircleShape)
            .background(if (active) Mint else idleFill)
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
        Icon(icon, contentDescription = label, tint = if (active) Night else idleTint)
    }
}

@Composable
internal fun RoundIcon(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(46.dp)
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
private fun DpadKey(label: String, size: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .padding(3.dp)
            .size(size)
            .clip(RoundedCornerShape(16.dp))
            .background(PanelAlt)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = TextPrimary, fontSize = 20.sp)
    }
}

private fun shortcutLabel(shortcut: AppShortcut): String = when (shortcut.id) {
    "prime" -> "Prime"
    "appletv" -> "Apple TV"
    else -> shortcut.label
}

private fun shortcutMark(id: String): String = when (id) {
    "netflix" -> "N"
    "prime" -> "P"
    "appletv" -> "TV"
    "plex" -> "Px"
    "youtube" -> "YT"
    else -> id.take(1).uppercase()
}

private fun shortcutTint(id: String): Color = when (id) {
    "netflix" -> Color(0xFFE50914)
    "prime" -> Color(0xFF00A8E1)
    "appletv" -> Color(0xFFE8F7FF)
    "plex" -> Color(0xFFE5A00D)
    "youtube" -> Color(0xFFFF0033)
    else -> Ice
}
