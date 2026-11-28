package com.example

import com.example.avatar.AudioFrameMetrics
import com.example.avatar.TamilVisemeEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TamilVisemeEngineTest {

    @Test
    fun `tamil open vowels map to wide jaw drop and openness`() {
        val aa = TamilVisemeEngine.mapCharToViseme('ஆ')!!
        assertTrue("Expected wide openness for ஆ", aa.openness > 0.8f)
        assertTrue("Expected significant jaw drop for ஆ", aa.jawDrop > 0.8f)
    }

    @Test
    fun `tamil rounded vowels map to high lip rounding and narrow width`() {
        val oo = TamilVisemeEngine.mapCharToViseme('ஊ')!!
        assertTrue("Expected high lip rounding for ஊ", oo.rounding > 0.8f)
        assertTrue("Expected negative pursed width for ஊ", oo.width < -0.5f)
    }

    @Test
    fun `tamil bilabial consonants map to strong lip press closure`() {
        val ma = TamilVisemeEngine.mapCharToViseme('ம')!!
        val pa = TamilVisemeEngine.mapCharToViseme('ப')!!
        assertTrue("Expected bilabial lip press for ம", ma.lipPress > 0.8f)
        assertTrue("Expected low mouth openness for ப", pa.openness < 0.2f)
    }

    @Test
    fun `tamil spread vowels map to wide smile spread`() {
        val ee = TamilVisemeEngine.mapCharToViseme('ஈ')!!
        assertTrue("Expected wide positive mouth width for ஈ", ee.width > 0.65f)
    }

    @Test
    fun `blended viseme stays closed when silent or not speaking`() {
        val engine = TamilVisemeEngine()
        engine.enqueueTranscriptDelta("வணக்கம் கண்ணா!")
        val silent = engine.computeBlendedViseme(
            deltaSec = 0.016f,
            audioMetrics = AudioFrameMetrics(rmsNormalized = 0f),
            isSpeaking = false
        )
        assertEquals(0f, silent.openness, 0.001f)
        assertEquals(0f, silent.jawDrop, 0.001f)
    }

    @Test
    fun `blended viseme produces active synchronized aperture when speaking Tamil`() {
        val engine = TamilVisemeEngine()
        engine.enqueueTranscriptDelta("ஆமா கண்ணா")
        val speakingMetrics = AudioFrameMetrics(
            rmsNormalized = 0.72f,
            zeroCrossingRate = 0.18f,
            peakNormalized = 0.8f,
            isVoiceActive = true
        )
        val viseme = engine.computeBlendedViseme(
            deltaSec = 0.016f,
            audioMetrics = speakingMetrics,
            isSpeaking = true
        )
        assertTrue("Mouth should open when Amma speaks", viseme.openness > 0.45f)
        assertTrue("Jaw should drop when speaking open vowel", viseme.jawDrop > 0.40f)
    }
}
