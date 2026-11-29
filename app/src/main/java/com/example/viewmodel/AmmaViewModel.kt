package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.R
import com.example.audio.AndroidLiveAudioEngine
import com.example.audio.LiveAudioEngine
import com.example.audio.LocalTtsStartupWelcomeSpeaker
import com.example.audio.StartupWelcomeSpeaker
import com.example.audio.VoicePitchShifter
import com.example.audio.WavPcmDecoder
import com.example.avatar.ActiveTouchReaction
import com.example.avatar.AudioFrameMetrics
import com.example.avatar.AvatarAnimationController
import com.example.avatar.FacialLandmarkDetector
import com.example.avatar.GlbAssetLocator
import com.example.avatar.GlbModelSource
import com.example.avatar.LipSyncController
import com.example.avatar.LipSyncFrame
import com.example.avatar.LipSyncSpeakingStatus
import com.example.avatar.TalkingMode
import com.example.avatar.TalkingTomInteractionController
import com.example.avatar.TamilVisemeEngine
import com.example.avatar.TomEchoPhase
import com.example.avatar.TomEchoVadRecorder
import com.example.avatar.TouchReactionType
import com.example.avatar.VoicePitchPreset
import com.example.data.AmmaAvatarEngine
import com.example.data.AmmaLanguage
import com.example.data.AmmaPreferencesRepository
import com.example.data.AmmaSettings
import com.example.data.AmmaVoice
import com.example.data.AmmaVoiceEngine
import com.example.data.AppFontColorPreset
import com.example.data.AppFontSize
import com.example.data.AppThemePreset
import com.example.data.AppUiLanguage
import com.example.data.AvatarAnimationState
import com.example.data.AvatarEmotion
import com.example.data.CallConnectionState
import com.example.data.FacialLandmarks
import com.example.data.SettingsStore
import com.example.data.TranscriptEntry
import com.example.data.TranscriptSpeaker
import com.example.data.VertexAvatarSource
import com.example.live.AmmaPersonaPrompt
import com.example.live.CompositeLiveConversationGateway
import com.example.live.FreeTierLocalVoiceGateway
import com.example.live.FreeTierQuotaHandler
import com.example.live.LiveConnectOptions
import com.example.live.LiveConversationGateway
import com.example.live.LiveSessionEvent
import com.example.live.VertexLiveConfig
import com.example.update.AppUpdateCheckResult
import com.example.update.AppUpdateChecker
import com.example.update.AppUpdateState
import com.example.update.GitHubAppUpdateChecker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.sin
import kotlin.random.Random

private const val TAG = "AmmaViewModel"

data class AmmaUiState(
    val settings: AmmaSettings = AmmaSettings(),
    val connectionState: CallConnectionState = CallConnectionState.IDLE,
    val isMicMuted: Boolean = false,
    val micLevel: Float = 0f,
    val micSpectrum: List<Float> = List(7) { 0.08f },
    val isAmmaSpeaking: Boolean = false,
    val transcripts: List<TranscriptEntry> = emptyList(),
    val isTranscriptExpanded: Boolean = false,
    val isSettingsOpen: Boolean = false,
    val isCalibrationMode: Boolean = false,
    val isDetectingLandmarks: Boolean = false,
    val isTextComposerOpen: Boolean = false,
    val isLipSyncDebugVisible: Boolean = false,
    val isUserSpeaking: Boolean = false,
    val talkingMode: TalkingMode = TalkingMode.LIVE_AI,
    val voicePitchPreset: VoicePitchPreset = VoicePitchPreset.SWEET,
    val echoPhase: TomEchoPhase = TomEchoPhase.IDLE,
    val activeReaction: ActiveTouchReaction? = null,
    val portraitBitmap: Bitmap? = null,
    val glbModelSource: GlbModelSource = GlbModelSource.Missing(
        GlbAssetLocator.DEFAULT_ASSET_PATHS.map { "app/src/main/assets/$it" }
    ),
    val latestVideoFrame: Bitmap? = null,
    val videoFlushSignal: Int = 0,
    val isVertexConfigured: Boolean = VertexLiveConfig().isConfigured,
    val currentVersionName: String = BuildConfig.VERSION_NAME,
    val updateState: AppUpdateState = AppUpdateState.Idle,
    val isReleaseHistoryOpen: Boolean = false,
    val isLoadingReleaseHistory: Boolean = false,
    val releaseHistory: List<com.example.update.AppUpdateInfo> = emptyList(),
    val releaseHistoryError: String? = null,
    val isQuotaFallbackSuggested: Boolean = false,
    val errorMessage: String? = null
)

/**
 * Central MVVM ViewModel coordinating:
 *  - Gemini Live API bidirectional audio streaming & Tamil/English transcripts
 *  - Low-latency microphone capture & speaker playback with instant barge-in interruption
 *  - Uploaded mother photograph persistence & AI facial landmark calibration
 *  - 60 FPS organic avatar biomechanical loop (blinking, smiling, head motion, Tamil lip-sync)
 */
