package com.example.avatar

import androidx.compose.runtime.Immutable
import com.example.data.VisemeShape
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

/**
 * Current synchronization source powering [LipSyncController].
 * Explicitly distinguishes amplitude/heuristic animation from timed viseme keyframes —
 * never claiming phoneme-perfect alignment unless timed viseme cues are supplied.
 */
enum class LipSyncMode(val label: String) {
    AUDIO_AMPLITUDE_AND_HEURISTIC("Amplitude + Tamil Heuristic"),
    TIMED_VISEME_CUES("Timed Viseme Cues")
}

/**
 * High-level speaking state reported to the avatar and debug telemetry panel.
 */
enum class LipSyncSpeakingStatus(val label: String) {
    NEUTRAL_IDLE("Neutral / Idle"),
    AI_SPEAKING("AI Speaking"),
    USER_SPEAKING_LOCKED("User Speaking (Mouth Locked)")
}

/**
 * Optional timestamped viseme keyframe synchronized to AI audio playback clock ([startMs]..[endMs]).
 */
@Immutable
data class TimedVisemeCue(
    val channel: AvatarBlendshapeChannel,
    val startMs: Long,
    val endMs: Long,
    val intensity: Float = 1.0f
)

/**
 * Real-time output frame from [LipSyncController] consumed by 3D Filament blendshapes,
 * skeletal jaw fallback, 2D portrait mesh, and the debug telemetry panel.
 */
@Immutable
data class LipSyncFrame(
    val audioLevel: Float = 0f,
    val jawOpen: Float = 0f,
    val mouthClose: Float = 0f,
    val mouthFunnel: Float = 0f,
    val mouthPucker: Float = 0f,
    val mouthWidth: Float = 0f,
    val mouthSmile: Float = 0f,
    val cheekSquint: Float = 0f,
    val speakingStatus: LipSyncSpeakingStatus = LipSyncSpeakingStatus.NEUTRAL_IDLE,
    val activeViseme: AvatarBlendshapeChannel? = null,
    val syncMode: LipSyncMode = LipSyncMode.AUDIO_AMPLITUDE_AND_HEURISTIC,
    val isAiPlaybackActive: Boolean = false,
    val isUserSpeaking: Boolean = false,
    val playbackClockMs: Long = 0L
)

/**
 * Thread-safe, zero-allocation-hot-path Tamil lip synchronization controller for Amma AI.
 *
 * Capabilities:
 *  - Receives real-time AI audio playback state and analyzes raw PCM-16 amplitude or [AudioFrameMetrics].
 *  - Smooths jaw opening and closing via critically damped asymmetric attack/release filtering
 *    for natural speech motion without frame jitter.
 *  - Supports explicit [TimedVisemeCue] facial viseme keyframes synchronized to playback time when
 *    timing data is available, and falls back honestly to live audio amplitude + Tamil script heuristic
 *    visemes when streaming untimed Gemini Live PCM audio.
 *  - Animates mouth opening, closing, lip rounding/press, and warm maternal smiling.
 *  - Strictly blocks mouth speech animation while the user is speaking ([isUserSpeaking] == true)
 *    or when AI playback is inactive.
 *  - Smoothly returns the character to a calm neutral expression once AI speech finishes.
 */
