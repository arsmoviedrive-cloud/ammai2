package com.example.avatar

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * Per-frame acoustic features extracted from 16-bit PCM mono audio.
 */
data class AudioFrameMetrics(
    val rmsNormalized: Float = 0f,
    val zeroCrossingRate: Float = 0f,
    val peakNormalized: Float = 0f,
    val isVoiceActive: Boolean = false
)

/**
 * Zero-allocation PCM-16 audio analyzer for driving real-time microphone indicators
 * and millisecond-accurate avatar lip & jaw synchronization.
 */
object AudioEnergyAnalyzer {

    private const val MAX_PCM_16 = 32768.0
    private const val VOICE_ACTIVITY_THRESHOLD = 0.065f

    /**
     * Analyzes little-endian 16-bit signed PCM audio bytes.
     *
     * @param pcmBytes Raw PCM-16 little-endian mono buffer.
     * @param length Number of valid bytes to analyze.
     * @param gainMultiplier Sensitivity multiplier (e.g. 1.0f for speaker output, 1.35f for mic).
     */
    fun analyzePcm16(
        pcmBytes: ByteArray,
        length: Int = pcmBytes.size,
        gainMultiplier: Float = 1.0f
    ): AudioFrameMetrics {
        val sampleCount = (length.coerceAtMost(pcmBytes.size)) / 2
        if (sampleCount <= 0) return AudioFrameMetrics()

        var sumSquares = 0.0
        var maxAbs = 0
        var zeroCrossings = 0
        var prevSign = 0

        var i = 0
        while (i + 1 < sampleCount * 2) {
            val low = pcmBytes[i].toInt() and 0xFF
            val high = pcmBytes[i + 1].toInt()
            val sample = (high shl 8) or low
            val absSample = abs(sample)
            if (absSample > maxAbs) maxAbs = absSample

            val normalized = sample / MAX_PCM_16
            sumSquares += normalized * normalized

            val sign = when {
                sample > 64 -> 1
                sample < -64 -> -1
                else -> 0
            }
            if (sign != 0 && prevSign != 0 && sign != prevSign) {
                zeroCrossings++
            }
            if (sign != 0) prevSign = sign
            i += 2
        }

        val rms = sqrt(sumSquares / sampleCount).toFloat()
        // Perceptual log compression so gentle warm speech produces expressive lip movement
        val perceptualRms = if (rms > 0.002f) {
            ((ln((1f + rms * 28f * gainMultiplier).toDouble()) / ln(29.0)).toFloat())
                .coerceIn(0f, 1f)
        } else {
            0f
        }

        val peakNormalized = ((maxAbs / MAX_PCM_16).toFloat() * gainMultiplier).coerceIn(0f, 1f)
        // ZCR normalized to ~[0..1] for typical speech (up to ~0.35 crossings/sample for fricatives)
        val rawZcr = zeroCrossings.toFloat() / sampleCount.toFloat()
        val normalizedZcr = (rawZcr / 0.28f).coerceIn(0f, 1f)

        return AudioFrameMetrics(
            rmsNormalized = perceptualRms,
            zeroCrossingRate = normalizedZcr,
            peakNormalized = peakNormalized,
            isVoiceActive = perceptualRms >= VOICE_ACTIVITY_THRESHOLD
        )
    }
}
