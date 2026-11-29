package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.avatar.ActiveTouchReaction
import com.example.avatar.TalkingMode
import com.example.avatar.TouchReactionType
import com.example.avatar.VoicePitchPreset
import com.example.data.AvatarAnimationState
import com.example.ui.AmmaConversationContent
import com.example.ui.theme.AmmaAiTheme
import com.example.viewmodel.AmmaUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TalkingTomUiRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `Talking Tom action rail triggers reactions, cycles voice pitch, and switches between Repeat and AI Mother modes`() {
        var uiState by mutableStateOf(AmmaUiState(talkingMode = TalkingMode.REPEAT_ECHO))

        composeTestRule.setContent {
            AmmaAiTheme {
                AmmaConversationContent(
                    uiState = uiState,
                    animState = AvatarAnimationState(),
                    onTriggerReaction = { type ->
                        uiState = uiState.copy(
                            activeReaction = ActiveTouchReaction(id = 1L, type = type, progress = 0.2f)
                        )
                    },
                    onSelectTalkingMode = { mode ->
                        uiState = uiState.copy(talkingMode = mode)
                    },
                    onCycleVoicePitch = {
                        uiState = uiState.copy(voicePitchPreset = uiState.voicePitchPreset.next())
                    },
                    onStartConversation = {},
                    onEndConversation = {},
                    onToggleMute = {},
                    onInterruptAmma = {},
                    onToggleKeyboard = {},
                    onSendText = {},
                    onToggleTranscriptExpand = {},
                    onUploadPhoto = {},
                    onToggleCalibration = {},
                    onUpdateLandmarks = {},
                    onAutoDetectLandmarks = {},
                    onOpenSettings = {},
                    onCloseSettings = {},
                    onSelectLanguage = {},
                    onSelectVoice = {},
                    onUpdatePetName = {},
                    onRestoreDefaultPortrait = {},
                    onUpdateExpressiveness = {},
                    onToggleShowTranscript = {},
                    onDismissError = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Side Talking Tom reaction rail and mode switcher are immediately visible
        composeTestRule.onNodeWithTag("talking_tom_action_rail").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tom_action_heart_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tom_action_coffee_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tom_action_laugh_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tom_action_pitch_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("talking_mode_switcher").assertIsDisplayed()

        // Tap Filter Kaapi reaction -> shows warm Tamil reaction bubble
        composeTestRule.onNodeWithTag("tom_action_coffee_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(
            "Expected Filter Kaapi click to trigger FILTER_COFFEE reaction",
            TouchReactionType.FILTER_COFFEE,
            uiState.activeReaction?.type
        )
        composeTestRule.onNodeWithTag("talking_tom_reaction_bubble").assertIsDisplayed()
        composeTestRule.onNodeWithText(TouchReactionType.FILTER_COFFEE.tamilPhrase).assertIsDisplayed()

        // Tap Pitch cycler -> SWEET -> PLAYFUL
        composeTestRule.onNodeWithTag("tom_action_pitch_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(VoicePitchPreset.PLAYFUL, uiState.voicePitchPreset)

        // Switch to AI Mother Chat mode
        composeTestRule.onNodeWithTag("mode_tab_live_ai").performClick()
        composeTestRule.waitForIdle()
        assertEquals(TalkingMode.LIVE_AI, uiState.talkingMode)
    }
}
