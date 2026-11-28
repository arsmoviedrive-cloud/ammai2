package com.example

import com.example.audio.LiveAudioEngine
import com.example.avatar.AudioFrameMetrics
import com.example.data.AmmaAvatarEngine
import com.example.data.AmmaLanguage
import com.example.data.AmmaSettings
import com.example.data.AmmaVoice
import com.example.data.CallConnectionState
import com.example.data.FacialLandmarks
import com.example.data.SettingsStore
import com.example.data.TranscriptSpeaker
import com.example.data.VertexAvatarSource
import com.example.live.LiveConnectOptions
import com.example.live.LiveConversationGateway
import com.example.live.LiveSessionEvent
import com.example.viewmodel.AmmaViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AmmaViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeSettings: FakeSettingsStore
    private lateinit var fakeGateway: FakeLiveGateway
    private lateinit var fakeAudio: FakeLiveAudioEngine
    private lateinit var viewModel: AmmaViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeSettings = FakeSettingsStore()
        fakeGateway = FakeLiveGateway()
        fakeAudio = FakeLiveAudioEngine()
        viewModel = AmmaViewModel(
            appContext = null,
            settingsStore = fakeSettings,
            liveGateway = fakeGateway,
            audioEngine = fakeAudio,
            startAnimationLoopOnInit = false
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `startConversation connects Gemini Live, triggers Tamil greeting, streams audio and transcripts`() =
        runTest(testDispatcher) {
            viewModel.startConversation()
            advanceUntilIdle()

            assertTrue("Expected Live gateway connect() to be invoked", fakeGateway.connected)
            assertTrue("Expected opening Tamil greeting trigger", fakeGateway.greetingTriggered)
            assertEquals(CallConnectionState.LISTENING, viewModel.uiState.value.connectionState)

            // Simulate Amma streaming Tamil transcript and PCM audio back
            fakeGateway.emitEvent(LiveSessionEvent.OutputTranscriptDelta("வணக்கம் கண்ணா! "))
            fakeGateway.emitEvent(LiveSessionEvent.OutputTranscriptDelta("சாப்பிட்டியா?"))
            fakeGateway.emitEvent(LiveSessionEvent.AudioChunk(ByteArray(1200) { 42 }))
            advanceUntilIdle()

            assertEquals(CallConnectionState.SPEAKING, viewModel.uiState.value.connectionState)
            assertTrue(viewModel.uiState.value.isAmmaSpeaking)
            assertEquals(1, viewModel.uiState.value.transcripts.size)
            assertEquals(TranscriptSpeaker.AMMA, viewModel.uiState.value.transcripts.first().speaker)
            assertEquals("வணக்கம் கண்ணா! சாப்பிட்டியா?", viewModel.uiState.value.transcripts.first().text)
            assertEquals(1, fakeAudio.enqueuedChunks)
        }

    @Test
    fun `interruptAmma immediately flushes playback buffer and returns to listening`() =
        runTest(testDispatcher) {
            viewModel.startConversation()
            advanceUntilIdle()
            fakeGateway.emitEvent(LiveSessionEvent.AudioChunk(ByteArray(1200) { 30 }))
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.isAmmaSpeaking)

            viewModel.interruptAmma()
            advanceUntilIdle()

            assertTrue("Expected audio playback flush on barge-in", fakeAudio.flushCount >= 1)
            assertFalse(viewModel.uiState.value.isAmmaSpeaking)
            assertEquals(CallConnectionState.LISTENING, viewModel.uiState.value.connectionState)
        }

    @Test
    fun `toggleMute updates mic state and connection state cleanly`() = runTest(testDispatcher) {
        viewModel.startConversation()
        advanceUntilIdle()

        viewModel.toggleMute()
        assertTrue(viewModel.uiState.value.isMicMuted)
        assertTrue(fakeAudio.isMutedFlag)
        assertEquals(CallConnectionState.MUTED, viewModel.uiState.value.connectionState)

        viewModel.toggleMute()
        assertFalse(viewModel.uiState.value.isMicMuted)
        assertFalse(fakeAudio.isMutedFlag)
        assertEquals(CallConnectionState.LISTENING, viewModel.uiState.value.connectionState)
    }

    @Test
    fun `endConversation disconnects gateway and stops audio`() = runTest(testDispatcher) {
        viewModel.startConversation()
        advanceUntilIdle()

        viewModel.endConversation()
        advanceUntilIdle()

        assertEquals(CallConnectionState.IDLE, viewModel.uiState.value.connectionState)
        assertTrue(fakeAudio.stopped)
        assertFalse(fakeGateway.connected)
    }

    @Test
    fun `settings updates persist language, voice, and pet name`() = runTest(testDispatcher) {
        viewModel.updateLanguage(AmmaLanguage.BILINGUAL)
        viewModel.updateVoice(AmmaVoice.AOEDE)
        viewModel.updatePetName("தங்கம்")
        advanceUntilIdle()

        val settings = viewModel.uiState.value.settings
        assertEquals(AmmaLanguage.BILINGUAL, settings.language)
        assertEquals(AmmaVoice.AOEDE, settings.voice)
        assertEquals("தங்கம்", settings.petName)
    }

    @Test
    fun `avatar biomechanics animates mouth openness when playback audio is active`() =
        runTest(testDispatcher) {
            viewModel.startConversation()
            advanceUntilIdle()

            fakeGateway.emitEvent(LiveSessionEvent.OutputTranscriptDelta("ஆமா கண்ணா"))
            fakeAudio.emitPlaybackMetrics(
                AudioFrameMetrics(
                    rmsNormalized = 0.75f,
                    zeroCrossingRate = 0.15f,
                    peakNormalized = 0.85f,
                    isVoiceActive = true
                ),
                playing = true
            )
            advanceUntilIdle()

            repeat(8) { viewModel.stepAvatarBiomechanics(0.016f) }
            val anim = viewModel.avatarAnimState.value
            assertTrue("Expected mouth openness > 0.3 while speaking", anim.mouthOpenness > 0.3f)
            assertTrue("Expected jaw drop > 0.25 while speaking", anim.jawDrop > 0.25f)
            assertNotNull(anim.emotion)
        }

    private class FakeSettingsStore : SettingsStore {
        private val flow = MutableStateFlow(AmmaSettings())
        override val settingsFlow: Flow<AmmaSettings> = flow.asStateFlow()
        override suspend fun updateLanguage(language: AmmaLanguage) =
            flow.update { it.copy(language = language) }
        override suspend fun updateVoice(voice: AmmaVoice) =
            flow.update { it.copy(voice = voice) }
        override suspend fun updatePetName(petName: String) =
            flow.update { it.copy(petName = petName) }
        override suspend fun updateCustomPortrait(filePath: String?, landmarks: FacialLandmarks) =
            flow.update { it.copy(customPortraitPath = filePath, landmarks = landmarks) }
        override suspend fun updateLandmarks(landmarks: FacialLandmarks) =
            flow.update { it.copy(landmarks = landmarks) }
        override suspend fun updateExpressiveness(value: Float) =
            flow.update { it.copy(animationExpressiveness = value) }
        override suspend fun updateShowTranscript(show: Boolean) =
            flow.update { it.copy(showTranscript = show) }
        override suspend fun updateAvatarEngine(engine: AmmaAvatarEngine) =
            flow.update { it.copy(avatarEngine = engine) }
        override suspend fun updateVertexAvatarSource(source: VertexAvatarSource) =
            flow.update { it.copy(vertexAvatarSource = source) }
        override suspend fun updatePrebuiltAvatarName(name: String) =
            flow.update { it.copy(prebuiltAvatarName = name) }

        override suspend fun updateCustomGlbPath(filePath: String?) =
            flow.update { it.copy(customGlbPath = filePath) }
    }

    private class FakeLiveGateway : LiveConversationGateway {
        private val _events = MutableSharedFlow<LiveSessionEvent>(extraBufferCapacity = 32)
        override val events: Flow<LiveSessionEvent> = _events.asSharedFlow()
        var connected = false
        var greetingTriggered = false

        fun emitEvent(event: LiveSessionEvent) {
            _events.tryEmit(event)
        }

        override suspend fun connect(
            language: AmmaLanguage,
            voice: AmmaVoice,
            petName: String,
            requestOptions: LiveConnectOptions
        ) {
            connected = true
            _events.tryEmit(LiveSessionEvent.Connected)
        }

        override suspend fun sendAudioChunk(pcm16kBytes: ByteArray) = Unit
        override suspend fun sendUserText(text: String) = Unit
        override suspend fun triggerOpeningGreeting(language: AmmaLanguage, petName: String) {
            greetingTriggered = true
        }

        override suspend fun disconnect() {
            connected = false
        }
    }

    private class FakeLiveAudioEngine : LiveAudioEngine {
        var isMutedFlag = false
        var stopped = false
        var flushCount = 0
        var enqueuedChunks = 0
        private var playbackCb: ((AudioFrameMetrics, Boolean) -> Unit)? = null

        fun emitPlaybackMetrics(metrics: AudioFrameMetrics, playing: Boolean) {
            playbackCb?.invoke(metrics, playing)
        }

        override fun startCapture(
            onMicChunk: (ByteArray, AudioFrameMetrics) -> Unit,
            onError: (String) -> Unit
        ) {
            stopped = false
        }

        override fun startPlayback(onPlaybackMetrics: (AudioFrameMetrics, Boolean) -> Unit) {
            stopped = false
            playbackCb = onPlaybackMetrics
        }

        override fun enqueuePlaybackPcm(pcm24kBytes: ByteArray) {
            enqueuedChunks++
        }

        override fun flushPlayback() {
            flushCount++
        }

        override fun setMuted(muted: Boolean) {
            this.isMutedFlag = muted
        }

        override fun stopAll() {
            stopped = true
        }
    }
}
