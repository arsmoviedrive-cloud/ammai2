package com.example

import com.example.audio.LiveAudioEngine
import com.example.audio.StartupWelcomeSpeaker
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

    @Test
    fun `native startAudioConversation gateway avoids duplicate audio engine, animates lip-sync, and forwards mute`() =
        runTest(testDispatcher) {
            val nativeGateway = FakeLiveGateway(nativeAudio = true)
            val nativeAudio = FakeLiveAudioEngine()
            val nativeVm = AmmaViewModel(
                appContext = null,
                settingsStore = FakeSettingsStore(),
                liveGateway = nativeGateway,
                audioEngine = nativeAudio,
                startAnimationLoopOnInit = false
            )

            nativeVm.startConversation()
            advanceUntilIdle()

            assertTrue(nativeGateway.connected)
            assertEquals("Should not open duplicate AudioRecord when LiveSession manages audio", 0, nativeAudio.captureStarts)
            assertEquals("Should not open duplicate AudioTrack when LiveSession manages audio", 0, nativeAudio.playbackStarts)

            nativeGateway.emitEvent(LiveSessionEvent.OutputTranscriptDelta("என்ன கண்ணா, எப்படி இருக்க?"))
            advanceUntilIdle()
            assertEquals(CallConnectionState.SPEAKING, nativeVm.uiState.value.connectionState)
            assertTrue(nativeVm.uiState.value.isAmmaSpeaking)

            repeat(8) { nativeVm.stepAvatarBiomechanics(0.016f) }
            assertTrue(
                "Expected mouth openness > 0.2 while native audio conversation speaks",
                nativeVm.avatarAnimState.value.mouthOpenness > 0.2f
            )

            nativeVm.toggleMute()
            advanceUntilIdle()
            assertEquals(true, nativeGateway.lastMutedState)

            nativeGateway.emitEvent(LiveSessionEvent.InputTranscriptDelta("நான் நல்லா இருக்கேன் அம்மா"))
            advanceUntilIdle()
            assertFalse(nativeVm.uiState.value.isAmmaSpeaking)
        }

    @Test
    fun `onAppStarted speaks welcome message every time app opens with lip-sync and hides on-screen text`() =
        runTest(testDispatcher) {
            val welcomeSpeaker = FakeStartupWelcomeSpeaker(pcmResult = ByteArray(1600) { 24 })
            val customSettings = FakeSettingsStore().apply {
                updatePetName("தங்கம்")
                updateLanguage(AmmaLanguage.TAMIL)
            }
            val audio = FakeLiveAudioEngine()
            val vm = AmmaViewModel(
                appContext = null,
                settingsStore = customSettings,
                liveGateway = FakeLiveGateway(),
                audioEngine = audio,
                startAnimationLoopOnInit = false,
                startupWelcomeSpeaker = welcomeSpeaker
            )

            // First app start
            vm.onAppStarted()
            testScheduler.runCurrent()

            assertEquals(1, welcomeSpeaker.spokenTexts.size)
            assertTrue(welcomeSpeaker.spokenTexts.first().contains("தங்கம்"))
            assertEquals(CallConnectionState.IDLE, vm.uiState.value.connectionState)
            assertTrue("Should keep screen clean with no welcome transcript entry", vm.uiState.value.transcripts.isEmpty())
            assertEquals(1, audio.enqueuedChunks)
            assertEquals(true, audio.lastUseMediaLoudspeaker)

            // Simulate audio playback driving lip-sync during welcome greeting
            audio.emitPlaybackMetrics(
                AudioFrameMetrics(rmsNormalized = 0.7f, zeroCrossingRate = 0.14f, peakNormalized = 0.8f, isVoiceActive = true),
                playing = true
            )
            repeat(6) { vm.stepAvatarBiomechanics(0.016f) }
            assertTrue("Expected Amma's mouth to animate during spoken startup welcome", vm.avatarAnimState.value.mouthOpenness > 0.2f)

            // App goes to background and starts again -> speaks welcome message again!
            vm.onAppStopped()
            assertTrue(welcomeSpeaker.stopCalls >= 1)

            vm.onAppStarted()
            testScheduler.runCurrent()

            assertEquals("Expected welcome message to be spoken every time app opens", 2, welcomeSpeaker.spokenTexts.size)
            assertEquals(2, audio.enqueuedChunks)

            // Tapping Start Conversation immediately stops the startup welcome
            vm.startConversation()
            advanceUntilIdle()
            assertTrue(welcomeSpeaker.stopCalls >= 2)
            assertEquals(CallConnectionState.LISTENING, vm.uiState.value.connectionState)
        }

    @Test
    fun `onAppStarted falls back to direct TTS speech with lip-sync when WAV synthesis is unavailable`() =
        runTest(testDispatcher) {
            val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
            val directSpeaker = FakeStartupWelcomeSpeaker(pcmResult = null, directSpeakGate = gate)
            val vm = AmmaViewModel(
                appContext = null,
                settingsStore = FakeSettingsStore(),
                liveGateway = FakeLiveGateway(),
                audioEngine = FakeLiveAudioEngine(),
                startAnimationLoopOnInit = false,
                startupWelcomeSpeaker = directSpeaker
            )

            vm.onAppStarted()
            testScheduler.runCurrent()

            assertEquals(1, directSpeaker.directSpokenTexts.size)
            assertTrue(vm.uiState.value.isAmmaSpeaking)
            assertEquals(CallConnectionState.IDLE, vm.uiState.value.connectionState)
            repeat(6) { vm.stepAvatarBiomechanics(0.016f) }
            assertTrue("Expected lip-sync animation during direct TTS welcome fallback", vm.avatarAnimState.value.mouthOpenness > 0.2f)

            gate.complete(Unit)
            advanceUntilIdle()
            assertFalse(vm.uiState.value.isAmmaSpeaking)
        }

    @Test
    fun `touching screen triggers reaction and speaks reaction phrase aloud via media loudspeaker`() =
        runTest(testDispatcher) {
            val speaker = FakeStartupWelcomeSpeaker(pcmResult = ByteArray(1600) { 24 })
            val audio = FakeLiveAudioEngine()
            val vm = AmmaViewModel(
                appContext = null,
                settingsStore = FakeSettingsStore(),
                liveGateway = FakeLiveGateway(),
                audioEngine = audio,
                startAnimationLoopOnInit = false,
                startupWelcomeSpeaker = speaker
            )

            // Tap Amma's forehead/cheek on screen
            vm.onAvatarTap(normX = 0.5f, normY = 0.12f)
            testScheduler.runCurrent()

            assertNotNull("Expected active touch reaction", vm.uiState.value.activeReaction)
            assertEquals(1, speaker.spokenTexts.size)
            assertEquals(
                vm.uiState.value.activeReaction!!.type.tamilPhrase,
                speaker.spokenTexts.first()
            )
            assertEquals(true, audio.lastUseMediaLoudspeaker)
            assertEquals(1, audio.enqueuedChunks)
        }

    private class FakeStartupWelcomeSpeaker(
        private val pcmResult: ByteArray? = null,
        private val directSpeakGate: kotlinx.coroutines.CompletableDeferred<Unit>? = null
    ) : StartupWelcomeSpeaker {
        val spokenTexts = mutableListOf<String>()
        val directSpokenTexts = mutableListOf<String>()
        var stopCalls = 0
        var shutdownCalls = 0

        override suspend fun synthesizeWelcomePcm24k(text: String, language: AmmaLanguage): ByteArray? {
            spokenTexts.add(text)
            return pcmResult
        }

        override suspend fun speakDirectly(text: String, language: AmmaLanguage) {
            directSpokenTexts.add(text)
            directSpeakGate?.await()
        }

        override fun stop() {
            stopCalls++
        }

        override fun shutdown() {
            shutdownCalls++
        }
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

    private class FakeLiveGateway(
        private val nativeAudio: Boolean = false
    ) : LiveConversationGateway {
        private val _events = MutableSharedFlow<LiveSessionEvent>(extraBufferCapacity = 32)
        override val events: Flow<LiveSessionEvent> = _events.asSharedFlow()
        override val managesNativeAudio: Boolean get() = nativeAudio
        var connected = false
        var greetingTriggered = false
        var lastMutedState: Boolean? = null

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

        override suspend fun setMicMuted(muted: Boolean) {
            lastMutedState = muted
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
        var captureStarts = 0
        var playbackStarts = 0
        var lastUseMediaLoudspeaker: Boolean? = null
        private var playbackCb: ((AudioFrameMetrics, Boolean) -> Unit)? = null

        fun emitPlaybackMetrics(metrics: AudioFrameMetrics, playing: Boolean) {
            playbackCb?.invoke(metrics, playing)
        }

        override fun startCapture(
            onMicChunk: (ByteArray, AudioFrameMetrics) -> Unit,
            onError: (String) -> Unit
        ) {
            stopped = false
            captureStarts++
        }

        override fun startPlayback(onPlaybackMetrics: (AudioFrameMetrics, Boolean) -> Unit) {
            startPlayback(useMediaLoudspeaker = false, onPlaybackMetrics = onPlaybackMetrics)
        }

        override fun startPlayback(
            useMediaLoudspeaker: Boolean,
            onPlaybackMetrics: (AudioFrameMetrics, Boolean) -> Unit
        ) {
            stopped = false
            playbackStarts++
            lastUseMediaLoudspeaker = useMediaLoudspeaker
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
