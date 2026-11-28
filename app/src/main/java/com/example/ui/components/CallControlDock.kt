package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.FrontHand
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.avatar.TalkingMode
import com.example.avatar.TomEchoPhase
import com.example.data.CallConnectionState
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.DeepSandalwood
import com.example.ui.theme.EndCallCrimson
import com.example.ui.theme.HairlineOutline
import com.example.ui.theme.JasmineCream
import com.example.ui.theme.ListeningEmerald
import com.example.ui.theme.LocalAmmaColors
import com.example.ui.theme.MarigoldGold
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.SoftAmberGlow
import com.example.ui.theme.SoftIvory
import com.example.ui.theme.WarmGlassElevated
import com.example.ui.theme.WarmGlassSurface

/**
 * Bottom conversation control dock with Start Conversation CTA, real-time microphone indicator,
 * Mute, Interrupt, Keyboard toggle, Upload Mother's Photo, and End Conversation buttons.
 */
@Composable
fun CallControlDock(
    connectionState: CallConnectionState,
    isMicMuted: Boolean,
    isAmmaSpeaking: Boolean,
    isTextComposerOpen: Boolean,
    micSpectrum: List<Float>,
    speakingEnergy: Float,
    onStartConversation: () -> Unit,
    onEndConversation: () -> Unit,
    onToggleMute: () -> Unit,
    onInterruptAmma: () -> Unit,
    onToggleKeyboard: () -> Unit,
    onUploadPhoto: () -> Unit,
    talkingMode: TalkingMode = TalkingMode.LIVE_AI,
    echoPhase: TomEchoPhase = TomEchoPhase.IDLE,
    modifier: Modifier = Modifier
) {
    val colors = LocalAmmaColors.current
    val strings = LocalAppStrings.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (connectionState) {
            CallConnectionState.IDLE, CallConnectionState.ERROR -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onUploadPhoto,
                        modifier = Modifier
                            .height(58.dp)
                            .testTag("upload_photo_button"),
                        shape = RoundedCornerShape(29.dp),
                        border = BorderStroke(1.dp, colors.border),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = colors.glassSurface,
                            contentColor = colors.primaryText
                        ),
                        contentPadding = PaddingValues(horizontal = 18.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddAPhoto,
                            contentDescription = stringResource(R.string.action_change_photo),
                            tint = colors.accentGlow,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.uploadPhoto,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    Button(
                        onClick = onStartConversation,
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .testTag("start_conversation_button"),
                        shape = RoundedCornerShape(29.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.onAccent
                        ),
                        contentPadding = PaddingValues(horizontal = 20.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (talkingMode == TalkingMode.REPEAT_ECHO) {
                                strings.startTalkingTom
                            } else {
                                strings.startConversation
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            CallConnectionState.CONNECTING, CallConnectionState.RECONNECTING -> {
                Surface(
                    shape = RoundedCornerShape(30.dp),
                    color = WarmGlassElevated,
                    border = BorderStroke(1.dp, HairlineOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.5.dp,
                                color = MarigoldGold
                            )
                            Text(
                                text = stringResource(R.string.status_connecting),
                                style = MaterialTheme.typography.titleSmall,
                                color = JasmineCream
                            )
                        }

                        Surface(
                            shape = CircleShape,
                            color = EndCallCrimson
                        ) {
                            IconButton(
                                onClick = onEndConversation,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("end_conversation_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CallEnd,
                                    contentDescription = stringResource(R.string.action_end_conversation),
                                    tint = JasmineCream
                                )
                            }
                        }
                    }
                }
            }

            CallConnectionState.LISTENING,
            CallConnectionState.SPEAKING,
            CallConnectionState.MUTED -> {
                // Live Microphone & Voice Waveform Bar
                LiveMicIndicatorBar(
                    isMicMuted = isMicMuted,
                    isAmmaSpeaking = isAmmaSpeaking,
                    micSpectrum = micSpectrum,
                    speakingEnergy = speakingEnergy,
                    talkingMode = talkingMode,
                    echoPhase = echoPhase
                )

                // Active Call Control Row
                Surface(
                    shape = RoundedCornerShape(34.dp),
                    color = WarmGlassElevated,
                    border = BorderStroke(1.dp, HairlineOutline)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // 1. Mute / Unmute Microphone
                        Surface(
                            shape = CircleShape,
                            color = if (isMicMuted) {
                                MutedSlate.copy(alpha = 0.28f)
                            } else {
                                ListeningEmerald.copy(alpha = 0.18f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isMicMuted) MutedSlate else ListeningEmerald.copy(alpha = 0.6f)
                            )
                        ) {
                            IconButton(
                                onClick = onToggleMute,
                                modifier = Modifier
                                    .size(54.dp)
                                    .testTag("mute_mic_button")
                            ) {
                                Icon(
                                    imageVector = if (isMicMuted) Icons.Default.MicOff else Icons.Default.Mic,
                                    contentDescription = if (isMicMuted) {
                                        stringResource(R.string.action_unmute_mic)
                                    } else {
                                        stringResource(R.string.action_mute_mic)
                                    },
                                    tint = if (isMicMuted) SoftIvory else ListeningEmerald
                                )
                            }
                        }

                        // 2. Quick Text / Tamil Chips Toggle
                        Surface(
                            shape = CircleShape,
                            color = if (isTextComposerOpen) {
                                MarigoldGold.copy(alpha = 0.25f)
                            } else {
                                WarmGlassSurface
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isTextComposerOpen) MarigoldGold else HairlineOutline
                            )
                        ) {
                            IconButton(
                                onClick = onToggleKeyboard,
                                modifier = Modifier
                                    .size(54.dp)
                                    .testTag("keyboard_toggle_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Keyboard,
                                    contentDescription = stringResource(R.string.action_toggle_keyboard),
                                    tint = if (isTextComposerOpen) MarigoldGold else SoftIvory
                                )
                            }
                        }

                        // 3. Interrupt Amma (Barge-In) button when Amma is speaking
                        AnimatedVisibility(
                            visible = isAmmaSpeaking,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MarigoldGold.copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, MarigoldGold)
                            ) {
                                IconButton(
                                    onClick = onInterruptAmma,
                                    modifier = Modifier
                                        .size(54.dp)
                                        .testTag("interrupt_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FrontHand,
                                        contentDescription = stringResource(R.string.action_interrupt_amma),
                                        tint = SoftAmberGlow
                                    )
                                }
                            }
                        }

                        // 4. End Conversation Button
                        Surface(
                            shape = CircleShape,
                            color = EndCallCrimson
                        ) {
                            IconButton(
                                onClick = onEndConversation,
                                modifier = Modifier
                                    .size(58.dp)
                                    .testTag("end_conversation_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CallEnd,
                                    contentDescription = stringResource(R.string.action_end_conversation),
                                    tint = JasmineCream,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveMicIndicatorBar(
    isMicMuted: Boolean,
    isAmmaSpeaking: Boolean,
    micSpectrum: List<Float>,
    speakingEnergy: Float,
    talkingMode: TalkingMode = TalkingMode.LIVE_AI,
    echoPhase: TomEchoPhase = TomEchoPhase.IDLE
) {
    val activeColor = when {
        isAmmaSpeaking -> MarigoldGold
        isMicMuted -> MutedSlate
        else -> ListeningEmerald
    }
    val label = when {
        talkingMode == TalkingMode.REPEAT_ECHO && echoPhase == TomEchoPhase.REPEATING ->
            "Amma repeating your voice!"
        talkingMode == TalkingMode.REPEAT_ECHO && echoPhase == TomEchoPhase.RECORDING ->
            "Hearing you… pause to hear Amma repeat!"
        talkingMode == TalkingMode.REPEAT_ECHO && !isMicMuted ->
            "Talk & Repeat active • speak anytime!"
        isAmmaSpeaking -> "Amma speaking • speak anytime to interrupt"
        isMicMuted -> "Microphone muted"
        else -> "Listening to your voice"
    }

    Surface(
        modifier = Modifier.testTag("live_mic_indicator"),
        shape = CircleShape,
        color = WarmGlassSurface,
        border = BorderStroke(1.dp, activeColor.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = when {
                    isAmmaSpeaking -> Icons.Default.RecordVoiceOver
                    isMicMuted -> Icons.Default.MicOff
                    else -> Icons.Default.Mic
                },
                contentDescription = null,
                tint = activeColor,
                modifier = Modifier.size(16.dp)
            )

            // Reactive 7-bar audio level visualizer
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.height(22.dp)
            ) {
                micSpectrum.forEachIndexed { idx, micBar ->
                    val effectiveLevel = when {
                        isAmmaSpeaking -> {
                            val centerBoost = 1f - kotlin.math.abs(idx - 3) * 0.14f
                            (0.16f + speakingEnergy * centerBoost * 0.85f).coerceIn(0.14f, 1f)
                        }
                        isMicMuted -> 0.12f
                        else -> micBar
                    }
                    val animatedHeight by animateDpAsState(
                        targetValue = (4 + (effectiveLevel * 18f)).dp,
                        animationSpec = spring(stiffness = 420f),
                        label = "eq_bar_$idx"
                    )
                    Box(
                        modifier = Modifier
                            .width(3.5.dp)
                            .height(animatedHeight)
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    listOf(activeColor, activeColor.copy(alpha = 0.55f))
                                )
                            )
                    )
                }
            }

            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = SoftIvory
            )
        }
    }
}
