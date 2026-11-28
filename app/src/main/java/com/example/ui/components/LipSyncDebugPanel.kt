package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.avatar.LipSyncFrame
import com.example.avatar.LipSyncSpeakingStatus
import com.example.ui.theme.ConnectingAmber
import com.example.ui.theme.HairlineOutline
import com.example.ui.theme.JasmineCream
import com.example.ui.theme.ListeningEmerald
import com.example.ui.theme.MarigoldGold
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.SoftAmberGlow
import com.example.ui.theme.SoftIvory
import com.example.ui.theme.WarmGlassElevated
import com.example.ui.theme.WarmTaupe
import java.util.Locale

/**
 * Compact, translucent real-time debug telemetry panel for [com.example.avatar.LipSyncController].
 * Displays live audio level, smoothed jaw blendshape (`jawOpen`) value, speaking status
 * (including user-speech lock state), warm smile level, active viseme, and honest sync mode.
 */
@Composable
fun LipSyncDebugPanel(
    frame: LipSyncFrame,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColor = when (frame.speakingStatus) {
        LipSyncSpeakingStatus.AI_SPEAKING -> MarigoldGold
        LipSyncSpeakingStatus.USER_SPEAKING_LOCKED -> ListeningEmerald
        LipSyncSpeakingStatus.NEUTRAL_IDLE -> MutedSlate
    }

    val audioPct = (frame.audioLevel.coerceIn(0f, 1f) * 100f).toInt()
    val jawFormatted = String.format(Locale.US, "%.2f", frame.jawOpen.coerceIn(0f, 1f))
    val smileFormatted = String.format(Locale.US, "%.2f", frame.mouthSmile.coerceIn(0f, 1f))
    val visemeLabel = frame.activeViseme?.name?.removePrefix("VISEME_") ?: "NEUTRAL"

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("lipsync_debug_panel"),
        shape = RoundedCornerShape(18.dp),
        color = WarmGlassElevated,
        border = BorderStroke(1.dp, HairlineOutline)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header row: title + sync mode pill + dismiss button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = null,
                        tint = MarigoldGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.lipsync_debug_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = SoftAmberGlow
                    )
                }

                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("lipsync_debug_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.lipsync_debug_toggle),
                        tint = WarmTaupe,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Speaking Status Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.lipsync_debug_speaking_status),
                    style = MaterialTheme.typography.labelSmall,
                    color = WarmTaupe
                )
                Surface(
                    shape = CircleShape,
                    color = statusColor.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.65f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Text(
                            text = frame.speakingStatus.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = JasmineCream,
                            modifier = Modifier.testTag("lipsync_debug_status_text")
                        )
                    }
                }
            }

            // Audio Level Meter
            DebugMetricMeter(
                label = stringResource(R.string.lipsync_debug_audio_level),
                valueText = "$audioPct%",
                progress = frame.audioLevel,
                barColor = ListeningEmerald,
                valueTag = "lipsync_debug_audio_value"
            )

            // Jaw Blendshape Meter
            DebugMetricMeter(
                label = stringResource(R.string.lipsync_debug_jaw_blendshape),
                valueText = jawFormatted,
                progress = frame.jawOpen,
                barColor = MarigoldGold,
                valueTag = "lipsync_debug_jaw_value"
            )

            // Footer telemetry: Smile, Viseme, Honest Sync Mode
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${stringResource(R.string.lipsync_debug_smile_label)}: $smileFormatted  •  ${stringResource(R.string.lipsync_debug_viseme_label)}: $visemeLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = SoftIvory,
                    modifier = Modifier.testTag("lipsync_debug_viseme_text")
                )
                Text(
                    text = frame.syncMode.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = ConnectingAmber,
                    modifier = Modifier.testTag("lipsync_debug_mode_text")
                )
            }
        }
    }
}

@Composable
private fun DebugMetricMeter(
    label: String,
    valueText: String,
    progress: Float,
    barColor: Color,
    valueTag: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = WarmTaupe
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = JasmineCream,
                modifier = Modifier.testTag(valueTag)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(Color(0x33FFFFFF))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(barColor)
            )
        }
    }
}