class LipSyncController(
    private val visemeEngine: TamilVisemeEngine = TamilVisemeEngine()
) {
    companion object {
        private const val NOISE_FLOOR = 0.025f
        private const val NEUTRAL_SNAP_EPSILON = 0.008f
        private const val NEUTRAL_SMILE_REST = 0.20f
        private const val SPEAKING_SMILE_TARGET = 0.36f
        private const val LISTENING_SMILE_TARGET = 0.28f

        private val VISEME_CHANNELS: Array<AvatarBlendshapeChannel> = arrayOf(
            AvatarBlendshapeChannel.VISEME_AA,
            AvatarBlendshapeChannel.VISEME_EE,
            AvatarBlendshapeChannel.VISEME_II,
            AvatarBlendshapeChannel.VISEME_OO,
            AvatarBlendshapeChannel.VISEME_UU,
            AvatarBlendshapeChannel.VISEME_PP,
            AvatarBlendshapeChannel.VISEME_FF,
            AvatarBlendshapeChannel.VISEME_TH,
            AvatarBlendshapeChannel.VISEME_SS,
            AvatarBlendshapeChannel.VISEME_SIL
        )
    }

    // Lock-free atomic-like handoff from AudioTrack / AudioRecord IO threads to 60 FPS UI/render thread
    @Volatile
    private var aiPlaybackActive: Boolean = false

    @Volatile
    private var userSpeaking: Boolean = false

    @Volatile
    private var latestRawAmplitude: Float = 0f

    @Volatile
    private var latestZeroCrossingRate: Float = 0.25f

    @Volatile
    private var playbackClockMs: Long = 0L

    // Timed viseme timeline (used when explicit phoneme/viseme timing information is provided)
    private val timedCues = CopyOnWriteArrayList<TimedVisemeCue>()

    // Pre-allocated smoothing state (avoids per-frame heap allocations on Android)
    private var smoothAmplitude: Float = 0f
    private var smoothJawOpen: Float = 0f
    private var jawVelocity: Float = 0f
    private var smoothMouthClose: Float = 0f
    private var smoothMouthFunnel: Float = 0f
    private var smoothMouthPucker: Float = 0f
    private var smoothMouthWidth: Float = 0f
    private var smoothSmile: Float = NEUTRAL_SMILE_REST
    private var elapsedSec: Float = 0f

    // Pre-allocated array indexed parallel to VISEME_CHANNELS for zero-GC updates
    private val smoothVisemeWeights = FloatArray(VISEME_CHANNELS.size)
    private val targetVisemeWeights = FloatArray(VISEME_CHANNELS.size)

    @Volatile
    var latestFrame: LipSyncFrame = LipSyncFrame(mouthSmile = NEUTRAL_SMILE_REST)
        private set

    /**
     * Updates the real-time AI audio playback state directly from the `AudioTrack` output loop.
     */
    fun updateAudioPlaybackState(
        isPlaying: Boolean,
        metrics: AudioFrameMetrics,
        playbackDurationAdvanceMs: Long = 0L
    ) {
        aiPlaybackActive = isPlaying
        if (isPlaying) {
            latestRawAmplitude = metrics.rmsNormalized.coerceIn(0f, 1f)
            latestZeroCrossingRate = metrics.zeroCrossingRate.coerceIn(0f, 1f)
            if (playbackDurationAdvanceMs > 0L) {
                playbackClockMs += playbackDurationAdvanceMs
            }
        } else {
            latestRawAmplitude = 0f
            latestZeroCrossingRate = 0f
        }
    }

    /**
     * Convenience entry point that analyzes a raw 16-bit mono PCM playback buffer in real time
     * and updates AI playback amplitude and playback clock simultaneously.
     */
    fun ingestAiPlaybackPcm(
        pcm16Bytes: ByteArray,
        length: Int = pcm16Bytes.size,
        sampleRateHz: Int = 24_000,
        isPlaying: Boolean = true
    ): AudioFrameMetrics {
        if (!isPlaying || length <= 0 || pcm16Bytes.isEmpty()) {
            updateAudioPlaybackState(isPlaying = false, metrics = AudioFrameMetrics())
            return AudioFrameMetrics()
        }
        val metrics = AudioEnergyAnalyzer.analyzePcm16(
            pcmBytes = pcm16Bytes,
            length = length,
            gainMultiplier = 1.15f
        )
        val samples = (length.coerceAtMost(pcm16Bytes.size)) / 2
        val durationMs = if (sampleRateHz > 0) (samples * 1000L) / sampleRateHz else 0L
        updateAudioPlaybackState(
            isPlaying = true,
            metrics = metrics,
            playbackDurationAdvanceMs = durationMs
        )
        return metrics
    }

    /**
     * Reports whether the user is currently speaking into the microphone.
     * When `true`, mouth speech animation is strictly prevented so the avatar never mimics user speech.
     */
    fun updateUserSpeechState(isSpeaking: Boolean) {
        userSpeaking = isSpeaking
    }

    /**
     * Enqueues live Tamil or English transcript deltas to gently shape vowel/bilabial mouth cues
     * when explicit viseme timestamps are unavailable.
     */
    fun enqueueTamilTranscriptDelta(deltaText: String) {
        visemeEngine.enqueueTranscriptDelta(deltaText)
    }

    /**
     * Supplies explicit timed viseme cues synchronized against [playbackClockMs].
     * While cues cover the current playback window, [LipSyncMode.TIMED_VISEME_CUES] is active.
     */
    fun setTimedVisemeCues(cues: List<TimedVisemeCue>, resetClock: Boolean = true) {
        timedCues.clear()
        timedCues.addAll(cues)
        if (resetClock) {
            playbackClockMs = 0L
        }
    }

    fun clearTimedVisemeCues() {
        timedCues.clear()
    }

    /**
     * Immediately halts speech cues (e.g. on barge-in interruption or end-of-call) so the mouth
     * smoothly returns to a neutral closed expression.
     */
    fun onPlaybackStoppedOrInterrupted() {
        aiPlaybackActive = false
        latestRawAmplitude = 0f
        latestZeroCrossingRate = 0f
        playbackClockMs = 0L
        timedCues.clear()
        visemeEngine.reset()
    }

    fun resetToNeutral() {
        onPlaybackStoppedOrInterrupted()
        userSpeaking = false
        smoothAmplitude = 0f
        smoothJawOpen = 0f
        jawVelocity = 0f
        smoothMouthClose = 0f
        smoothMouthFunnel = 0f
        smoothMouthPucker = 0f
        smoothMouthWidth = 0f
        smoothSmile = NEUTRAL_SMILE_REST
        smoothVisemeWeights.fill(0f)
        targetVisemeWeights.fill(0f)
        latestFrame = LipSyncFrame(mouthSmile = NEUTRAL_SMILE_REST)
    }

    /**
     * Advances the lip-sync simulation by [deltaSec] seconds (typically 1/60s from Filament `onFrame`
     * or the ViewModel animation ticker). Optimized to avoid per-frame collection allocations.
     */
    fun step(
        deltaSec: Float,
        expressiveness: Float = 0.85f,
        overrideAmplitude: Float? = null,
        overrideAiPlaybackActive: Boolean? = null,
        overrideUserSpeaking: Boolean? = null
    ): LipSyncFrame {
        val dt = deltaSec.coerceIn(0.004f, 0.05f)
        val expr = expressiveness.coerceIn(0.35f, 1.3f)
        elapsedSec += dt

        val isAiActive = overrideAiPlaybackActive ?: aiPlaybackActive
        val isUserTalking = overrideUserSpeaking ?: userSpeaking
        val rawAmp = (overrideAmplitude ?: latestRawAmplitude).coerceIn(0f, 1f)

        // Prevent mouth speech animation during user speech or whenever AI audio is not playing
        val allowMouthSpeech = isAiActive && !isUserTalking
        val gatedAmplitude = if (allowMouthSpeech && rawAmp > NOISE_FLOOR) {
            ((rawAmp - NOISE_FLOOR) / (1f - NOISE_FLOOR)).coerceIn(0f, 1f)
        } else {
            0f
        }

        // Smooth audio envelope (fast attack for crisp syllables, gentle decay for natural closure)
        val ampAlpha = if (gatedAmplitude > smoothAmplitude) {
            1f - exp(-dt * 34f)
        } else {
            1f - exp(-dt * 15f)
        }
        smoothAmplitude += (gatedAmplitude - smoothAmplitude) * ampAlpha
        if (!allowMouthSpeech && smoothAmplitude < NEUTRAL_SNAP_EPSILON) {
            smoothAmplitude = 0f
        }

        val isSpeechVoiced = allowMouthSpeech && smoothAmplitude > 0.015f

        // Advance playback clock smoothly between audio slices if timed cues exist
        if (allowMouthSpeech && timedCues.isNotEmpty()) {
            playbackClockMs += (dt * 1000f).toLong()
        }

        // Reset target viseme scratch buffer (zero allocation)
        targetVisemeWeights.fill(0f)

        // Check for active timed viseme cue at current playbackClockMs
        var timedCueMatched: TimedVisemeCue? = null
        if (allowMouthSpeech && timedCues.isNotEmpty()) {
            val nowMs = playbackClockMs
            for (i in 0 until timedCues.size) {
                val cue = timedCues[i]
                if (nowMs in cue.startMs..cue.endMs) {
                    timedCueMatched = cue
                    break
                }
            }
        }

        val activeMode: LipSyncMode
        var targetJaw: Float
        var targetClose: Float
        var targetFunnel: Float
        var targetPucker: Float
        var targetWidth: Float

        if (timedCueMatched != null) {
            activeMode = LipSyncMode.TIMED_VISEME_CUES
            val cueWeight = (timedCueMatched.intensity * smoothAmplitude.coerceAtLeast(0.35f)).coerceIn(0f, 1f)
            val idx = indexOfViseme(timedCueMatched.channel)
            if (idx >= 0) {
                targetVisemeWeights[idx] = cueWeight
            }
            targetJaw = jawWeightForViseme(timedCueMatched.channel, cueWeight, expr)
            targetClose = if (timedCueMatched.channel == AvatarBlendshapeChannel.VISEME_PP ||
                timedCueMatched.channel == AvatarBlendshapeChannel.VISEME_SIL
            ) cueWeight * 0.85f else 0f
            targetFunnel = if (timedCueMatched.channel == AvatarBlendshapeChannel.VISEME_OO) cueWeight * 0.72f else 0f
            targetPucker = if (timedCueMatched.channel == AvatarBlendshapeChannel.VISEME_UU) cueWeight * 0.78f else 0f
            targetWidth = when (timedCueMatched.channel) {
                AvatarBlendshapeChannel.VISEME_EE,
                AvatarBlendshapeChannel.VISEME_II -> cueWeight * 0.65f
                AvatarBlendshapeChannel.VISEME_OO,
                AvatarBlendshapeChannel.VISEME_UU -> -cueWeight * 0.45f
                else -> 0f
            }
        } else if (isSpeechVoiced) {
            activeMode = LipSyncMode.AUDIO_AMPLITUDE_AND_HEURISTIC
            val metrics = AudioFrameMetrics(
                rmsNormalized = smoothAmplitude,
                zeroCrossingRate = latestZeroCrossingRate,
                peakNormalized = rawAmp,
                isVoiceActive = true
            )
            val shape: VisemeShape = visemeEngine.computeBlendedViseme(
                deltaSec = dt,
                audioMetrics = metrics,
                isSpeaking = true,
                expressiveness = expr
            )
            targetJaw = ((smoothAmplitude * 0.78f + shape.jawDrop * 0.42f) * expr).coerceIn(0f, 0.92f)
            targetClose = (shape.lipPress * (1f - smoothAmplitude * 0.35f)).coerceIn(0f, 0.85f)
            targetFunnel = (shape.rounding * 0.65f * smoothAmplitude.coerceAtLeast(0.30f)).coerceIn(0f, 0.80f)
            targetPucker = (shape.rounding * 0.55f * (1f - shape.openness * 0.40f)).coerceIn(0f, 0.75f)
            targetWidth = shape.width.coerceIn(-0.85f, 0.85f)
            fillHeuristicVisemeTargets(shape, smoothAmplitude)
        } else {
            activeMode = if (timedCues.isNotEmpty()) {
                LipSyncMode.TIMED_VISEME_CUES
            } else {
                LipSyncMode.AUDIO_AMPLITUDE_AND_HEURISTIC
            }
            targetJaw = 0f
            targetClose = 0f
            targetFunnel = 0f
            targetPucker = 0f
            targetWidth = 0f
        }

        // Smooth jaw movement with critically damped spring-damper (zero overshoot, natural inertia)
        val springFrequency = when {
            !allowMouthSpeech -> 22f   // crisp smooth return to neutral when speech stops or user talks
            targetJaw > smoothJawOpen -> 30f // responsive jaw opening on syllable peaks
            else -> 17f               // natural soft jaw closing between syllables
        }
        val f = 1f + 2f * dt * springFrequency
        val oo = springFrequency * springFrequency
        val hoo = dt * oo
        val hhoo = dt * hoo
        val detInv = 1f / (f + hhoo)
        val detX = f * smoothJawOpen + dt * jawVelocity + hhoo * targetJaw
        val detV = jawVelocity + hoo * (targetJaw - smoothJawOpen)
        smoothJawOpen = (detX * detInv).coerceIn(0f, 1f)
        jawVelocity = detV * detInv

        if (!allowMouthSpeech && smoothJawOpen < NEUTRAL_SNAP_EPSILON && abs(jawVelocity) < 0.08f) {
            smoothJawOpen = 0f
            jawVelocity = 0f
        }

        // Smooth secondary lip & viseme channels
        val lipAlpha = if (allowMouthSpeech) {
            1f - exp(-dt * 20f)
        } else {
            1f - exp(-dt * 18f)
        }
        smoothMouthClose += (targetClose - smoothMouthClose) * lipAlpha
        smoothMouthFunnel += (targetFunnel - smoothMouthFunnel) * lipAlpha
        smoothMouthPucker += (targetPucker - smoothMouthPucker) * lipAlpha
        smoothMouthWidth += (targetWidth - smoothMouthWidth) * lipAlpha

        if (!allowMouthSpeech) {
            if (smoothMouthClose < NEUTRAL_SNAP_EPSILON) smoothMouthClose = 0f
            if (smoothMouthFunnel < NEUTRAL_SNAP_EPSILON) smoothMouthFunnel = 0f
            if (smoothMouthPucker < NEUTRAL_SNAP_EPSILON) smoothMouthPucker = 0f
            if (abs(smoothMouthWidth) < NEUTRAL_SNAP_EPSILON) smoothMouthWidth = 0f
        }

        var dominantIdx = -1
        var dominantVal = 0.06f
        for (i in VISEME_CHANNELS.indices) {
            var next = smoothVisemeWeights[i] + (targetVisemeWeights[i] - smoothVisemeWeights[i]) * lipAlpha
            if (!allowMouthSpeech && next < NEUTRAL_SNAP_EPSILON) next = 0f
            next = next.coerceIn(0f, 1f)
            smoothVisemeWeights[i] = next
            if (next > dominantVal) {
                dominantVal = next
                dominantIdx = i
            }
        }

        // Warm maternal smiling: gently brightens during AI speech/listening, returns smoothly to calm neutral rest
        val targetSmile = when {
            isSpeechVoiced -> (SPEAKING_SMILE_TARGET + smoothAmplitude * 0.16f) * expr
            isUserTalking -> LISTENING_SMILE_TARGET * expr
            else -> NEUTRAL_SMILE_REST + 0.02f * sin(elapsedSec * 0.6f)
        }.coerceIn(0.10f, 0.62f)
        val smileAlpha = 1f - exp(-dt * 4.5f)
        smoothSmile += (targetSmile - smoothSmile) * smileAlpha

        val status = when {
            isUserTalking -> LipSyncSpeakingStatus.USER_SPEAKING_LOCKED
            allowMouthSpeech && (isSpeechVoiced || smoothJawOpen > 0.015f) -> LipSyncSpeakingStatus.AI_SPEAKING
            else -> LipSyncSpeakingStatus.NEUTRAL_IDLE
        }

        val frame = LipSyncFrame(
            audioLevel = smoothAmplitude.coerceIn(0f, 1f),
            jawOpen = smoothJawOpen.coerceIn(0f, 1f),
            mouthClose = smoothMouthClose.coerceIn(0f, 1f),
            mouthFunnel = smoothMouthFunnel.coerceIn(0f, 1f),
            mouthPucker = smoothMouthPucker.coerceIn(0f, 1f),
            mouthWidth = smoothMouthWidth.coerceIn(-1f, 1f),
            mouthSmile = smoothSmile.coerceIn(0f, 1f),
            cheekSquint = (smoothSmile * 0.56f).coerceIn(0f, 0.50f),
            speakingStatus = status,
            activeViseme = if (dominantIdx >= 0) VISEME_CHANNELS[dominantIdx] else null,
            syncMode = activeMode,
            isAiPlaybackActive = isAiActive,
            isUserSpeaking = isUserTalking,
            playbackClockMs = playbackClockMs
        )
        latestFrame = frame
        return frame
    }

    /**
     * Zero-allocation read of a specific viseme blendshape weight from the current frame.
     */
    fun getVisemeWeight(channel: AvatarBlendshapeChannel): Float {
        val idx = indexOfViseme(channel)
        return if (idx >= 0) smoothVisemeWeights[idx] else 0f
    }

    /**
     * Copies current viseme weights into a map snapshot (used when constructing [Avatar3DPose]).
     */
    fun copyVisemeWeightsTo(destination: MutableMap<AvatarBlendshapeChannel, Float>) {
        for (i in VISEME_CHANNELS.indices) {
            destination[VISEME_CHANNELS[i]] = smoothVisemeWeights[i]
        }
    }

    private fun fillHeuristicVisemeTargets(shape: VisemeShape, amplitude: Float) {
        val energy = amplitude.coerceIn(0.18f, 1f)
        targetVisemeWeights[0] = (shape.openness * (1f - shape.rounding * 0.6f) * energy).coerceIn(0f, 1f) // AA
        targetVisemeWeights[1] = (shape.width.coerceAtLeast(0f) * shape.openness * 1.15f * energy).coerceIn(0f, 1f) // EE
        targetVisemeWeights[2] = (shape.width.coerceAtLeast(0f) * (1f - shape.openness * 0.55f) * energy).coerceIn(0f, 1f) // II
        targetVisemeWeights[3] = (shape.rounding * shape.openness * 1.25f * energy).coerceIn(0f, 1f) // OO
        targetVisemeWeights[4] = (shape.rounding * (1f - shape.openness * 0.5f) * energy).coerceIn(0f, 1f) // UU
        targetVisemeWeights[5] = (shape.lipPress * energy).coerceIn(0f, 1f) // PP
        targetVisemeWeights[6] = (shape.lipPress * 0.45f * (1f - shape.openness) * energy).coerceIn(0f, 0.8f) // FF
        targetVisemeWeights[7] = ((1f - abs(shape.width)) * shape.openness * 0.35f * energy).coerceIn(0f, 0.6f) // TH
        targetVisemeWeights[8] = (shape.width.coerceAtLeast(0f) * 0.42f * (1f - shape.jawDrop * 0.6f) * energy).coerceIn(0f, 0.7f) // SS
        targetVisemeWeights[9] = 0f // SIL
    }

    private fun jawWeightForViseme(
        channel: AvatarBlendshapeChannel,
        cueWeight: Float,
        expressiveness: Float
    ): Float {
        val factor = when (channel) {
            AvatarBlendshapeChannel.VISEME_AA -> 0.88f
            AvatarBlendshapeChannel.VISEME_OO -> 0.66f
            AvatarBlendshapeChannel.VISEME_EE -> 0.54f
            AvatarBlendshapeChannel.VISEME_TH -> 0.42f
            AvatarBlendshapeChannel.VISEME_II,
            AvatarBlendshapeChannel.VISEME_UU -> 0.30f
            AvatarBlendshapeChannel.VISEME_SS,
            AvatarBlendshapeChannel.VISEME_FF -> 0.22f
            AvatarBlendshapeChannel.VISEME_PP,
            AvatarBlendshapeChannel.VISEME_SIL -> 0.04f
            else -> 0.50f
        }
        return (cueWeight * factor * expressiveness).coerceIn(0f, 0.92f)
    }

    private fun indexOfViseme(channel: AvatarBlendshapeChannel): Int {
        for (i in VISEME_CHANNELS.indices) {
            if (VISEME_CHANNELS[i] == channel) return i
        }
        return -1
    }
}
