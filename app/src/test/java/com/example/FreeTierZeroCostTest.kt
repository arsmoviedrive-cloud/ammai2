package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.audio.LocalTamilTtsEngine
import com.example.audio.WavPcmDecoder
import com.example.data.AmmaLanguage
import com.example.data.AmmaSettings
import com.example.data.AmmaVoice
import com.example.data.AmmaVoiceEngine
import com.example.data.AvatarAnimationState
import com.example.data.CallConnectionState
import com.example.live.CompositeLiveConversationGateway
import com.example.live.FreeTierErrorKind
import com.example.live.FreeTierQuotaHandler
import com.example.live.LiveConnectOptions
import com.example.live.LiveConversationGateway
import com.example.live.LiveSessionEvent
import com.example.ui.AmmaConversationContent
import com.example.ui.theme.AmmaAiTheme
import com.example.viewmodel.AmmaUiState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FreeTierZeroCostTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `FreeTierQuotaHandler returns friendly Tamil and English message on HTTP 429 quota exhaustion`() {
        val quota = FreeTierQuotaHandler.classify("HTTP 429 RESOURCE_EXHAUSTED: Free tier quota exceeded")
        assertEquals(FreeTierErrorKind.QUOTA_EXHAUSTED, quota.kind)
        assertTrue(quota.suggestLocalVoiceFallback)
        assertTrue(quota.userMessage.contains("இலவச AI வரம்பு"))
        assertTrue(quota.userMessage.contains("No paid billing was triggered"))

        val billing = FreeTierQuotaHandler.classify("Blaze billing plan required")
        assertEquals(FreeTierErrorKind.BILLING_REQUIRED, billing.kind)
        assertTrue(billing.suggestLocalVoiceFallback)

        val unavailable = FreeTierQuotaHandler.classify("404 model not found in region")
        assertEquals(FreeTierErrorKind.MODEL_UNAVAILABLE, unavailable.kind)
        assertTrue(unavailable.suggestLocalVoiceFallback)
    }

    @Test
    fun `LocalTamilTtsEngine prioritizes Piper engine and Tamil Rasa female voice`() {
        val piper = LocalTamilTtsEngine.selectPreferredEnginePackage(
            listOf("com.google.android.tts", "org.woheller69.ttsengine.piper", "com.samsung.SMT")
        )
        assertEquals("org.woheller69.ttsengine.piper", piper)

        val none = LocalTamilTtsEngine.selectPreferredEnginePackage(
            listOf("com.google.android.tts", "com.samsung.SMT")
        )
        assertNull(none)

        val rasaScore = LocalTamilTtsEngine.scoreTamilVoiceCandidate(
            voiceName = "ta_IN-rasa-medium",
            languageTag = "ta-IN",
            isNetworkRequired = false
        )
        val cloudEnglishScore = LocalTamilTtsEngine.scoreTamilVoiceCandidate(
            voiceName = "en-us-x-sfg-network",
            languageTag = "en-US",
            isNetworkRequired = true
        )
        val onlineTamilScore = LocalTamilTtsEngine.scoreTamilVoiceCandidate(
            voiceName = "ta-in-network",
            languageTag = "ta-IN",
            isNetworkRequired = true
        )
        assertTrue("Piper Rasa Female offline Tamil voice should score highest", rasaScore > onlineTamilScore)
        assertEquals(-1, cloudEnglishScore)
    }

    @Test
    fun `WavPcmDecoder decodes 16kHz mono WAV into 24kHz PCM for LipSyncController`() {
        val sampleRate = 16_000
        val sampleCount = 160 // 10ms at 16kHz -> 240 samples at 24kHz = 480 bytes
        val dataBytes = sampleCount * 2
        val wav = ByteBuffer.allocate(44 + dataBytes).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataBytes)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1) // PCM
            putShort(1) // Mono
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataBytes)
            repeat(sampleCount) { i ->
                putShort(((i % 16) * 500).toShort())
            }
        }.array()

        val pcm24k = WavPcmDecoder.decodeWavToPcm24kMono(wav)
        assertEquals(240 * 2, pcm24k.size)
        assertTrue(WavPcmDecoder.decodeWavToPcm24kMono(byteArrayOf(1, 2, 3)).isEmpty())
    }

    @Test
    fun `CompositeLiveConversationGateway routes LOCAL_TAMIL_PIPER_TTS to localVoiceGateway`() = runBlocking {
        var firebaseConnected = false
        var localConnected = false
        val fakeFirebase = object : LiveConversationGateway {
            override val events: Flow<LiveSessionEvent> = emptyFlow()
            override suspend fun connect(
                language: AmmaLanguage,
                voice: AmmaVoice,
                petName: String,
                requestOptions: LiveConnectOptions
            ) {
                firebaseConnected = true
            }
            override suspend fun sendAudioChunk(pcm16kBytes: ByteArray) = Unit
            override suspend fun sendUserText(text: String) = Unit
            override suspend fun triggerOpeningGreeting(language: AmmaLanguage, petName: String) = Unit
            override suspend fun disconnect() = Unit
        }
        val fakeLocal = object : LiveConversationGateway {
            override val events: Flow<LiveSessionEvent> = emptyFlow()
            override suspend fun connect(
                language: AmmaLanguage,
                voice: AmmaVoice,
                petName: String,
                requestOptions: LiveConnectOptions
            ) {
                localConnected = true
            }
            override suspend fun sendAudioChunk(pcm16kBytes: ByteArray) = Unit
            override suspend fun sendUserText(text: String) = Unit
            override suspend fun triggerOpeningGreeting(language: AmmaLanguage, petName: String) = Unit
            override suspend fun disconnect() = Unit
        }

        val composite = CompositeLiveConversationGateway(
            firebaseGateway = fakeFirebase,
            localVoiceGateway = fakeLocal,
            vertexGateway = fakeFirebase
        )
        composite.connect(
            language = AmmaLanguage.TAMIL,
            voice = AmmaVoice.KORE,
            petName = "கண்ணா",
            requestOptions = LiveConnectOptions(voiceEngine = AmmaVoiceEngine.LOCAL_TAMIL_PIPER_TTS)
        )

        assertTrue("Expected LOCAL_TAMIL_PIPER_TTS to route to localVoiceGateway", localConnected)
        assertFalse("Firebase live gateway should not be called when local voice engine is selected", firebaseConnected)
    }

    @Test
    fun `ErrorBanner offers Use Free Local Voice fallback on quota exhaustion`() {
        var fallbackClicked = false

        composeTestRule.setContent {
            AmmaAiTheme {
                AmmaConversationContent(
                    uiState = AmmaUiState(
                        settings = AmmaSettings(),
                        connectionState = CallConnectionState.ERROR,
                        errorMessage = FreeTierQuotaHandler.classify("429 quota exceeded").userMessage,
                        isQuotaFallbackSuggested = true,
                        isSettingsOpen = false
                    ),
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
                    onSwitchToFreeLocalVoice = { fallbackClicked = true },
                    onUpdatePetName = {},
                    onRestoreDefaultPortrait = {},
                    onUpdateExpressiveness = {},
                    onToggleShowTranscript = {},
                    onDismissError = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("error_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("use_free_local_voice_button").assertIsDisplayed().performClick()
        assertTrue("Expected Use Free Local Voice CTA on quota exhaustion banner", fallbackClicked)
    }

    @Test
    fun `SettingsSheet renders free voice engine selector and disclosure card`() {
        var selectedVoiceEngine: AmmaVoiceEngine? = null

        composeTestRule.setContent {
            AmmaAiTheme {
                AmmaConversationContent(
                    uiState = AmmaUiState(
                        settings = AmmaSettings(),
                        isSettingsOpen = true
                    ),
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
                    onSelectVoiceEngine = { selectedVoiceEngine = it },
                    onUpdatePetName = {},
                    onRestoreDefaultPortrait = {},
                    onUpdateExpressiveness = {},
                    onToggleShowTranscript = {},
                    onDismissError = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("voice_engine_option_local_tamil_piper_tts")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.onNodeWithTag("free_tier_disclosure_card")
            .performScrollTo()
            .assertIsDisplayed()

        assertEquals(AmmaVoiceEngine.LOCAL_TAMIL_PIPER_TTS, selectedVoiceEngine)
    }
}
