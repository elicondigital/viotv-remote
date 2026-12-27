package dev.tvhome.remote.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.tvhome.remote.update.AvailableUpdate

data class UpdateBannerState(
    val update: AvailableUpdate? = null,
    val downloading: Boolean = false,
    val progress: Int = 0,
    val message: String? = null,
    val dismissed: Boolean = false,
) {
    val visible: Boolean
        get() = !dismissed && (update != null || !message.isNullOrBlank())
}

@Composable
internal fun UpdateBanner(
    state: UpdateBannerState,
    onUpdate: () -> Unit,
    onDismiss: () -> Unit,
) {
    AnimatedVisibility(
        visible = state.visible,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Panel)
                .border(1.dp, Line, RoundedCornerShape(14.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val label = when {
                state.downloading -> "Downloading... ${state.progress}%"
                !state.message.isNullOrBlank() -> state.message
                state.update != null -> "v${state.update.versionName} available"
                else -> ""
            }
            Text(
                label,
                color = TextPrimary,
                fontSize = 12.sp,
                modifier = Modifier.weight(1f),
                maxLines = 1,
            )
            if (!state.downloading && state.update != null) {
                Text(
                    "Update",
                    color = Night,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Ice)
                        .clickable(onClick = onUpdate)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            Text(
                "×",
                color = TextMuted,
                fontSize = 16.sp,
                modifier = Modifier
                    .semantics { contentDescription = "Dismiss update" }
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 4.dp),
            )
        }
    }
}
