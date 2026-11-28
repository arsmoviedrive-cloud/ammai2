package com.example

import com.example.avatar.AudioEnergyAnalyzer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class AudioEnergyAnalyzerTest {

    @Test
    fun `silent pcm buffer returns zero rms and inactive voice`() {
        val silence = ByteArray(1200)
        val metrics = AudioEnergyAnalyzer.analyzePcm16(silence)
        assertEquals(0f, metrics.rmsNormalized, 0.001f)
        assertFalse(metrics.isVoiceActive)
    }

    @Test
    fun `loud low-frequency vowel sine wave reports active voice and low ZCR`() {
        val pcm = generateSinePcm16(sampleRate = 24_000, freqHz = 220.0, amplitude = 16_000, samples = 600)
        val metrics = AudioEnergyAnalyzer.analyzePcm16(pcm)
        assertTrue("Expected active voice on vowel tone", metrics.isVoiceActive)
        assertTrue("Expected strong RMS loudness", metrics.rmsNormalized > 0.55f)
        assertTrue("Expected low ZCR for 220Hz vowel", metrics.zeroCrossingRate < 0.2f)
    }

    @Test
    fun `high-frequency fricative sine wave yields higher ZCR than vowel`() {
        val lowVowel = generateSinePcm16(sampleRate = 24_000, freqHz = 240.0, amplitude = 12_000, samples = 600)
        val highFricative = generateSinePcm16(sampleRate = 24_000, freqHz = 3200.0, amplitude = 12_000, samples = 600)

        val lowMetrics = AudioEnergyAnalyzer.analyzePcm16(lowVowel)
        val highMetrics = AudioEnergyAnalyzer.analyzePcm16(highFricative)

        assertTrue(
            "Expected fricative ZCR (${highMetrics.zeroCrossingRate}) > vowel ZCR (${lowMetrics.zeroCrossingRate})",
            highMetrics.zeroCrossingRate > lowMetrics.zeroCrossingRate
        )
    }

    private fun generateSinePcm16(
        sampleRate: Int,
        freqHz: Double,
        amplitude: Int,
        samples: Int
    ): ByteArray {
        val bytes = ByteArray(samples * 2)
        for (i in 0 until samples) {
            val value = (sin(2.0 * PI * freqHz * i / sampleRate) * amplitude).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            bytes[i * 2] = (value and 0xFF).toByte()
            bytes[i * 2 + 1] = ((value shr 8) and 0xFF).toByte()
        }
        return bytes
    }
}
