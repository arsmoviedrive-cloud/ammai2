package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.AmmaLanguage
import com.example.data.AmmaVoice
import com.example.data.AvatarAnimationState
import com.example.data.CallConnectionState
import com.example.data.TranscriptEntry
import com.example.data.TranscriptSpeaker
import com.example.ui.AmmaConversationContent
import com.example.ui.theme.AmmaAiTheme
import com.example.viewmodel.AmmaUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AmmaUiRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `idle screen hides welcome message card while displaying avatar, title, Start Conversation and Upload Photo`() {
        var started = false
        var settingsOpened = false

        composeTestRule.setContent {
            AmmaAiTheme {
                AmmaConversationContent(
                    uiState = AmmaUiState(),
                    animState = AvatarAnimationState(),
                    onStartConversation = { started = true },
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
                    onOpenSettings = { settingsOpened = true },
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

        composeTestRule.onNodeWithTag("mother_avatar_canvas").assertIsDisplayed()
        composeTestRule.onNodeWithTag("amma_ai_title").assertIsDisplayed()
        composeTestRule.onNodeWithTag("idle_greeting_card").assertDoesNotExist()
        composeTestRule.onNodeWithTag("start_conversation_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("upload_photo_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_button").assertIsDisplayed()

        composeTestRule.onNodeWithTag("start_conversation_button").performClick()
        composeTestRule.onNodeWithTag("settings_button").performClick()
        composeTestRule.waitForIdle()

        assertTrue(started)
        assertTrue(settingsOpened)
    }

    @Test
    fun `active speaking call displays live mic indicator, Tamil transcript, mute, interrupt, and end buttons`() {
        var interrupted = false
        var ended = false
        var mutedToggled = false

        val activeState = AmmaUiState(
            connectionState = CallConnectionState.SPEAKING,
            isAmmaSpeaking = true,
            transcripts = listOf(
                TranscriptEntry(
                    id = 1L,
                    speaker = TranscriptSpeaker.AMMA,
                    text = "வணக்கம் கண்ணா! எப்படி இருக்கே? சாப்பிட்டியா?"
                )
            )
        )

        composeTestRule.setContent {
            AmmaAiTheme {
                AmmaConversationContent(
                    uiState = activeState,
                    animState = AvatarAnimationState(mouthOpenness = 0.6f, speakingEnergy = 0.7f),
                    onStartConversation = {},
                    onEndConversation = { ended = true },
                    onToggleMute = { mutedToggled = true },
                    onInterruptAmma = { interrupted = true },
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

        composeTestRule.onNodeWithTag("live_mic_indicator").assertIsDisplayed()
        composeTestRule.onNodeWithTag("transcript_panel").assertIsDisplayed()
        composeTestRule.onNodeWithText("வணக்கம் கண்ணா! எப்படி இருக்கே? சாப்பிட்டியா?").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mute_mic_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("interrupt_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("end_conversation_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertTrue(mutedToggled)
        assertTrue(interrupted)
        assertTrue(ended)
    }

    @Test
    fun `settings sheet allows changing language and voice`() {
        var uiState by mutableStateOf(AmmaUiState(isSettingsOpen = true))

        composeTestRule.setContent {
            AmmaAiTheme {
                AmmaConversationContent(
                    uiState = uiState,
                    animState = AvatarAnimationState(),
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
                    onCloseSettings = { uiState = uiState.copy(isSettingsOpen = false) },
                    onSelectLanguage = { lang ->
                        uiState = uiState.copy(settings = uiState.settings.copy(language = lang))
                    },
                    onSelectVoice = { voice ->
                        uiState = uiState.copy(settings = uiState.settings.copy(voice = voice))
                    },
                    onUpdatePetName = {},
                    onRestoreDefaultPortrait = {},
                    onUpdateExpressiveness = {},
                    onToggleShowTranscript = {},
                    onDismissError = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("language_option_ta-en").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("voice_option_aoede").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals(AmmaLanguage.BILINGUAL, uiState.settings.language)
        assertEquals(AmmaVoice.AOEDE, uiState.settings.voice)
    }

    @Test
    fun `calibration mode displays eye and mouth alignment pins`() {
        composeTestRule.setContent {
            AmmaAiTheme {
                AmmaConversationContent(
                    uiState = AmmaUiState(isCalibrationMode = true),
                    animState = AvatarAnimationState(),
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

        composeTestRule.onNodeWithTag("face_calibration_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("calibration_pin_left_eye").assertIsDisplayed()
        composeTestRule.onNodeWithTag("calibration_pin_right_eye").assertIsDisplayed()
        composeTestRule.onNodeWithTag("calibration_pin_mouth").assertIsDisplayed()
        composeTestRule.onNodeWithTag("calibration_done_button").assertIsDisplayed()
    }
}
