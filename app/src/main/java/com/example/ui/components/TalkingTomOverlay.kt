package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.SentimentVerySatisfied
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.avatar.ActiveTouchReaction
import com.example.avatar.TalkingMode
import com.example.avatar.TomEchoPhase
import com.example.avatar.TouchReactionType
import com.example.avatar.VoicePitchPreset
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.DeepSandalwood
import com.example.ui.theme.HairlineOutline
import com.example.ui.theme.JasmineCream
import com.example.ui.theme.ListeningEmerald
import com.example.ui.theme.LocalAmmaColors
import com.example.ui.theme.LocalAmmaTamilTypography
import com.example.ui.theme.MarigoldGold
import com.example.ui.theme.SoftAmberGlow
import com.example.ui.theme.SoftIvory
import com.example.ui.theme.TamilCaptionTextStyle
import com.example.ui.theme.TamilTranscriptTextStyle
import com.example.ui.theme.WarmGlassElevated
import com.example.ui.theme.WarmGlassSurface
import com.example.ui.theme.WarmTaupe
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-screen floating particle burst + Tamil reaction bubble displayed whenever the user
 * taps/pets Amma's face or presses one of the Talking Tom interactive action buttons.
 */
@Composable
fun TalkingTomReactionEffectsLayer(
    activeReaction: ActiveTouchReaction?,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        // 1. Animated playful floating particles (hearts, golden sparkles, coffee steam)
        if (activeReaction != null) {
            val p = activeReaction.progress.coerceIn(0f, 1f)
            val particleColor = when (activeReaction.type) {
                TouchReactionType.HEART_LOVE,
                TouchReactionType.CHEEK_PET -> Color(0xFFFF6B8B)
                TouchReactionType.FILTER_COFFEE -> Color(0xFFFFD8A8)
                TouchReactionType.TICKLE,
                TouchReactionType.LAUGH -> MarigoldGold
                else -> SoftAmberGlow
            }
            val isHeart = activeReaction.type == TouchReactionType.HEART_LOVE ||
                activeReaction.type == TouchReactionType.CHEEK_PET

            Canvas(modifier = Modifier.fillMaxSize()) {
                val originX = size.width * activeReaction.originNormX
                val originY = size.height * activeReaction.originNormY
                val alpha = (1f - p).coerceIn(0f, 1f)

                // Soft touch ripple ring at tap impact
                if (p < 0.35f) {
                    val rippleP = p / 0.35f
                    drawCircle(
                        color = particleColor.copy(alpha = (1f - rippleP) * 0.42f),
                        radius = (24.dp.toPx() + rippleP * 64.dp.toPx()),
                        center = Offset(originX, originY),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.5.dp.toPx())
                    )
                }

                // 9 rising floating hearts / sparkles fanning outward organically
                for (i in 0 until 9) {
                    val angle = -PI.toFloat() * 0.85f + (i / 8f) * PI.toFloat() * 0.70f
                    val speed = 0.72f + (i % 3) * 0.24f
                    val spreadX = cos(angle) * p * 110.dp.toPx() * speed +
                        sin(p * 8f + i * 1.3f) * 10.dp.toPx()
                    val riseY = -p * 175.dp.toPx() * speed + sin(angle) * 28.dp.toPx()
                    val px = originX + spreadX
                    val py = originY + riseY
                    val radius = (7.dp.toPx() + (i % 3) * 3.dp.toPx()) * (1f - p * 0.35f)

                    if (isHeart) {
                        drawHeartShape(
                            center = Offset(px, py),
                            size = radius * 1.9f,
                            color = particleColor.copy(alpha = alpha * 0.88f)
                        )
                    } else {
                        // Four-point golden sparkle star
                        drawSparkleStar(
                            center = Offset(px, py),
                            radius = radius * 1.35f,
                            color = particleColor.copy(alpha = alpha * 0.90f)
                        )
                    }
                }
            }
        }

        // 2. Expressive Tamil speech bubble popup positioned cleanly in the open stage below action bar
        activeReaction?.let { reaction ->
            val p = reaction.progress.coerceIn(0f, 1f)
            val bubbleAlpha = when {
                p < 0.12f -> (0.25f + (p / 0.12f) * 0.75f).coerceIn(0f, 1f)
                p > 0.78f -> ((1f - p) / 0.22f).coerceIn(0f, 1f)
                else -> 1f
            }
            val bubbleScale = when {
                p < 0.12f -> 0.88f + (p / 0.12f) * 0.12f
                p > 0.78f -> 1f - ((p - 0.78f) / 0.22f) * 0.06f
                else -> 1f
            }

            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 118.dp, start = 20.dp, end = 20.dp)
                    .graphicsLayer {
                        alpha = bubbleAlpha
                        scaleX = bubbleScale
                        scaleY = bubbleScale
                    }
                    .testTag("talking_tom_reaction_bubble"),
                shape = RoundedCornerShape(22.dp),
                color = WarmGlassElevated,
                border = BorderStroke(1.2.dp, MarigoldGold.copy(alpha = 0.72f))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = reaction.type.tamilPhrase,
                        style = TamilTranscriptTextStyle,
                        color = JasmineCream,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = reaction.type.englishHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = SoftAmberGlow,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

