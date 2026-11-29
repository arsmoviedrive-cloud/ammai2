package com.example.audio

import com.example.avatar.TouchReactionType
import java.io.ByteArrayOutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Pure-Kotlin 16-bit mono PCM audio processor for Talking Tom-style voice mimicry and playful
 * tactile touch-reaction sound chimes.
 *
 * - Converts 16kHz captured microphone speech into 24kHz [android.media.AudioTrack]-ready PCM16
 *   with linear-interpolated pitch shifting (`pitchFactor`: 0.82x Deep .. 1.42x Playful Tom).
 * - Applies smooth 12ms fade-in/fade-out ramps and soft peak limiting to prevent pops or clipping.
 * - Synthesizes warm, gentle harmonic chime clips for touch reactions (Head Pat, Cheek Pet,
 *   Filter Kaapi, Heart Bless, Tickle Laugh) without requiring external MP3 assets.
 */
object VoicePitchShifter {

    const val INPUT_RATE_HZ = 16_000
    const val OUTPUT_RATE_HZ = 24_000

    /**
     * Pitch-shifts and resamples 16-bit little-endian mono PCM audio from [inputRateHz] to
     * [outputRateHz] using linear interpolation and soft normalization.
     *
     * A [pitchFactor] > 1.0 raises voice pitch (classic Talking Tom effect), while < 1.0 deepens it.
     */
    fun pitchShiftPcm16(
        inputPcm16: ByteArray,
        inputRateHz: Int = INPUT_RATE_HZ,
        outputRateHz: Int = OUTPUT_RATE_HZ,
        pitchFactor: Float = 1.22f
    ): ByteArray {
        val inSamples = inputPcm16.size / 2
        if (inSamples < 4 || inputRateHz <= 0 || outputRateHz <= 0) return ByteArray(0)

        val clampedPitch = pitchFactor.coerceIn(0.65f, 1.85f)
        // Step through input samples faster for higher pitch, adjusted for output/input sample rate ratio
        val step = (inputRateHz.toDouble() / outputRateHz.toDouble()) * clampedPitch.toDouble()
        val outSamples = ((inSamples - 1) / step).toInt().coerceAtLeast(1)

        // Read input shorts and measure peak for gentle clarity normalization
        val src = FloatArray(inSamples)
        var peak = 1f
        for (i in 0 until inSamples) {
            val lo = inputPcm16[i * 2].toInt() and 0xFF
            val hi = inputPcm16[i * 2 + 1].toInt()
            val sample = ((hi shl 8) or lo).toFloat()
            src[i] = sample
            val absVal = kotlin.math.abs(sample)
            if (absVal > peak) peak = absVal
        }

        // Gentle auto-gain boost for quiet phone microphones (capped to prevent boosting room noise)
        val targetPeak = 28_500f
        val gain = (targetPeak / peak).coerceIn(1.0f, 3.8f)

        val fadeSamples = minOf((outputRateHz * 0.012f).toInt(), outSamples / 4).coerceAtLeast(1)
        val outBytes = ByteArray(outSamples * 2)

        for (i in 0 until outSamples) {
            val srcPos = i * step
            val idx0 = srcPos.toInt().coerceIn(0, inSamples - 2)
            val frac = (srcPos - idx0).toFloat()
            val interpolated = src[idx0] + (src[idx0 + 1] - src[idx0]) * frac

            // Smooth fade-in and fade-out envelope
            val env = when {
                i < fadeSamples -> i.toFloat() / fadeSamples.toFloat()
                i >= outSamples - fadeSamples -> (outSamples - 1 - i).toFloat() / fadeSamples.toFloat()
                else -> 1f
            }

            val scaled = (interpolated * gain * env)
                .toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            outBytes[i * 2] = (scaled and 0xFF).toByte()
            outBytes[i * 2 + 1] = ((scaled shr 8) and 0xFF).toByte()
        }
        return outBytes
    }

    /**
     * Synthesizes a short, pleasant 24kHz PCM16 reaction chime so tapping Amma's cheeks,
     * forehead, coffee cup, or laugh button gives instant playful Talking Tom audio feedback.
     */
    fun synthesizeReactionChimePcm24k(type: TouchReactionType): ByteArray {
        val notesHz: List<Pair<Double, Int>> = when (type) {
            TouchReactionType.HEAD_PAT -> listOf(523.25 to 90, 659.25 to 110, 783.99 to 150)
            TouchReactionType.CHEEK_PET -> listOf(587.33 to 75, 739.99 to 85, 880.0 to 130)
            TouchReactionType.NOSE_BOOP -> listOf(740.0 to 65, 554.37 to 95)
            TouchReactionType.TICKLE,
            TouchReactionType.LAUGH -> listOf(620.0 to 65, 760.0 to 65, 680.0 to 65, 860.0 to 95)
            TouchReactionType.HEART_LOVE -> listOf(523.25 to 95, 659.25 to 95, 783.99 to 95, 1046.5 to 170)
            TouchReactionType.FILTER_COFFEE -> listOf(440.0 to 95, 554.37 to 105, 659.25 to 150)
        }

        val stream = ByteArrayOutputStream()
        for ((freq, durationMs) in notesHz) {
            val count = (OUTPUT_RATE_HZ * durationMs) / 1000
            for (i in 0 until count) {
                val t = i.toDouble() / OUTPUT_RATE_HZ.toDouble()
                val progress = i.toDouble() / count.toDouble()
                val attack = (progress / 0.08).coerceIn(0.0, 1.0)
                val decay = exp(-progress * 3.8)
                val wave = 0.72 * sin(2.0 * PI * freq * t) +
                    0.22 * sin(2.0 * PI * freq * 2.0 * t) +
                    0.06 * sin(2.0 * PI * freq * 3.0 * t)
                val sample = (wave * attack * decay * 21_500.0)
                    .toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                stream.write(sample and 0xFF)
                stream.write((sample shr 8) and 0xFF)
            }
        }
        return stream.toByteArray()
    }
}
