package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.avatar.AvatarBlendshapeChannel
import com.example.avatar.LipSyncFrame
import com.example.avatar.LipSyncMode
import com.example.avatar.LipSyncSpeakingStatus
import com.example.ui.components.LipSyncDebugPanel
import com.example.ui.theme.AmmaAiTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LipSyncDebugPanelRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `LipSyncDebugPanel displays audio level, jaw blendshape value, speaking status, and honest sync mode`() {
        var closed = false
        val activeFrame = LipSyncFrame(
            audioLevel = 0.68f,
            jawOpen = 0.54f,
            mouthSmile = 0.41f,
            speakingStatus = LipSyncSpeakingStatus.AI_SPEAKING,
            activeViseme = AvatarBlendshapeChannel.VISEME_AA,
            syncMode = LipSyncMode.AUDIO_AMPLITUDE_AND_HEURISTIC,
            isAiPlaybackActive = true,
            isUserSpeaking = false
        )

        composeTestRule.setContent {
            AmmaAiTheme {
                LipSyncDebugPanel(
                    frame = activeFrame,
                    onClose = { closed = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("lipsync_debug_panel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("lipsync_debug_status_text").assertTextContains("AI Speaking")
        composeTestRule.onNodeWithTag("lipsync_debug_audio_value").assertTextContains("68%")
        composeTestRule.onNodeWithTag("lipsync_debug_jaw_value").assertTextContains("0.54")
        composeTestRule.onNodeWithTag("lipsync_debug_viseme_text")
            .assertTextContains("AA", substring = true)
        composeTestRule.onNodeWithTag("lipsync_debug_viseme_text")
            .assertTextContains("0.41", substring = true)
        composeTestRule.onNodeWithTag("lipsync_debug_mode_text")
            .assertTextContains("Amplitude + Tamil Heuristic")

        composeTestRule.onNodeWithTag("lipsync_debug_close_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue("Expected debug panel close button to invoke onClose", closed)
    }

    @Test
    fun `LipSyncDebugPanel clearly reports user speech mouth lock state`() {
        val lockedFrame = LipSyncFrame(
            audioLevel = 0f,
            jawOpen = 0f,
            mouthSmile = 0.26f,
            speakingStatus = LipSyncSpeakingStatus.USER_SPEAKING_LOCKED,
            activeViseme = null,
            syncMode = LipSyncMode.AUDIO_AMPLITUDE_AND_HEURISTIC,
            isAiPlaybackActive = false,
            isUserSpeaking = true
        )

        composeTestRule.setContent {
            AmmaAiTheme {
                LipSyncDebugPanel(
                    frame = lockedFrame,
                    onClose = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("lipsync_debug_status_text")
            .assertTextContains("User Speaking (Mouth Locked)")
        composeTestRule.onNodeWithTag("lipsync_debug_audio_value").assertTextContains("0%")
        composeTestRule.onNodeWithTag("lipsync_debug_jaw_value").assertTextContains("0.00")
        composeTestRule.onNodeWithTag("lipsync_debug_viseme_text")
            .assertTextContains("NEUTRAL", substring = true)
    }
}
