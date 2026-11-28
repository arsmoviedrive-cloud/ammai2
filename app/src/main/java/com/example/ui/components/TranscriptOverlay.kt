package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AmmaLanguage
import com.example.data.CallConnectionState
import com.example.data.TranscriptEntry
import com.example.data.TranscriptSpeaker
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.HairlineOutline
import com.example.ui.theme.JasmineCream
import com.example.ui.theme.ListeningEmerald
import com.example.ui.theme.LocalAmmaColors
import com.example.ui.theme.LocalAmmaTamilTypography
import com.example.ui.theme.MarigoldGold
import com.example.ui.theme.SoftAmberGlow
import com.example.ui.theme.SoftIvory
import com.example.ui.theme.TamilCaptionTextStyle
import com.example.ui.theme.TamilGreetingTextStyle
import com.example.ui.theme.TamilTranscriptTextStyle
import com.example.ui.theme.WarmEspresso
import com.example.ui.theme.WarmGlassElevated
import com.example.ui.theme.WarmGlassSurface
import com.example.ui.theme.WarmTaupe

private val QuickTamilPrompts = listOf(
    "சாப்பிட்டேன் அம்மா, நீங்க?",
    "இன்னைக்கு ரொம்ப களைப்பா இருக்கு",
    "ஒரு நல்ல அட்வைஸ் சொல்லுங்க அம்மா",
    "I missed talking to you today"
)

/**
 * Displays either the serene idle Tamil greeting card or the real-time streaming Tamil/English
 * live conversation transcript overlay with optional quick-prompt / text composer drawer.
 */
@Composable
fun TranscriptOverlay(
    connectionState: CallConnectionState,
    language: AmmaLanguage,
    petName: String,
    transcripts: List<TranscriptEntry>,
    showTranscript: Boolean,
    isExpanded: Boolean,
    isTextComposerOpen: Boolean,
    onToggleExpand: () -> Unit,
    onSendText: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (connectionState == CallConnectionState.IDLE) {
            IdleGreetingCard(petName = petName)
        } else if (showTranscript) {
            LiveTranscriptCard(
                transcripts = transcripts,
                language = language,
                isExpanded = isExpanded,
                onToggleExpand = onToggleExpand
            )
        }

        // Optional quick Tamil chips + text input bar during an active call
        AnimatedVisibility(
            visible = isTextComposerOpen && connectionState != CallConnectionState.IDLE,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            QuickMessageComposer(onSendText = onSendText)
        }
    }
}

@Composable
private fun IdleGreetingCard(
    petName: String
) {
    val colors = LocalAmmaColors.current
    val strings = LocalAppStrings.current
    val tamilTypography = LocalAmmaTamilTypography.current

    val greetingTamil = if (petName.isNotBlank() && petName != "கண்ணா") {
        "வணக்கம் $petName! எப்படி இருக்கே? சாப்பிட்டியா? என்னோட இன்னைக்கு என்ன பேசப் போற?"
    } else {
        stringResource(R.string.sample_greeting_tamil)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("idle_greeting_card"),
        shape = RoundedCornerShape(26.dp),
        color = colors.glassSurface,
        border = BorderStroke(1.dp, colors.border)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = strings.ammaDisplayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.accentGlow
                )
                Surface(
                    shape = CircleShape,
                    color = colors.accent.copy(alpha = 0.16f),
                    border = BorderStroke(0.5.dp, colors.border)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = strings.companionBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accentGlow,
                            maxLines = 1
                        )
                    }
                }
            }

            Text(
                text = "“$greetingTamil”",
                style = tamilTypography.transcript,
                color = colors.primaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = stringResource(R.string.sample_greeting_translation),
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LiveTranscriptCard(
    transcripts: List<TranscriptEntry>,
    language: AmmaLanguage,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit
) {
    val colors = LocalAmmaColors.current
    val tamilTypography = LocalAmmaTamilTypography.current
    val listState = rememberLazyListState()
    LaunchedEffect(transcripts.size, transcripts.lastOrNull()?.text) {
        if (transcripts.isNotEmpty()) {
            listState.animateScrollToItem(transcripts.lastIndex)
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .testTag("transcript_panel"),
        shape = RoundedCornerShape(24.dp),
        color = colors.glassSurface,
        border = BorderStroke(1.dp, colors.border)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.transcript_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.accentGlow
                    )
                    Text(
                        text = "• ${language.nativeLabel}",
                        style = tamilTypography.caption,
                        color = colors.mutedText
                    )
                }

                IconButton(
                    onClick = onToggleExpand,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("toggle_transcript_expand")
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                        contentDescription = if (isExpanded) "Collapse transcript" else "Expand transcript",
                        tint = colors.secondaryText
                    )
                }
            }

            if (transcripts.isEmpty()) {
                Text(
                    text = stringResource(R.string.transcript_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mutedText,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            } else if (!isExpanded) {
                val latest = transcripts.last()
                TranscriptRow(entry = latest, maxLines = 3)
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 200.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(transcripts, key = { it.id }) { entry ->
                        TranscriptRow(entry = entry, maxLines = Int.MAX_VALUE)
                    }
                }
            }
        }
    }
}

@Composable
private fun TranscriptRow(
    entry: TranscriptEntry,
    maxLines: Int
) {
    val colors = LocalAmmaColors.current
    val tamilTypography = LocalAmmaTamilTypography.current
    val isAmma = entry.speaker == TranscriptSpeaker.AMMA
    val label = if (isAmma) {
        stringResource(R.string.transcript_amma)
    } else {
        stringResource(R.string.transcript_you)
    }
    val labelColor = if (isAmma) colors.accent else ListeningEmerald

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = labelColor
        )
        Text(
            text = entry.text,
            style = tamilTypography.transcript,
            color = colors.primaryText,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun QuickMessageComposer(
    onSendText: (String) -> Unit
) {
    val colors = LocalAmmaColors.current
    val tamilTypography = LocalAmmaTamilTypography.current
    var draft by rememberSaveable { mutableStateOf("") }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("text_composer_panel"),
        shape = RoundedCornerShape(22.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.border)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickTamilPrompts.forEachIndexed { idx, prompt ->
                    Surface(
                        onClick = { onSendText(prompt) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("quick_prompt_chip_$idx"),
                        shape = CircleShape,
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = prompt,
                            style = tamilTypography.caption,
                            color = colors.primaryText,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("message_text_input"),
                    placeholder = {
                        Text(
                            text = stringResource(R.string.type_message_placeholder),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.mutedText
                        )
                    },
                    textStyle = tamilTypography.transcript.copy(color = colors.primaryText),
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.border,
                        cursorColor = colors.accent
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (draft.isNotBlank()) {
                                onSendText(draft)
                                draft = ""
                            }
                        }
                    )
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = CircleShape,
                    color = colors.accent
                ) {
                    IconButton(
                        onClick = {
                            if (draft.isNotBlank()) {
                                onSendText(draft)
                                draft = ""
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("send_message_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = stringResource(R.string.action_send_message),
                            tint = colors.onAccent
                        )
                    }
                }
            }
        }
    }
}