/**
 * Classic Talking Tom circular quick-reaction bar (Love/Bless, Filter Kaapi, Laugh/Tickle,
 * and Voice Pitch cycler) arranged in a clean, non-overlapping horizontal row.
 */
@Composable
fun TalkingTomSideActionRail(
    voicePitchPreset: VoicePitchPreset,
    talkingMode: TalkingMode,
    onHeartClick: () -> Unit,
    onCoffeeClick: () -> Unit,
    onLaughClick: () -> Unit,
    onCyclePitchClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val colors = LocalAmmaColors.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("talking_tom_action_rail"),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TomActionBubbleButton(
            icon = Icons.Default.Favorite,
            tint = Color(0xFFFF7A96),
            label = strings.actionLove,
            testTag = "tom_action_heart_button",
            onClick = onHeartClick
        )
        TomActionBubbleButton(
            icon = Icons.Default.LocalCafe,
            tint = colors.accentGlow,
            label = strings.actionCoffee,
            testTag = "tom_action_coffee_button",
            onClick = onCoffeeClick
        )
        TomActionBubbleButton(
            icon = Icons.Default.SentimentVerySatisfied,
            tint = colors.accent,
            label = strings.actionLaugh,
            testTag = "tom_action_laugh_button",
            onClick = onLaughClick
        )
        if (talkingMode == TalkingMode.REPEAT_ECHO) {
            TomActionBubbleButton(
                icon = Icons.Default.AutoFixHigh,
                tint = ListeningEmerald,
                label = voicePitchPreset.badge,
                testTag = "tom_action_pitch_button",
                onClick = onCyclePitchClick
            )
        }
    }
}

@Composable
private fun TomActionBubbleButton(
    icon: ImageVector,
    tint: Color,
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    val colors = LocalAmmaColors.current
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = colors.glassElevated,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.55f)),
        modifier = Modifier.testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.primaryText,
                maxLines = 1
            )
        }
    }
}

/**
 * Compact Talking Tom Mode Selector allowing instant switching between:
 * - **Talk & Repeat** (classic Talking Tom listen & pitch-shifted repeat with lip-sync)
 * - **AI Mother Chat** (live two-way Chennai Tamil Gemini Live conversation)
 */
@Composable
fun TalkingTomModeSwitcher(
    selectedMode: TalkingMode,
    echoPhase: TomEchoPhase,
    voicePitchPreset: VoicePitchPreset,
    onSelectMode: (TalkingMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAmmaColors.current
    val strings = LocalAppStrings.current
    val tamilTypography = LocalAmmaTamilTypography.current

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = colors.glassSurface,
            border = BorderStroke(1.dp, colors.border),
            modifier = Modifier.testTag("talking_mode_switcher")
        ) {
            Row(
                modifier = Modifier.padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TalkingMode.entries.forEach { mode ->
                    val selected = selectedMode == mode
                    val modeLabel = if (mode == TalkingMode.REPEAT_ECHO) {
                        strings.modeTalkAndRepeat
                    } else {
                        strings.modeAiMotherChat
                    }
                    Surface(
                        onClick = { onSelectMode(mode) },
                        modifier = Modifier.testTag("mode_tab_${mode.id}"),
                        shape = CircleShape,
                        color = if (selected) colors.accent else Color.Transparent
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (mode == TalkingMode.REPEAT_ECHO) {
                                    Icons.Default.RecordVoiceOver
                                } else {
                                    Icons.Default.AutoAwesome
                                },
                                contentDescription = null,
                                tint = if (selected) colors.onAccent else colors.primaryText,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = modeLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) colors.onAccent else colors.primaryText,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Helpful Talking Tom interactive hint or active Repeat phase banner
        val hintText = when {
            selectedMode == TalkingMode.REPEAT_ECHO && echoPhase == TomEchoPhase.RECORDING ->
                stringResource(R.string.tom_phase_recording)
            selectedMode == TalkingMode.REPEAT_ECHO && echoPhase == TomEchoPhase.REPEATING ->
                stringResource(R.string.tom_phase_repeating, voicePitchPreset.label)
            selectedMode == TalkingMode.REPEAT_ECHO && echoPhase == TomEchoPhase.LISTENING ->
                stringResource(R.string.tom_phase_listening)
            selectedMode == TalkingMode.REPEAT_ECHO ->
                strings.talkingTomTapHint
            else -> null
        }
        if (hintText != null) {
            Text(
                text = hintText,
                style = tamilTypography.caption,
                color = colors.mutedText,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("talking_tom_hint_text")
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawHeartShape(
    center: Offset,
    size: Float,
    color: Color
) {
    val half = size * 0.5f
    val path = Path().apply {
        moveTo(center.x, center.y + half * 0.72f)
        cubicTo(
            center.x - size * 0.75f, center.y + half * 0.10f,
            center.x - half * 0.95f, center.y - half * 0.65f,
            center.x, center.y - half * 0.18f
        )
        cubicTo(
            center.x + half * 0.95f, center.y - half * 0.65f,
            center.x + size * 0.75f, center.y + half * 0.10f,
            center.x, center.y + half * 0.72f
        )
        close()
    }
    drawPath(path = path, color = color)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSparkleStar(
    center: Offset,
    radius: Float,
    color: Color
) {
    val inner = radius * 0.28f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path = path, color = color)
}