class AmmaViewModel(
    private val appContext: Application?,
    private val settingsStore: SettingsStore,
    private val liveGateway: LiveConversationGateway,
    private val audioEngine: LiveAudioEngine,
    private val landmarkDetector: FacialLandmarkDetector = FacialLandmarkDetector(),
    private val visemeEngine: TamilVisemeEngine = TamilVisemeEngine(),
    private val startAnimationLoopOnInit: Boolean = true,
    private val updateChecker: AppUpdateChecker = GitHubAppUpdateChecker(),
    private val currentVersionName: String = BuildConfig.VERSION_NAME,
    private val autoCheckUpdatesOnInit: Boolean = startAnimationLoopOnInit,
    private val startupWelcomeSpeaker: StartupWelcomeSpeaker? =
        appContext?.let { LocalTtsStartupWelcomeSpeaker(it) }
) : ViewModel() {

    private val _uiState = MutableStateFlow(AmmaUiState(currentVersionName = currentVersionName))
    val uiState: StateFlow<AmmaUiState> = _uiState.asStateFlow()

    private val _avatarAnimState = MutableStateFlow(AvatarAnimationState())
    val avatarAnimState: StateFlow<AvatarAnimationState> = _avatarAnimState.asStateFlow()

    val lipSyncController: LipSyncController = LipSyncController(visemeEngine)
    val avatar3DAnimationController = AvatarAnimationController(lipSyncController = lipSyncController)
    val talkingTomController: TalkingTomInteractionController = TalkingTomInteractionController()
    private val tomEchoVadRecorder = TomEchoVadRecorder()

    private val _lipSyncFrame = MutableStateFlow(lipSyncController.latestFrame)
    val lipSyncFrame: StateFlow<LipSyncFrame> = _lipSyncFrame.asStateFlow()

    private val _videoChunkFlow = MutableSharedFlow<ByteArray>(extraBufferCapacity = 64)
    val videoChunkFlow: SharedFlow<ByteArray> = _videoChunkFlow.asSharedFlow()

    @Volatile
    private var isVideoSegmentPlaying = false

    @Volatile
    private var latestPlaybackMetrics = AudioFrameMetrics()

    @Volatile
    private var isAudioTrackPlaying = false

    @Volatile
    private var latestMicLevel = 0f

    @Volatile
    private var isUserVoiceActive = false

    @Volatile
    private var lastExternal3DLipSyncMs = 0L

    @Volatile
    private var nativeSpeechActiveUntilMs = 0L

    @Volatile
    private var isStartupWelcomeDirectSpeaking = false

    private var animationLoopJob: Job? = null
    private var liveEventsJob: Job? = null
    private var activeCallJob: Job? = null
    private var startupWelcomeJob: Job? = null
    private var updateCheckJob: Job? = null
    private var hasAutoCheckedUpdates: Boolean = false
    private val transcriptIdSeq = AtomicLong(1L)

    // Internal smoothing state for the 60 FPS biomechanical controller
    private var smoothBrow = 0f
    private var elapsedTimeSec = 0f
    private var blinkCooldownSec = 2.4f
    private var blinkProgressSec = -1f
    private var pendingDoubleBlink = false

    init {
        observeSettings()
        observeLiveEvents()
        if (startAnimationLoopOnInit) {
            startAvatarBiomechanicsLoop()
        }
    }

    private fun observeSettings() {
        viewModelScope.launch {
            settingsStore.settingsFlow.collect { loaded ->
                val prevPath = _uiState.value.settings.customPortraitPath
                val prevGlbPath = _uiState.value.settings.customGlbPath
                _uiState.update { it.copy(settings = loaded) }
                if (_uiState.value.portraitBitmap == null || prevPath != loaded.customPortraitPath) {
                    loadPortraitBitmap(loaded.customPortraitPath)
                }
                if (prevGlbPath != loaded.customGlbPath ||
                    _uiState.value.glbModelSource is GlbModelSource.Missing
                ) {
                    refreshGlbModelSource(loaded.customGlbPath)
                }
                if (autoCheckUpdatesOnInit && loaded.autoCheckUpdates && !hasAutoCheckedUpdates) {
                    hasAutoCheckedUpdates = true
                    checkForAppUpdates(userInitiated = false)
                }
            }
        }
    }

    private fun refreshGlbModelSource(customGlbPath: String?) {
        val ctx = appContext ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val resolved = GlbAssetLocator.resolve(ctx, customGlbPath)
            _uiState.update { it.copy(glbModelSource = resolved) }
        }
    }

    private fun observeLiveEvents() {
        liveEventsJob?.cancel()
        liveEventsJob = viewModelScope.launch {
            liveGateway.events.collect { event ->
                when (event) {
                    is LiveSessionEvent.Connected -> {
                        _uiState.update {
                            it.copy(
                                connectionState = if (it.isMicMuted) {
                                    CallConnectionState.MUTED
                                } else {
                                    CallConnectionState.LISTENING
                                },
                                errorMessage = null
                            )
                        }
                    }

                    is LiveSessionEvent.AudioChunk -> {
                        audioEngine.enqueuePlaybackPcm(event.pcm24kBytes)
                        _uiState.update {
                            if (it.connectionState != CallConnectionState.IDLE) {
                                it.copy(
                                    connectionState = CallConnectionState.SPEAKING,
                                    isAmmaSpeaking = true
                                )
                            } else it
                        }
                    }

                    is LiveSessionEvent.VideoChunk -> {
                        _videoChunkFlow.tryEmit(event.bytes)
                        _uiState.update {
                            if (it.connectionState != CallConnectionState.IDLE) {
                                it.copy(
                                    connectionState = CallConnectionState.SPEAKING,
                                    isAmmaSpeaking = true
                                )
                            } else it
                        }
                    }

                    is LiveSessionEvent.VideoFrame -> {
                        _uiState.update {
                            if (it.connectionState != CallConnectionState.IDLE) {
                                it.copy(
                                    latestVideoFrame = event.bitmap,
                                    connectionState = CallConnectionState.SPEAKING,
                                    isAmmaSpeaking = true
                                )
                            } else it
                        }
                    }

                    is LiveSessionEvent.InputTranscriptDelta -> {
                        if (liveGateway.managesNativeAudio) {
                            nativeSpeechActiveUntilMs = 0L
                            lipSyncController.onPlaybackStoppedOrInterrupted()
                            _uiState.update { state ->
                                if (state.connectionState == CallConnectionState.SPEAKING) {
                                    state.copy(
                                        connectionState = if (state.isMicMuted) {
                                            CallConnectionState.MUTED
                                        } else {
                                            CallConnectionState.LISTENING
                                        },
                                        isAmmaSpeaking = false
                                    )
                                } else state
                            }
                        }
                        appendTranscriptDelta(TranscriptSpeaker.USER, event.text)
                    }

                    is LiveSessionEvent.OutputTranscriptDelta -> {
                        lipSyncController.enqueueTamilTranscriptDelta(event.text)
                        appendTranscriptDelta(TranscriptSpeaker.AMMA, event.text)
                        if (liveGateway.managesNativeAudio &&
                            _uiState.value.connectionState != CallConnectionState.IDLE
                        ) {
                            val estimatedMs = (event.text.length * 75L).coerceIn(650L, 1_800L)
                            nativeSpeechActiveUntilMs = System.currentTimeMillis() + estimatedMs
                            _uiState.update { state ->
                                if (state.connectionState != CallConnectionState.IDLE) {
                                    state.copy(
                                        connectionState = CallConnectionState.SPEAKING,
                                        isAmmaSpeaking = true
                                    )
                                } else state
                            }
                        }
                    }

                    is LiveSessionEvent.Interrupted -> {
                        nativeSpeechActiveUntilMs = 0L
                        handleBargeInFlush()
                    }

                    is LiveSessionEvent.TurnComplete -> {
                        finalizeOpenTranscripts()
                        _uiState.update { state ->
                            if (state.connectionState == CallConnectionState.SPEAKING &&
                                !isAudioTrackPlaying &&
                                !isVideoSegmentPlaying
                            ) {
                                state.copy(
                                    connectionState = if (state.isMicMuted) {
                                        CallConnectionState.MUTED
                                    } else {
                                        CallConnectionState.LISTENING
                                    },
                                    isAmmaSpeaking = false
                                )
                            } else state
                        }
                    }

                    is LiveSessionEvent.Error -> {
                        Log.e(TAG, "Gemini Live session error: ${event.message}")
                        handleSessionFailure(event.message)
                    }

                    is LiveSessionEvent.Closed -> {
                        if (_uiState.value.connectionState != CallConnectionState.IDLE) {
                            endConversation()
                        }
                    }
                }
            }
        }
    }

    /**
     * Called every time the app starts/opens (cold launch or returning to foreground).
     * Automatically speaks Amma's loving welcome message aloud with real-time lip-sync
     * without displaying any welcome message text card on screen.
     */
    fun onAppStarted() {
        val speaker = startupWelcomeSpeaker ?: return
        if (_uiState.value.connectionState != CallConnectionState.IDLE) return
        if (startupWelcomeJob?.isActive == true) return

        startupWelcomeJob = viewModelScope.launch {
            val settings = runCatching { settingsStore.settingsFlow.first() }
                .getOrElse { _uiState.value.settings }
            if (_uiState.value.connectionState != CallConnectionState.IDLE) return@launch

            val welcomeText = AmmaPersonaPrompt.buildStartupWelcomeMessage(
                language = settings.language,
                petName = settings.petName
            )
            performIdleSpeech(speaker = speaker, text = welcomeText, language = settings.language)
        }
    }

    /**
     * Speaks a playful touch-reaction phrase aloud through the full-volume media loudspeaker
     * with real-time lip-sync whenever the user taps Amma's portrait or reaction pills while idle.
     */
    private fun speakTouchReaction(type: TouchReactionType) {
        val speaker = startupWelcomeSpeaker ?: return
        if (_uiState.value.connectionState != CallConnectionState.IDLE) return

        cancelStartupWelcome(stopAudioEngine = true)
        startupWelcomeJob = viewModelScope.launch {
            val settings = _uiState.value.settings
            val reactionText = if (settings.language == AmmaLanguage.ENGLISH) {
                type.englishHint
            } else {
                type.tamilPhrase
            }
            performIdleSpeech(speaker = speaker, text = reactionText, language = settings.language)
        }
    }

    private suspend fun performIdleSpeech(
        speaker: StartupWelcomeSpeaker,
        text: String,
        language: AmmaLanguage
    ) {
        try {
            if (_uiState.value.connectionState != CallConnectionState.IDLE) return

            lipSyncController.enqueueTamilTranscriptDelta(text)

            val pcm24k = runCatching {
                speaker.synthesizeWelcomePcm24k(text, language)
            }.getOrNull()

            if (_uiState.value.connectionState != CallConnectionState.IDLE) return

            if (pcm24k != null && pcm24k.isNotEmpty()) {
                var playbackFinished = false
                var sawPlaying = false
                try {
                    audioEngine.startPlayback(useMediaLoudspeaker = true) { metrics, playing ->
                        latestPlaybackMetrics = metrics
                        isAudioTrackPlaying = playing
                        if (playing) sawPlaying = true
                        if (sawPlaying && !playing) playbackFinished = true
                        lipSyncController.updateAudioPlaybackState(
                            isPlaying = playing,
                            metrics = metrics,
                            playbackDurationAdvanceMs = if (playing) 25L else 0L
                        )
                        if (_uiState.value.connectionState == CallConnectionState.IDLE) {
                            _uiState.update { state ->
                                if (state.connectionState == CallConnectionState.IDLE) {
                                    state.copy(isAmmaSpeaking = playing)
                                } else state
                            }
                        }
                    }
                    _uiState.update { state ->
                        if (state.connectionState == CallConnectionState.IDLE) {
                            state.copy(isAmmaSpeaking = true)
                        } else state
                    }
                    audioEngine.enqueuePlaybackPcm(pcm24k)

                    val expectedDurationMs =
                        ((pcm24k.size / 2L) * 1000L / WavPcmDecoder.TARGET_SAMPLE_RATE_HZ)
                            .coerceIn(350L, 15_000L)
                    val deadlineMs = System.currentTimeMillis() + expectedDurationMs + 900L
                    while (kotlin.coroutines.coroutineContext[Job]?.isActive == true &&
                        _uiState.value.connectionState == CallConnectionState.IDLE &&
                        !playbackFinished &&
                        System.currentTimeMillis() < deadlineMs
                    ) {
                        delay(50L)
                    }
                } finally {
                    if (_uiState.value.connectionState == CallConnectionState.IDLE) {
                        audioEngine.stopAll()
                        latestPlaybackMetrics = AudioFrameMetrics()
                        isAudioTrackPlaying = false
                        lipSyncController.onPlaybackStoppedOrInterrupted()
                        _uiState.update { state ->
                            if (state.connectionState == CallConnectionState.IDLE) {
                                state.copy(isAmmaSpeaking = false)
                            } else state
                        }
                    }
                }
            } else {
                // Direct speaker fallback when OEM TTS does not support WAV file synthesis
                isStartupWelcomeDirectSpeaking = true
                _uiState.update { state ->
                    if (state.connectionState == CallConnectionState.IDLE) {
                        state.copy(isAmmaSpeaking = true)
                    } else state
                }
                try {
                    speaker.speakDirectly(text, language)
                } finally {
                    isStartupWelcomeDirectSpeaking = false
                    if (_uiState.value.connectionState == CallConnectionState.IDLE) {
                        lipSyncController.onPlaybackStoppedOrInterrupted()
                        _uiState.update { state ->
                            if (state.connectionState == CallConnectionState.IDLE) {
                                state.copy(isAmmaSpeaking = false)
                            } else state
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Idle speech skipped safely", e)
        }
    }

    /**
     * Stops any active startup welcome speech when the app moves to the background,
     * so opening the app again speaks the welcome message fresh every time.
     */
    fun onAppStopped() {
        cancelStartupWelcome(stopAudioEngine = true)
    }

    private fun cancelStartupWelcome(stopAudioEngine: Boolean = true) {
        startupWelcomeJob?.cancel()
        startupWelcomeJob = null
        isStartupWelcomeDirectSpeaking = false
        startupWelcomeSpeaker?.stop()
        if (stopAudioEngine && _uiState.value.connectionState == CallConnectionState.IDLE) {
            audioEngine.stopAll()
            latestPlaybackMetrics = AudioFrameMetrics()
            isAudioTrackPlaying = false
            lipSyncController.onPlaybackStoppedOrInterrupted()
            _uiState.update { state ->
                if (state.connectionState == CallConnectionState.IDLE && state.isAmmaSpeaking) {
                    state.copy(isAmmaSpeaking = false)
                } else state
            }
        }
    }

    /**
     * Starts a real-time two-way voice conversation with Amma AI via Firebase AI Logic Gemini Live API.
     */
    fun startConversation() {
        val current = _uiState.value.connectionState
        if (current == CallConnectionState.CONNECTING ||
            current == CallConnectionState.LISTENING ||
            current == CallConnectionState.SPEAKING
        ) {
            return
        }

        cancelStartupWelcome(stopAudioEngine = true)
        activeCallJob?.cancel()
        activeCallJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    connectionState = CallConnectionState.CONNECTING,
                    isMicMuted = false,
                    isAmmaSpeaking = false,
                    isQuotaFallbackSuggested = false,
                    errorMessage = null
                )
            }
            lipSyncController.resetToNeutral()
            _lipSyncFrame.value = lipSyncController.latestFrame
            audioEngine.setMuted(false)

            try {
                val settings = _uiState.value.settings
                nativeSpeechActiveUntilMs = 0L

                liveGateway.connect(
                    language = settings.language,
                    voice = settings.voice,
                    petName = settings.petName,
                    requestOptions = LiveConnectOptions(
                        avatarEngine = settings.avatarEngine,
                        voiceEngine = settings.voiceEngine,
                        vertexAvatarSource = settings.vertexAvatarSource,
                        prebuiltAvatarName = settings.prebuiltAvatarName,
                        motherPortraitBitmap = _uiState.value.portraitBitmap
                    )
                )

                // When Firebase AI Logic `LiveSession.startAudioConversation()` is active,
                // the SDK owns full-duplex AudioRecord + AudioTrack directly so we do not open
                // a competing AndroidLiveAudioEngine microphone or speaker stream.
                if (!liveGateway.managesNativeAudio) {
                    audioEngine.startPlayback { metrics, playing ->
                        latestPlaybackMetrics = metrics
                        isAudioTrackPlaying = playing
                        lipSyncController.updateAudioPlaybackState(
                            isPlaying = playing,
                            metrics = metrics,
                            playbackDurationAdvanceMs = if (playing) 25L else 0L
                        )
                        if (!playing && _uiState.value.connectionState == CallConnectionState.SPEAKING) {
                            _uiState.update { state ->
                                if (state.connectionState == CallConnectionState.SPEAKING) {
                                    state.copy(
                                        connectionState = if (state.isMicMuted) {
                                            CallConnectionState.MUTED
                                        } else {
                                            CallConnectionState.LISTENING
                                        },
                                        isAmmaSpeaking = false
                                    )
                                } else state
                            }
                        }
                    }

                    audioEngine.startCapture(
                        onMicChunk = { pcmBytes, metrics ->
                            val userTalking = !_uiState.value.isMicMuted && metrics.isVoiceActive
                            latestMicLevel = if (_uiState.value.isMicMuted) 0f else metrics.rmsNormalized
                            isUserVoiceActive = userTalking
                            lipSyncController.updateUserSpeechState(userTalking)
                            updateMicVisuals(latestMicLevel, userTalking)
                            if (pcmBytes.isNotEmpty()) {
                                viewModelScope.launch(Dispatchers.IO) {
                                    liveGateway.sendAudioChunk(pcmBytes)
                                }
                            }
                        },
                        onError = { micErr ->
                            Log.e(TAG, "Microphone error: $micErr")
                            _uiState.update { it.copy(errorMessage = micErr) }
                        }
                    )
                }

                // Warmly invite Amma to speak her loving Tamil greeting immediately upon connect
                liveGateway.triggerOpeningGreeting(
                    language = settings.language,
                    petName = settings.petName
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini Live connection timed out", e)
                handleSessionFailure("Connection to Amma timed out. Please check your internet and try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start Amma Live conversation", e)
                val classified = FreeTierQuotaHandler.classify(e)
                handleSessionFailure(
                    message = classified.userMessage,
                    suggestLocalVoiceFallback = classified.suggestLocalVoiceFallback
                )
            }
        }
    }

    /**
     * Starts whichever interaction mode is currently selected:
     * - [TalkingMode.REPEAT_ECHO]: Classic Talking Tom listen-and-repeat voice mimic with pitch effect
     * - [TalkingMode.LIVE_AI]: Real-time two-way Chennai Tamil Gemini Live mother conversation
     */
    fun startActiveMode() {
        when (_uiState.value.talkingMode) {
            TalkingMode.REPEAT_ECHO -> startTalkingTomEcho()
            TalkingMode.LIVE_AI -> startConversation()
        }
    }

    /**
     * Switches between Talking Tom Listen-and-Repeat mode and Live Gemini AI Mother Chat.
     */
    fun selectTalkingMode(mode: TalkingMode) {
        if (_uiState.value.talkingMode == mode) return
        if (_uiState.value.connectionState != CallConnectionState.IDLE) {
            endConversation()
        }
        _uiState.update {
            it.copy(
                talkingMode = mode,
                echoPhase = TomEchoPhase.IDLE,
                errorMessage = null
            )
        }
    }

    /**
     * Cycles Talking Tom voice pitch effect (Sweet 1.2x -> Playful 1.4x -> Natural 1.0x -> Deep 0.8x).
     */
    fun cycleVoicePitch() {
        val nextPitch = _uiState.value.voicePitchPreset.next()
        _uiState.update { it.copy(voicePitchPreset = nextPitch) }
        triggerReaction(TouchReactionType.CHEEK_PET, originNormX = 0.78f, originNormY = 0.45f)
    }

    /**
     * Handles direct Talking Tom-style touch/pet gestures on Amma's portrait using calibrated landmarks.
     */
    fun onAvatarTap(normX: Float, normY: Float) {
        val zone = talkingTomController.hitTestPortraitZone(
            normX = normX,
            normY = normY,
            landmarks = _uiState.value.settings.landmarks
        )
        triggerReaction(zone, originNormX = normX, originNormY = normY)
    }

    /**
     * Triggers an expressive Talking Tom reaction (hearts, filter coffee, laugh, cheek pet, head pat)
     * with floating particles, Tamil speech bubble, facial animation, and gentle chime feedback.
     */
    fun triggerReaction(
        type: TouchReactionType,
        originNormX: Float = 0.5f,
        originNormY: Float = 0.30f
    ) {
        val reaction = talkingTomController.triggerReaction(
            type = type,
            originNormX = originNormX,
            originNormY = originNormY
        )
        _uiState.update { it.copy(activeReaction = reaction) }

        // Speak Amma's warm reaction phrase aloud loudly when idle; otherwise play boosted chime
        if (_uiState.value.connectionState == CallConnectionState.IDLE && startupWelcomeSpeaker != null) {
            speakTouchReaction(type)
        } else if (appContext != null && !isAudioTrackPlaying &&
            _uiState.value.connectionState != CallConnectionState.SPEAKING
        ) {
            playStandaloneReactionChime(type)
        }
    }

    private fun playStandaloneReactionChime(type: TouchReactionType) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val pcm = VoicePitchShifter.synthesizeReactionChimePcm24k(type)
                if (pcm.isEmpty()) return@launch
                if (_uiState.value.connectionState != CallConnectionState.IDLE) {
                    audioEngine.enqueuePlaybackPcm(pcm)
                    return@launch
                }
                val format = android.media.AudioFormat.Builder()
                    .setSampleRate(VoicePitchShifter.OUTPUT_RATE_HZ)
                    .setEncoding(android.media.AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(android.media.AudioFormat.CHANNEL_OUT_MONO)
                    .build()
                val attrs = android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val track = android.media.AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(pcm.size.coerceAtLeast(4096))
                    .setTransferMode(android.media.AudioTrack.MODE_STATIC)
                    .build()
                try {
                    track.setVolume(android.media.AudioTrack.getMaxVolume())
                    track.write(pcm, 0, pcm.size)
                    track.play()
                    val durationMs = (pcm.size / 2) * 1000L / VoicePitchShifter.OUTPUT_RATE_HZ
                    delay(durationMs + 120L)
                } finally {
                    runCatching {
                        track.stop()
                        track.release()
                    }
                }
            }
        }
    }

    /**
     * Starts Talking Tom-style Listen & Repeat mode:
     * listens via the Android microphone, waits for a natural pause after you speak,
     * pitch-shifts your speech, and plays it back with real-time synchronized lip animation.
     */
    fun startTalkingTomEcho() {
        val current = _uiState.value.connectionState
        if (current == CallConnectionState.CONNECTING ||
            current == CallConnectionState.LISTENING ||
            current == CallConnectionState.SPEAKING
        ) {
            return
        }

        cancelStartupWelcome(stopAudioEngine = true)
        activeCallJob?.cancel()
        activeCallJob = viewModelScope.launch {
            tomEchoVadRecorder.reset()
            lipSyncController.resetToNeutral()
            _lipSyncFrame.value = lipSyncController.latestFrame
            audioEngine.setMuted(false)

            _uiState.update {
                it.copy(
                    talkingMode = TalkingMode.REPEAT_ECHO,
                    connectionState = CallConnectionState.LISTENING,
                    echoPhase = TomEchoPhase.LISTENING,
                    isMicMuted = false,
                    isAmmaSpeaking = false,
                    errorMessage = null
                )
            }

            try {
                audioEngine.startPlayback { metrics, playing ->
                    latestPlaybackMetrics = metrics
                    isAudioTrackPlaying = playing
                    lipSyncController.updateAudioPlaybackState(
                        isPlaying = playing,
                        metrics = metrics,
                        playbackDurationAdvanceMs = if (playing) 25L else 0L
                    )
                    if (!playing && _uiState.value.connectionState == CallConnectionState.SPEAKING) {
                        _uiState.update { state ->
                            if (state.connectionState == CallConnectionState.SPEAKING) {
                                state.copy(
                                    connectionState = if (state.isMicMuted) {
                                        CallConnectionState.MUTED
                                    } else {
                                        CallConnectionState.LISTENING
                                    },
                                    echoPhase = if (state.isMicMuted) TomEchoPhase.IDLE else TomEchoPhase.LISTENING,
                                    isAmmaSpeaking = false
                                )
                            } else state
                        }
                    }
                }

                audioEngine.startCapture(
                    onMicChunk = { pcmBytes, metrics ->
                        // Ignore speaker echo while Amma is repeating back
                        if (isAudioTrackPlaying || _uiState.value.connectionState == CallConnectionState.SPEAKING) {
                            tomEchoVadRecorder.reset()
                            lipSyncController.updateUserSpeechState(false)
                            return@startCapture
                        }

                        val muted = _uiState.value.isMicMuted
                        val userTalking = !muted && metrics.isVoiceActive
                        latestMicLevel = if (muted) 0f else metrics.rmsNormalized
                        isUserVoiceActive = userTalking
                        lipSyncController.updateUserSpeechState(userTalking)
                        updateMicVisuals(latestMicLevel, userTalking)

                        if (!muted && pcmBytes.isNotEmpty()) {
                            val completedPhrase = tomEchoVadRecorder.onMicChunk(pcmBytes, metrics)
                            if (completedPhrase != null) {
                                isUserVoiceActive = false
                                lipSyncController.updateUserSpeechState(false)
                                val pitchFactor = _uiState.value.voicePitchPreset.pitchFactor
                                val shiftedPcm24k = VoicePitchShifter.pitchShiftPcm16(
                                    inputPcm16 = completedPhrase,
                                    inputRateHz = VoicePitchShifter.INPUT_RATE_HZ,
                                    outputRateHz = VoicePitchShifter.OUTPUT_RATE_HZ,
                                    pitchFactor = pitchFactor
                                )
                                if (shiftedPcm24k.isNotEmpty()) {
                                    _uiState.update { state ->
                                        state.copy(
                                            connectionState = CallConnectionState.SPEAKING,
                                            echoPhase = TomEchoPhase.REPEATING,
                                            isAmmaSpeaking = true,
                                            isUserSpeaking = false
                                        )
                                    }
                                    audioEngine.enqueuePlaybackPcm(shiftedPcm24k)
                                }
                            } else {
                                val nextPhase = if (tomEchoVadRecorder.isRecordingPhrase) {
                                    TomEchoPhase.RECORDING
                                } else {
                                    TomEchoPhase.LISTENING
                                }
                                if (_uiState.value.echoPhase != nextPhase) {
                                    _uiState.update { it.copy(echoPhase = nextPhase) }
                                }
                            }
                        }
                    },
                    onError = { micErr ->
                        Log.e(TAG, "Talking Tom mic error: $micErr")
                        _uiState.update { it.copy(errorMessage = micErr) }
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start Talking Tom Repeat mode", e)
                handleSessionFailure(e.localizedMessage ?: "Unable to start microphone.")
            }
        }
    }

    /**
     * Ends the live call cleanly, releasing microphone, speaker, and Gemini Live WebSocket resources.
     */
    fun endConversation() {
        cancelStartupWelcome(stopAudioEngine = false)
        activeCallJob?.cancel()
        activeCallJob = null
        audioEngine.stopAll()
        tomEchoVadRecorder.reset()
        lipSyncController.resetToNeutral()
        _lipSyncFrame.value = lipSyncController.latestFrame
        latestPlaybackMetrics = AudioFrameMetrics()
        isAudioTrackPlaying = false
        nativeSpeechActiveUntilMs = 0L
        latestMicLevel = 0f
        isUserVoiceActive = false

        viewModelScope.launch {
            liveGateway.disconnect()
        }

        _uiState.update {
            it.copy(
                connectionState = CallConnectionState.IDLE,
                echoPhase = TomEchoPhase.IDLE,
                isMicMuted = false,
                isAmmaSpeaking = false,
                isUserSpeaking = false,
                micLevel = 0f,
                micSpectrum = List(7) { 0.08f },
                isTextComposerOpen = false,
                latestVideoFrame = null,
                videoFlushSignal = it.videoFlushSignal + 1
            )
        }
    }

    fun onVideoPlaybackStateChanged(isPlaying: Boolean) {
        isVideoSegmentPlaying = isPlaying
        if (!isPlaying && !isAudioTrackPlaying) {
            _uiState.update { state ->
                if (state.connectionState == CallConnectionState.SPEAKING) {
                    state.copy(
                        connectionState = if (state.isMicMuted) {
                            CallConnectionState.MUTED
                        } else {
                            CallConnectionState.LISTENING
                        },
                        isAmmaSpeaking = false
                    )
                } else state
            }
        }
    }

    /**
     * Toggles microphone mute while keeping the live conversation active.
     */
    fun toggleMute() {
        val state = _uiState.value
        if (state.connectionState == CallConnectionState.IDLE ||
            state.connectionState == CallConnectionState.CONNECTING
        ) return

        val nextMuted = !state.isMicMuted
        audioEngine.setMuted(nextMuted)
        if (liveGateway.managesNativeAudio) {
            viewModelScope.launch {
                liveGateway.setMicMuted(nextMuted)
            }
        }
        if (nextMuted) {
            latestMicLevel = 0f
            isUserVoiceActive = false
            lipSyncController.updateUserSpeechState(false)
        }
        _uiState.update {
            it.copy(
                isMicMuted = nextMuted,
                isUserSpeaking = if (nextMuted) false else it.isUserSpeaking,
                micLevel = if (nextMuted) 0f else it.micLevel,
                micSpectrum = if (nextMuted) List(7) { 0.08f } else it.micSpectrum,
                connectionState = when {
                    it.isAmmaSpeaking -> CallConnectionState.SPEAKING
                    nextMuted -> CallConnectionState.MUTED
                    else -> CallConnectionState.LISTENING
                }
            )
        }
    }

    /**
     * Immediately interrupts Amma mid-sentence (barge-in), flushing audio buffers so the user can speak.
     */
    fun interruptAmma() {
        handleBargeInFlush()
        if (_uiState.value.isMicMuted) {
            toggleMute()
        }
    }

    /**
     * Sends a typed or quick-chip Tamil/English message into the active Gemini Live session.
     * Useful in noisy rooms or emulator environments without a physical microphone.
     */
    fun sendTextMessage(message: String) {
        val trimmed = message.trim()
        if (trimmed.isEmpty()) return

        val state = _uiState.value.connectionState
        if (state == CallConnectionState.IDLE || state == CallConnectionState.ERROR) {
            return
        }

        handleBargeInFlush()
        appendTranscriptDelta(TranscriptSpeaker.USER, trimmed, forceNewEntry = true)
        viewModelScope.launch {
            try {
                liveGateway.sendUserText(trimmed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to send message to Live session", e)
                _uiState.update {
                    it.copy(errorMessage = e.localizedMessage ?: "Could not send message.")
                }
            }
        }
    }

    /**
     * Imports the user's mother's uploaded photograph from Android Photo Picker into private storage,
     * preserves her identity, and automatically detects eye/mouth facial landmarks.
     */
    fun importMotherPhoto(uri: Uri) {
        val ctx = appContext ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isDetectingLandmarks = true, errorMessage = null) }
            try {
                val savedResult = withContext(Dispatchers.IO) {
                    val decoded = decodeSampledBitmapFromUri(ctx, uri, maxSide = 1440)
                        ?: throw IllegalStateException("Could not decode the selected photograph.")
                    val targetFile = File(ctx.filesDir, "amma_mother_portrait.jpg")
                    FileOutputStream(targetFile).use { out ->
                        decoded.compress(Bitmap.CompressFormat.JPEG, 92, out)
                    }
                    targetFile.absolutePath to decoded
                }

                val (savedPath, bitmap) = savedResult
                _uiState.update { it.copy(portraitBitmap = bitmap) }

                val detected = landmarkDetector.detectLandmarks(bitmap)
                settingsStore.updateCustomPortrait(savedPath, detected)
                _uiState.update { it.copy(isDetectingLandmarks = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to import mother photograph", e)
                _uiState.update {
                    it.copy(
                        isDetectingLandmarks = false,
                        errorMessage = e.localizedMessage ?: "Unable to load the selected photo."
                    )
                }
            }
        }
    }

    /**
     * Re-runs Gemini Vision + on-device facial landmark detection on the currently active portrait.
     */
    fun autoDetectLandmarksOnCurrentPortrait() {
        val bitmap = _uiState.value.portraitBitmap ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isDetectingLandmarks = true, errorMessage = null) }
            try {
                val detected = landmarkDetector.detectLandmarks(bitmap)
                settingsStore.updateLandmarks(detected)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Auto landmark detection failed", e)
                _uiState.update {
                    it.copy(errorMessage = "Could not auto-detect face pins. You can drag them manually.")
                }
            } finally {
                _uiState.update { it.copy(isDetectingLandmarks = false) }
            }
        }
    }

    fun restoreDefaultPortrait() {
        viewModelScope.launch {
            val ctx = appContext
            if (ctx != null) {
                withContext(Dispatchers.IO) {
                    File(ctx.filesDir, "amma_mother_portrait.jpg").delete()
                }
            }
            val defaultLandmarks = FacialLandmarks()
            settingsStore.updateCustomPortrait(null, defaultLandmarks)
            loadPortraitBitmap(null)
        }
    }

    fun updateLandmarks(landmarks: FacialLandmarks) {
        _uiState.update { it.copy(settings = it.settings.copy(landmarks = landmarks)) }
        viewModelScope.launch {
            settingsStore.updateLandmarks(landmarks)
        }
    }

    fun updateLanguage(language: AmmaLanguage) {
        viewModelScope.launch { settingsStore.updateLanguage(language) }
    }

    fun updateVoice(voice: AmmaVoice) {
        viewModelScope.launch { settingsStore.updateVoice(voice) }
    }

    fun updateVoiceEngine(engine: AmmaVoiceEngine) {
        _uiState.update {
            it.copy(
                settings = it.settings.copy(voiceEngine = engine),
                isQuotaFallbackSuggested = false
            )
        }
        viewModelScope.launch { settingsStore.updateVoiceEngine(engine) }
    }

    /**
     * Switches to the ₹0 Free Local Tamil Voice (Piper / Device TTS + Gemini 3.8 Flash free tier)
     * and restarts the conversation cleanly when Gemini Live free-tier quota is reached.
     */
    fun switchToFreeLocalVoiceAndRetry() {
        updateVoiceEngine(AmmaVoiceEngine.LOCAL_TAMIL_PIPER_TTS)
        _uiState.update {
            it.copy(
                talkingMode = TalkingMode.LIVE_AI,
                errorMessage = null,
                isQuotaFallbackSuggested = false,
                connectionState = CallConnectionState.IDLE
            )
        }
        startConversation()
    }

    fun updatePetName(petName: String) {
        viewModelScope.launch { settingsStore.updatePetName(petName) }
    }

    fun updateExpressiveness(value: Float) {
        viewModelScope.launch { settingsStore.updateExpressiveness(value) }
    }

    fun updateShowTranscript(show: Boolean) {
        viewModelScope.launch { settingsStore.updateShowTranscript(show) }
    }

    fun updateAvatarEngine(engine: AmmaAvatarEngine) {
        viewModelScope.launch { settingsStore.updateAvatarEngine(engine) }
    }

    fun updateVertexAvatarSource(source: VertexAvatarSource) {
        viewModelScope.launch { settingsStore.updateVertexAvatarSource(source) }
    }

    fun updatePrebuiltAvatarName(name: String) {
        viewModelScope.launch { settingsStore.updatePrebuiltAvatarName(name) }
    }

    /**
     * Imports a user-selected `amma.glb` model from Android's zero-permission Document Picker,
     * verifies the glTF 2.0 binary header, persists it, and activates the 3D GLB avatar engine.
     */
    fun importGlbModel(uri: Uri) {
        val ctx = appContext ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(errorMessage = null) }
            val result = withContext(Dispatchers.IO) {
                GlbAssetLocator.importGlbFromUri(ctx, uri)
            }
            result.onSuccess { savedFile ->
                settingsStore.updateCustomGlbPath(savedFile.absolutePath)
                settingsStore.updateAvatarEngine(AmmaAvatarEngine.AVATAR_3D_GLB)
                _uiState.update {
                    it.copy(
                        glbModelSource = GlbModelSource.LocalFile(savedFile.absolutePath),
                        errorMessage = null
                    )
                }
            }.onFailure { err ->
                Log.e(TAG, "Failed to import GLB model", err)
                _uiState.update {
                    it.copy(
                        errorMessage = err.localizedMessage
                            ?: "Selected file is not a valid binary .glb (glTF 2.0) model."
                    )
                }
            }
        }
    }

    fun clearImportedGlb() {
        val ctx = appContext ?: return
        viewModelScope.launch {
            val currentPath = _uiState.value.settings.customGlbPath
            withContext(Dispatchers.IO) {
                if (!currentPath.isNullOrBlank()) {
                    File(currentPath).delete()
                }
            }
            settingsStore.updateCustomGlbPath(null)
            refreshGlbModelSource(null)
        }
    }

    fun toggleSettings(open: Boolean) {
        _uiState.update { it.copy(isSettingsOpen = open) }
    }

    fun toggleCalibrationMode(open: Boolean) {
        _uiState.update {
            it.copy(
                isCalibrationMode = open,
                isSettingsOpen = if (open) false else it.isSettingsOpen
            )
        }
    }

    fun toggleTranscriptExpanded() {
        _uiState.update { it.copy(isTranscriptExpanded = !it.isTranscriptExpanded) }
    }

    fun toggleTextComposer() {
        _uiState.update { it.copy(isTextComposerOpen = !it.isTextComposerOpen) }
    }

    fun toggleLipSyncDebug(visible: Boolean = !_uiState.value.isLipSyncDebugVisible) {
        _uiState.update { it.copy(isLipSyncDebugVisible = visible) }
    }

    /**
     * Receives live [LipSyncFrame] updates emitted from the 3D Filament Choreographer frame loop
     * so the debug panel stays synchronized at 60 FPS without double-stepping [lipSyncController].
     */
    fun on3DLipSyncFrame(frame: LipSyncFrame) {
        lastExternal3DLipSyncMs = System.currentTimeMillis()
        _lipSyncFrame.value = frame
    }

    fun dismissError() {
        _uiState.update {
            it.copy(
                errorMessage = null,
                isQuotaFallbackSuggested = false,
                connectionState = if (it.connectionState == CallConnectionState.ERROR) {
                    CallConnectionState.IDLE
                } else {
                    it.connectionState
                }
            )
        }
    }

    /**
     * Checks https://github.com/arsmoviedrive-cloud/ammai2 for a newer release or version tag.
     * When [userInitiated] is false (automatic launch check), respects a previously dismissed
     * release tag so the dialog does not repeatedly interrupt the user.
     */
    fun checkForAppUpdates(userInitiated: Boolean = true) {
        updateCheckJob?.cancel()
        updateCheckJob = viewModelScope.launch {
            _uiState.update { it.copy(updateState = AppUpdateState.Checking) }
            val result = updateChecker.checkForUpdate(currentVersionName)
            val dismissedTag = _uiState.value.settings.dismissedUpdateVersion
            val newState = when (result) {
                is AppUpdateCheckResult.UpdateAvailable -> {
                    val alreadyDismissed = !userInitiated &&
                        !dismissedTag.isNullOrBlank() &&
                        dismissedTag.equals(result.info.versionTag, ignoreCase = true)
                    AppUpdateState.UpdateAvailable(
                        currentVersion = currentVersionName,
                        info = result.info,
                        isDismissed = alreadyDismissed
                    )
                }

                is AppUpdateCheckResult.UpToDate ->
                    AppUpdateState.UpToDate(currentVersionName, result.latestInfo)

                is AppUpdateCheckResult.NoReleasesPublished ->
                    AppUpdateState.NoReleasesPublished(currentVersionName)

                is AppUpdateCheckResult.Failure ->
                    AppUpdateState.Error(result.reason)
            }
            val checkedAtMs = System.currentTimeMillis()
            _uiState.update {
                it.copy(
                    updateState = newState,
                    settings = it.settings.copy(lastUpdateCheckedEpochMs = checkedAtMs)
                )
            }
            settingsStore.updateLastUpdateCheckedEpochMs(checkedAtMs)
        }
    }

    fun openReleaseHistory() {
        _uiState.update {
            it.copy(
                isReleaseHistoryOpen = true,
                isLoadingReleaseHistory = true,
                releaseHistoryError = null
            )
        }
        viewModelScope.launch {
            when (val res = updateChecker.fetchReleaseHistory(limit = 10)) {
                is com.example.update.ReleaseHistoryResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoadingReleaseHistory = false,
                            releaseHistory = res.releases,
                            releaseHistoryError = null
                        )
                    }
                }
                is com.example.update.ReleaseHistoryResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isLoadingReleaseHistory = false,
                            releaseHistoryError = res.reason
                        )
                    }
                }
            }
        }
    }

    fun closeReleaseHistory() {
        _uiState.update { it.copy(isReleaseHistoryOpen = false) }
    }

    fun dismissUpdatePrompt() {
        val currentUpdate = _uiState.value.updateState as? AppUpdateState.UpdateAvailable ?: return
        _uiState.update {
            it.copy(updateState = currentUpdate.copy(isDismissed = true))
        }
        viewModelScope.launch {
            settingsStore.updateDismissedUpdateVersion(currentUpdate.info.versionTag)
        }
    }

    fun updateAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.updateAutoCheckUpdates(enabled)
        }
        if (enabled && _uiState.value.updateState is AppUpdateState.Idle) {
            checkForAppUpdates(userInitiated = false)
        }
    }

    fun updateHideAllButtons(hide: Boolean) {
        _uiState.update { it.copy(settings = it.settings.copy(hideAllButtons = hide)) }
        viewModelScope.launch {
            settingsStore.updateHideAllButtons(hide)
        }
    }

    fun updateFontSize(fontSize: AppFontSize) {
        _uiState.update { it.copy(settings = it.settings.copy(fontSize = fontSize)) }
        viewModelScope.launch {
            settingsStore.updateFontSize(fontSize)
        }
    }

    fun updateAppUiLanguage(language: AppUiLanguage) {
        _uiState.update { it.copy(settings = it.settings.copy(appUiLanguage = language)) }
        viewModelScope.launch {
            settingsStore.updateAppUiLanguage(language)
        }
    }

    fun updateThemeAndFontColor(
        themePreset: AppThemePreset,
        fontColorPreset: AppFontColorPreset,
        customFontColorArgb: Int
    ) {
        _uiState.update {
            it.copy(
                settings = it.settings.copy(
                    themePreset = themePreset,
                    fontColorPreset = fontColorPreset,
                    customFontColorArgb = customFontColorArgb
                )
            )
        }
        viewModelScope.launch {
            settingsStore.updateThemeAndFontColor(
                themePreset = themePreset,
                fontColorPreset = fontColorPreset,
                customFontColorArgb = customFontColorArgb
            )
        }
    }

    private fun handleBargeInFlush() {
        audioEngine.flushPlayback()
        tomEchoVadRecorder.reset()
        lipSyncController.onPlaybackStoppedOrInterrupted()
        latestPlaybackMetrics = AudioFrameMetrics()
        isAudioTrackPlaying = false
        nativeSpeechActiveUntilMs = 0L
        isVideoSegmentPlaying = false
        finalizeOpenTranscripts()
        _uiState.update { state ->
            if (state.connectionState != CallConnectionState.IDLE) {
                state.copy(
                    connectionState = if (state.isMicMuted) {
                        CallConnectionState.MUTED
                    } else {
                        CallConnectionState.LISTENING
                    },
                    echoPhase = if (state.talkingMode == TalkingMode.REPEAT_ECHO && !state.isMicMuted) {
                        TomEchoPhase.LISTENING
                    } else {
                        TomEchoPhase.IDLE
                    },
                    isAmmaSpeaking = false,
                    latestVideoFrame = null,
                    videoFlushSignal = state.videoFlushSignal + 1
                )
            } else state
        }
    }

    private fun handleSessionFailure(
        message: String,
        suggestLocalVoiceFallback: Boolean? = null
    ) {
        val classified = FreeTierQuotaHandler.classify(message)
        val shouldSuggestLocal = suggestLocalVoiceFallback ?: classified.suggestLocalVoiceFallback
        val alreadyLocal = _uiState.value.settings.voiceEngine == AmmaVoiceEngine.LOCAL_TAMIL_PIPER_TTS
        audioEngine.stopAll()
        tomEchoVadRecorder.reset()
        lipSyncController.resetToNeutral()
        _lipSyncFrame.value = lipSyncController.latestFrame
        latestPlaybackMetrics = AudioFrameMetrics()
        isAudioTrackPlaying = false
        isUserVoiceActive = false
        viewModelScope.launch { liveGateway.disconnect() }
        _uiState.update {
            it.copy(
                connectionState = CallConnectionState.ERROR,
                echoPhase = TomEchoPhase.IDLE,
                isAmmaSpeaking = false,
                isUserSpeaking = false,
                micLevel = 0f,
                isQuotaFallbackSuggested = shouldSuggestLocal && !alreadyLocal,
                errorMessage = classified.userMessage
            )
        }
    }

    private fun appendTranscriptDelta(
        speaker: TranscriptSpeaker,
        delta: String,
        forceNewEntry: Boolean = false
    ) {
        if (delta.isEmpty()) return
        _uiState.update { state ->
            val current = state.transcripts.toMutableList()
            val last = current.lastOrNull()
            if (!forceNewEntry && last != null && last.speaker == speaker && !last.isFinal) {
                val merged = mergeTranscriptChunks(last.text, delta)
                current[current.lastIndex] = last.copy(text = merged)
            } else {
                // Finalize previous speaker's entry before starting new speaker's turn
                if (last != null && !last.isFinal) {
                    current[current.lastIndex] = last.copy(isFinal = true)
                }
                current.add(
                    TranscriptEntry(
                        id = transcriptIdSeq.getAndIncrement(),
                        speaker = speaker,
                        text = delta.trimStart(),
                        isFinal = forceNewEntry
                    )
                )
            }
            val capped = if (current.size > 40) current.takeLast(40) else current
            state.copy(transcripts = capped)
        }
    }

    private fun finalizeOpenTranscripts() {
        _uiState.update { state ->
            if (state.transcripts.none { !it.isFinal }) return@update state
            state.copy(transcripts = state.transcripts.map { it.copy(isFinal = true) })
        }
    }

    private fun updateMicVisuals(rms: Float, isUserTalking: Boolean) {
        val now = elapsedTimeSec
        val spectrum = List(7) { idx ->
            val centerBias = 1f - kotlin.math.abs(idx - 3) * 0.16f
            val wave = 0.72f + 0.28f * sin(now * (7f + idx * 1.9f) + idx)
            (0.10f + rms * centerBias * wave * 0.92f).coerceIn(0.08f, 1f)
        }
        _uiState.update {
            it.copy(
                micLevel = rms,
                micSpectrum = spectrum,
                isUserSpeaking = isUserTalking
            )
        }
    }

    /**
     * 60 FPS biomechanical animation loop powering natural blinking, smiling, subtle head motion,
     * chest breathing, and real-time Tamil lip-sync synchronized to live audio output.
     */
    private fun startAvatarBiomechanicsLoop() {
        animationLoopJob?.cancel()
        animationLoopJob = viewModelScope.launch {
            var lastTickMs = System.currentTimeMillis()
            while (isActive) {
                val nowMs = System.currentTimeMillis()
                val dt = ((nowMs - lastTickMs) / 1000f).coerceIn(0.008f, 0.05f)
                lastTickMs = nowMs

                stepAvatarBiomechanics(dt)
                delay(16L) // ~60 FPS
            }
        }
    }

    /**
     * Deterministic single-step advancement of avatar biomechanics (internal for unit tests).
     */
    internal fun stepAvatarBiomechanics(dt: Float) {
        elapsedTimeSec += dt
        val ui = _uiState.value
        val expr = ui.settings.animationExpressiveness
        val userTalkingNow = !ui.isMicMuted && isUserVoiceActive
        val nowMs = System.currentTimeMillis()
        val nativeSpeechActive = liveGateway.managesNativeAudio &&
            ui.connectionState == CallConnectionState.SPEAKING &&
            nowMs < nativeSpeechActiveUntilMs
        if (liveGateway.managesNativeAudio &&
            ui.connectionState == CallConnectionState.SPEAKING &&
            nativeSpeechActiveUntilMs > 0L &&
            nowMs >= nativeSpeechActiveUntilMs
        ) {
            nativeSpeechActiveUntilMs = 0L
            _uiState.update { state ->
                if (state.connectionState == CallConnectionState.SPEAKING) {
                    state.copy(
                        connectionState = if (state.isMicMuted) {
                            CallConnectionState.MUTED
                        } else {
                            CallConnectionState.LISTENING
                        },
                        isAmmaSpeaking = false
                    )
                } else state
            }
        }
        val syntheticSpeechActive = nativeSpeechActive ||
            (isStartupWelcomeDirectSpeaking && ui.connectionState == CallConnectionState.IDLE)
        val syntheticSpeechEnergy = if (syntheticSpeechActive) {
            (0.46f + 0.24f * kotlin.math.abs(sin(elapsedTimeSec * 9.5f)) +
                0.10f * kotlin.math.abs(sin(elapsedTimeSec * 16.2f))).coerceIn(0.25f, 0.82f)
        } else 0f

        val aiPlaybackNow = isAudioTrackPlaying ||
            syntheticSpeechActive ||
            (ui.connectionState == CallConnectionState.SPEAKING && latestPlaybackMetrics.rmsNormalized > 0.03f)
        val effectivePlaybackAmplitude = when {
            isAudioTrackPlaying || latestPlaybackMetrics.rmsNormalized > 0.03f -> latestPlaybackMetrics.rmsNormalized
            syntheticSpeechActive -> syntheticSpeechEnergy
            else -> 0f
        }
        val listeningNow = ui.connectionState == CallConnectionState.LISTENING && !ui.isMicMuted

        // Step authoritative LipSyncController unless a live 3D Filament Choreographer frame just stepped it
        val drivenBy3DFilament = (nowMs - lastExternal3DLipSyncMs) < 120L
        val lipFrame = if (drivenBy3DFilament) {
            lipSyncController.latestFrame
        } else {
            lipSyncController.step(
                deltaSec = dt,
                expressiveness = expr,
                overrideAmplitude = if (aiPlaybackNow) effectivePlaybackAmplitude else 0f,
                overrideAiPlaybackActive = aiPlaybackNow,
                overrideUserSpeaking = userTalkingNow
            ).also { frame ->
                _lipSyncFrame.value = frame
            }
        }

        val speakingNow = lipFrame.speakingStatus == LipSyncSpeakingStatus.AI_SPEAKING &&
            lipFrame.isAiPlaybackActive &&
            lipFrame.audioLevel > 0.015f
        val activeEnergy = lipFrame.audioLevel

        // 1. Natural asymmetric eyelid blinking (65ms close, 20ms hold, 115ms open)
        val blinkValue = advanceBlinkCurve(dt, speakingNow)

        // 2. Loving Maternal Smile & Micro-Expression Emotion State
        val emotion = when {
            ui.connectionState == CallConnectionState.CONNECTING -> AvatarEmotion.THINKING
            speakingNow && activeEnergy > 0.35f -> AvatarEmotion.SPEAKING_JOYFUL
            speakingNow -> AvatarEmotion.SPEAKING_CARING
            listeningNow -> AvatarEmotion.ATTENTIVE_LISTENING
            else -> AvatarEmotion.WARM_IDLE
        }

        val targetBrow = when {
            speakingNow -> (0.14f + activeEnergy * 0.42f) * expr
            listeningNow && latestMicLevel > 0.18f -> (0.16f + latestMicLevel * 0.25f) * expr
            else -> 0.04f * (0.5f + 0.5f * sin(elapsedTimeSec * 0.55f))
        }.coerceIn(0f, 0.75f)
        smoothBrow += (targetBrow - smoothBrow) * 0.12f

        // 3. Organic Subtle Head Movements & Breathing Rhythm
        val breath = sin(elapsedTimeSec * 1.35f) // ~4.6s calm maternal breath cycle
        val idleTilt = sin(elapsedTimeSec * 0.52f) * 1.1f + sin(elapsedTimeSec * 1.13f) * 0.45f
        val idleYaw = sin(elapsedTimeSec * 0.38f + 0.9f) * 1.6f
        val idlePitch = sin(elapsedTimeSec * 0.64f) * 0.85f + breath * 0.35f

        val speakNod = if (speakingNow) {
            sin(elapsedTimeSec * 4.4f) * activeEnergy * 2.1f * expr
        } else 0f
        val listenTilt = if (listeningNow) {
            (1.4f + latestMicLevel * 1.8f) * expr
        } else 0f

        val lipRounding = maxOf(lipFrame.mouthFunnel, lipFrame.mouthPucker).coerceIn(0f, 0.95f)

        // 4. Talking Tom Interactive Touch & Quick-Action Reaction Layer
        val (updatedReaction, reactionBio) = talkingTomController.step(dt)
        if (updatedReaction != ui.activeReaction) {
            _uiState.update { it.copy(activeReaction = updatedReaction) }
        }

        // Only allow giggle jaw bounce when user is NOT speaking
        val combinedJaw = if (userTalkingNow) {
            0f
        } else {
            maxOf(lipFrame.jawOpen, reactionBio.extraJawBounce).coerceIn(0f, 0.96f)
        }
        val combinedBlink = maxOf(blinkValue, reactionBio.extraBlink).coerceIn(0f, 1f)

        _avatarAnimState.value = AvatarAnimationState(
            blinkLeft = combinedBlink,
            blinkRight = (combinedBlink * 0.98f).coerceIn(0f, 1f),
            smileIntensity = (lipFrame.mouthSmile + reactionBio.extraSmile).coerceIn(0f, 0.95f),
            mouthOpenness = combinedJaw,
            mouthWidth = lipFrame.mouthWidth.coerceIn(-0.9f, 0.9f),
            lipRounding = lipRounding,
            jawDrop = combinedJaw,
            headTiltDeg = (idleTilt + listenTilt) * expr + reactionBio.extraHeadRollDeg,
            headYawDeg = idleYaw * expr + reactionBio.extraHeadYawDeg,
            headPitchDeg = (idlePitch + speakNod) * expr + reactionBio.extraHeadPitchDeg,
            breathingPhase = breath,
            eyebrowLift = (smoothBrow + reactionBio.extraBrowLift).coerceIn(0f, 0.92f),
            speakingEnergy = if (aiPlaybackNow) effectivePlaybackAmplitude else 0f,
            listeningEnergy = if (listeningNow) latestMicLevel else 0f,
            blushIntensity = reactionBio.blushIntensity.coerceIn(0f, 1f),
            scaleBounce = reactionBio.scaleBounce.coerceIn(0.95f, 1.06f),
            emotion = emotion
        )
    }

    private fun advanceBlinkCurve(dt: Float, isSpeaking: Boolean): Float {
        if (blinkProgressSec >= 0f) {
            blinkProgressSec += dt
            val closeDur = 0.065f
            val holdDur = 0.025f
            val openDur = 0.115f
            val totalDur = closeDur + holdDur + openDur
            return when {
                blinkProgressSec < closeDur -> (blinkProgressSec / closeDur).coerceIn(0f, 1f)
                blinkProgressSec < closeDur + holdDur -> 1f
                blinkProgressSec < totalDur -> {
                    val t = (blinkProgressSec - closeDur - holdDur) / openDur
                    (1f - t * t).coerceIn(0f, 1f)
                }
                else -> {
                    blinkProgressSec = -1f
                    blinkCooldownSec = if (pendingDoubleBlink) {
                        pendingDoubleBlink = false
                        0.16f
                    } else {
                        val base = if (isSpeaking) 2.2f else 3.1f
                        base + Random.nextFloat() * 2.3f
                    }
                    0f
                }
            }
        } else {
            blinkCooldownSec -= dt
            if (blinkCooldownSec <= 0f) {
                blinkProgressSec = 0f
                pendingDoubleBlink = Random.nextFloat() < 0.18f
            }
            return 0f
        }
    }

    private fun loadPortraitBitmap(customPath: String?) {
        val ctx = appContext ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val bitmap = runCatching {
                if (!customPath.isNullOrBlank() && File(customPath).exists()) {
                    BitmapFactory.decodeFile(customPath)
                } else {
                    BitmapFactory.decodeResource(
                        ctx.resources,
                        R.drawable.img_amma_living_3d_portrait
                    )
                }
            }.getOrNull()

            if (bitmap != null) {
                _uiState.update { it.copy(portraitBitmap = bitmap) }
            }
        }
    }

    private fun decodeSampledBitmapFromUri(context: Application, uri: Uri, maxSide: Int): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val srcW = boundsOpts.outWidth
        val srcH = boundsOpts.outHeight
        if (srcW <= 0 || srcH <= 0) return null

        var sampleSize = 1
        while (maxOf(srcW, srcH) / sampleSize > maxSide * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val largest = maxOf(raw.width, raw.height)
        if (largest <= maxSide) return raw

        val scale = maxSide.toFloat() / largest.toFloat()
        val matrix = Matrix().apply { postScale(scale, scale) }
        val scaled = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (scaled !== raw) raw.recycle()
        return scaled
    }

    override fun onCleared() {
        super.onCleared()
        cancelStartupWelcome(stopAudioEngine = false)
        startupWelcomeSpeaker?.shutdown()
        animationLoopJob?.cancel()
        liveEventsJob?.cancel()
        activeCallJob?.cancel()
        updateCheckJob?.cancel()
        audioEngine.stopAll()
        viewModelScope.launch { liveGateway.disconnect() }
    }

    companion object {
        internal fun mergeTranscriptChunks(existing: String, delta: String): String {
            if (existing.isEmpty()) return delta.trimStart()
            if (delta.isEmpty()) return existing
            val needsSpace = !existing.endsWith(" ") &&
                !delta.startsWith(" ") &&
                !delta.startsWith(".") &&
                !delta.startsWith(",") &&
                !delta.startsWith("!") &&
                !delta.startsWith("?") &&
                !isTamilCombiningMark(delta.first()) &&
                existing.last().isLetterOrDigit() &&
                delta.first().isLetterOrDigit()
            return if (needsSpace && delta.length > 2 && existing.endsWith(".")) {
                "$existing $delta"
            } else {
                existing + delta
            }
        }

        private fun isTamilCombiningMark(ch: Char): Boolean {
            return ch in '\u0BBE'..'\u0BCD' || ch == '\u0BD7'
        }

        fun provideFactory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return AmmaViewModel(
                        appContext = application,
                        settingsStore = AmmaPreferencesRepository(application),
                        liveGateway = CompositeLiveConversationGateway(
                            localVoiceGateway = FreeTierLocalVoiceGateway(context = application)
                        ),
                        audioEngine = AndroidLiveAudioEngine(application)
                    ) as T
                }
            }
    }
}
