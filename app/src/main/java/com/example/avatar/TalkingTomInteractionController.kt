package com.example.avatar

import androidx.compose.runtime.Immutable
import com.example.data.FacialLandmarks
import java.io.ByteArrayOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Primary interaction style for Amma AI:
 * - [REPEAT_ECHO]: Classic Talking Tom-style listen-and-repeat voice mimic with fun pitch effects
 *   and instant tap/pet reactions on Amma's portrait.
 * - [LIVE_AI]: Real-time two-way Tamil & English mother conversation powered by Gemini Live API.
 */
enum class TalkingMode(
    val id: String,
    val label: String,
    val tamilLabel: String
) {
    REPEAT_ECHO("repeat_echo", "Talk & Repeat", "சொன்னதைத் திருப்பிச் சொல்"),
    LIVE_AI("live_ai", "AI Mother Chat", "அம்மா பேச்சு");
}

/**
 * Playful voice pitch presets for Talking Tom Repeat Mode.
 */
enum class VoicePitchPreset(
    val label: String,
    val badge: String,
    val pitchFactor: Float
) {
    SWEET("Sweet Tom", "1.2x", 1.22f),
    PLAYFUL("Playful High", "1.4x", 1.42f),
    NATURAL("Natural Voice", "1.0x", 1.00f),
    DEEP("Funny Deep", "0.8x", 0.82f);

    fun next(): VoicePitchPreset {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

/**
 * Lifecycle phase of the Talking Tom Listen-and-Repeat loop.
 */
enum class TomEchoPhase {
    IDLE,
    LISTENING,
    RECORDING,
    REPEATING
}

/**
 * Playful Talking Tom-style touch and quick-action reactions on Amma's avatar.
 */
enum class TouchReactionType(
    val tamilPhrase: String,
    val englishHint: String,
    val durationSec: Float
) {
    HEAD_PAT(
        tamilPhrase = "ஆசீர்வாதம் கண்ணா! நல்லா இரு!",
        englishHint = "Blessings dear! Be happy always!",
        durationSec = 2.4f
    ),
    CHEEK_PET(
        tamilPhrase = "ஹஹா! என் செல்லக் குட்டி!",
        englishHint = "Haha! My sweet little one!",
        durationSec = 2.3f
    ),
    NOSE_BOOP(
        tamilPhrase = "என்ன கண்ணா, குறும்பு பண்றியா?",
        englishHint = "Hey dear, being mischievous?",
        durationSec = 2.1f
    ),
    TICKLE(
        tamilPhrase = "அச்சச்சோ! கிச்சுகிச்சு மூட்டாதே!",
        englishHint = "Oh my! Don't tickle me!",
        durationSec = 2.5f
    ),
    HEART_LOVE(
        tamilPhrase = "என் தங்கம் நீ! உனக்கு என் அன்பு!",
        englishHint = "You are my gold! Lots of love!",
        durationSec = 2.5f
    ),
    FILTER_COFFEE(
        tamilPhrase = "சூடா ஃபில்டர் காபி! அருமையா இருக்கு!",
        englishHint = "Hot filter coffee! Tastes wonderful!",
        durationSec = 2.6f
    ),
    LAUGH(
        tamilPhrase = "ஹஹஹா! சிரிக்க வச்சிட்டியே கண்ணா!",
        englishHint = "Hahaha! You made me laugh dear!",
        durationSec = 2.5f
    )
}

/**
 * Active touch/button reaction currently playing on Amma's avatar.
 */
@Immutable
data class ActiveTouchReaction(
    val id: Long,
    val type: TouchReactionType,
    val originNormX: Float = 0.5f,
    val originNormY: Float = 0.32f,
    val progress: Float = 0f // 0f..1f
)

/**
 * Additive biomechanical offsets layered onto Amma's avatar during a Talking Tom touch reaction.
 */
@Immutable
data class ReactionBiomechanics(
    val extraHeadPitchDeg: Float = 0f,
    val extraHeadYawDeg: Float = 0f,
    val extraHeadRollDeg: Float = 0f,
    val extraSmile: Float = 0f,
    val extraBrowLift: Float = 0f,
    val extraJawBounce: Float = 0f,
    val extraBlink: Float = 0f,
    val blushIntensity: Float = 0f,
    val scaleBounce: Float = 1f
)

/**
 * Controller managing Talking Tom-style interactive touch zones, playful biomechanical reactions,
 * and automatic voice-activity phrase capture for Listen-and-Repeat mode.
 */
class TalkingTomInteractionController {

    private var reactionSeq = 0L
    private var currentReaction: ActiveTouchReaction? = null
    private var reactionElapsedSec = 0f

    val activeReaction: ActiveTouchReaction?
        get() = currentReaction

    /**
     * Maps a normalized tap point ([normX], [normY] in 0f..1f on the portrait bitmap) to a
     * natural Talking Tom interactive body/face zone using Amma's calibrated [FacialLandmarks].
     */
    fun hitTestPortraitZone(
        normX: Float,
        normY: Float,
        landmarks: FacialLandmarks
    ): TouchReactionType {
        val x = normX.coerceIn(0f, 1f)
        val y = normY.coerceIn(0f, 1f)

        val eyeY = landmarks.eyeCenterY
        val mouthY = landmarks.mouthCenterY
        val faceX = landmarks.faceCenterX
        val eyeSpan = landmarks.eyeDistance.coerceIn(0.08f, 0.35f)
        val noseY = eyeY + (mouthY - eyeY) * 0.52f

        // 1. Forehead / top of head -> Warm maternal blessing pat
        if (y < eyeY - eyeSpan * 0.25f) {
            return TouchReactionType.HEAD_PAT
        }

        // 2. Nose / eyes center boop -> Cute playful double-blink
        val distToNose = hypot((x - faceX).toDouble(), (y - noseY).toDouble()).toFloat()
        if (distToNose < eyeSpan * 0.48f) {
            return TouchReactionType.NOSE_BOOP
        }

        // 3. Left or right cheek zone -> Affectionate rosy-cheek pet
        val cheekY = eyeY + (mouthY - eyeY) * 0.72f
        val leftCheekDist = hypot((x - (landmarks.leftEyeX - eyeSpan * 0.12f)).toDouble(), (y - cheekY).toDouble()).toFloat()
        val rightCheekDist = hypot((x - (landmarks.rightEyeX + eyeSpan * 0.12f)).toDouble(), (y - cheekY).toDouble()).toFloat()
        if (leftCheekDist < eyeSpan * 0.72f || rightCheekDist < eyeSpan * 0.72f) {
            return TouchReactionType.CHEEK_PET
        }

        // 4. Chin / neck / shoulders / lower torso -> Playful tickle giggle!
        if (y >= mouthY - 0.02f) {
            return TouchReactionType.TICKLE
        }

        return TouchReactionType.CHEEK_PET
    }

    /**
     * Triggers an interactive touch or quick-action reaction at ([originNormX], [originNormY]).
     */
    fun triggerReaction(
        type: TouchReactionType,
        originNormX: Float = 0.5f,
        originNormY: Float = 0.26f
    ): ActiveTouchReaction {
        reactionSeq += 1L
        reactionElapsedSec = 0f
        val next = ActiveTouchReaction(
            id = reactionSeq,
            type = type,
            originNormX = originNormX.coerceIn(0.08f, 0.92f),
            originNormY = originNormY.coerceIn(0.10f, 0.86f),
            progress = 0f
        )
        currentReaction = next
        return next
    }

    fun clearReaction() {
        currentReaction = null
        reactionElapsedSec = 0f
    }

    /**
     * Advances the active reaction by [deltaSec] and returns smooth additive biomechanics
     * (head bounce, cheek blush, giggle jaw, surprised blink, squash-and-stretch scale).
     */
    fun step(deltaSec: Float): Pair<ActiveTouchReaction?, ReactionBiomechanics> {
        val active = currentReaction ?: return null to ReactionBiomechanics()
        val dt = deltaSec.coerceIn(0.004f, 0.05f)
        reactionElapsedSec += dt

        val duration = active.type.durationSec.coerceAtLeast(0.5f)
        val p = (reactionElapsedSec / duration).coerceIn(0f, 1f)
        if (p >= 1f) {
            currentReaction = null
            return null to ReactionBiomechanics()
        }

        val updated = active.copy(progress = p)
        currentReaction = updated

        // Smooth attack (0..0.14) and gentle tail decay (0.14..1.0)
        val env = if (p < 0.14f) {
            p / 0.14f
        } else {
            val tail = (p - 0.14f) / 0.86f
            (1f - tail) * (1f - tail * 0.35f)
        }.coerceIn(0f, 1f)

        val pi = PI.toFloat()
        val biomech = when (active.type) {
            TouchReactionType.HEAD_PAT -> ReactionBiomechanics(
                extraHeadPitchDeg = sin(p * pi * 2.5f) * 6.5f * env,
                extraHeadRollDeg = sin(p * pi * 1.5f) * 3.0f * env,
                extraSmile = 0.34f * env,
                extraBrowLift = 0.24f * env,
                extraBlink = if (p < 0.18f) sin((p / 0.18f) * pi) * 0.95f else 0f,
                blushIntensity = 0.35f * env,
                scaleBounce = 1f + sin(p * pi * 3f) * 0.018f * env
            )

            TouchReactionType.CHEEK_PET -> ReactionBiomechanics(
                extraHeadYawDeg = (if (active.originNormX < 0.5f) -6.0f else 6.0f) * env,
                extraHeadRollDeg = (if (active.originNormX < 0.5f) -5.5f else 5.5f) * env,
                extraSmile = 0.42f * env,
                extraBrowLift = 0.18f * env,
                extraJawBounce = abs(sin(p * pi * 4f)) * 0.22f * env,
                blushIntensity = 0.78f * env,
                scaleBounce = 1f + sin(p * pi * 2f) * 0.022f * env
            )

            TouchReactionType.NOSE_BOOP -> ReactionBiomechanics(
                extraHeadPitchDeg = -5.5f * env + sin(p * pi * 3f) * 2.5f * env,
                extraHeadYawDeg = sin(p * pi * 4f) * 4.5f * env,
                extraSmile = 0.26f * env,
                extraBrowLift = 0.45f * env,
                extraBlink = if (p < 0.35f) abs(sin(p * pi * 6f)) * 0.95f else 0f,
                blushIntensity = 0.42f * env,
                scaleBounce = 1f - sin(p * pi) * 0.024f * env
            )

            TouchReactionType.TICKLE,
            TouchReactionType.LAUGH -> ReactionBiomechanics(
                extraHeadPitchDeg = sin(p * pi * 7f) * 4.2f * env,
                extraHeadYawDeg = sin(p * pi * 5f) * 5.8f * env,
                extraHeadRollDeg = sin(p * pi * 6f) * 5.2f * env,
                extraSmile = 0.52f * env,
                extraBrowLift = 0.32f * env,
                // Rhythmic "ha-ha-ha" jaw bounce synced to laugh cadence
                extraJawBounce = (0.15f + 0.42f * abs(sin(p * pi * 7f))) * env,
                blushIntensity = 0.65f * env,
                scaleBounce = 1f + abs(sin(p * pi * 6f)) * 0.026f * env
            )

            TouchReactionType.HEART_LOVE -> ReactionBiomechanics(
                extraHeadPitchDeg = sin(p * pi * 2f) * 5.0f * env,
                extraHeadRollDeg = 5.5f * sin(p * pi) * env,
                extraSmile = 0.48f * env,
                extraBrowLift = 0.22f * env,
                blushIntensity = 0.82f * env,
                scaleBounce = 1f + sin(p * pi * 2f) * 0.025f * env
            )

            TouchReactionType.FILTER_COFFEE -> ReactionBiomechanics(
                extraHeadPitchDeg = (4.0f * sin(p * pi * 2f)) * env,
                extraHeadRollDeg = 3.2f * sin(p * pi) * env,
                extraSmile = 0.40f * env,
                extraBrowLift = 0.28f * env,
                extraJawBounce = abs(sin(p * pi * 3f)) * 0.24f * env,
                blushIntensity = 0.45f * env,
                scaleBounce = 1f + sin(p * pi * 2f) * 0.018f * env
            )
        }

        return updated to biomech
    }
}

/**
 * Voice-Activity-Detection (VAD) phrase recorder for Talking Tom Listen-and-Repeat mode.
 *
 * Accumulates 16kHz PCM16 microphone chunks while the user speaks, detects when the user pauses
 * for [silenceHoldMs], and returns the completed PCM buffer so Amma can immediately repeat it back
 * in a playful pitch-shifted voice with synchronized lip movement.
 */
class TomEchoVadRecorder(
    private val speechStartThreshold: Float = 0.065f,
    private val silenceHoldMs: Long = 640L,
    private val minSpeechDurationMs: Long = 220L,
    private val maxPhraseDurationMs: Long = 8_000L
) {
    private val buffer = ByteArrayOutputStream(64 * 1024)
    private var recording = false
    private var speechDurationMs = 0L
    private var trailingSilenceMs = 0L

    val isRecordingPhrase: Boolean
        get() = recording

    /**
     * Feeds a 16kHz PCM16 microphone chunk with its analyzed [metrics].
     * Returns the finished phrase [ByteArray] the moment the user stops speaking (or hits max length),
     * or `null` while still waiting or recording.
     */
    fun onMicChunk(
        pcm16Bytes: ByteArray,
        metrics: AudioFrameMetrics,
        chunkDurationMs: Long = 40L
    ): ByteArray? {
        if (pcm16Bytes.isEmpty()) return null
        val isVoiced = metrics.isVoiceActive || metrics.rmsNormalized >= speechStartThreshold

        if (!recording) {
            if (isVoiced) {
                buffer.reset()
                recording = true
                speechDurationMs = chunkDurationMs
                trailingSilenceMs = 0L
                buffer.write(pcm16Bytes)
            }
            return null
        }

        buffer.write(pcm16Bytes)
        if (isVoiced) {
            speechDurationMs += chunkDurationMs
            trailingSilenceMs = 0L
        } else {
            trailingSilenceMs += chunkDurationMs
        }

        val totalCapturedMs = speechDurationMs + trailingSilenceMs
        val reachedPause = trailingSilenceMs >= silenceHoldMs
        val reachedMax = totalCapturedMs >= maxPhraseDurationMs

        if (reachedPause || reachedMax) {
            val validPhrase = speechDurationMs >= minSpeechDurationMs
            val result = if (validPhrase) buffer.toByteArray() else null
            reset()
            return result
        }
        return null
    }

    fun reset() {
        buffer.reset()
        recording = false
        speechDurationMs = 0L
        trailingSilenceMs = 0L
    }
}
