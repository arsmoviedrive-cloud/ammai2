package com.example

import com.example.audio.VoicePitchShifter
import com.example.avatar.AudioFrameMetrics
import com.example.avatar.TalkingTomInteractionController
import com.example.avatar.TomEchoVadRecorder
import com.example.avatar.TouchReactionType
import com.example.avatar.VoicePitchPreset
import com.example.data.FacialLandmarks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class TalkingTomInteractionTest {

    @Test
    fun `VoicePitchShifter resamples 16kHz speech to 24kHz and shifts duration proportionally to pitch`() {
        val inputSamples = 1600 // 100ms at 16kHz
        val inputPcm = ByteArray(inputSamples * 2)
        for (i in 0 until inputSamples) {
            val s = (sin(2.0 * PI * 240.0 * i / 16_000.0) * 14_000.0).toInt()
            inputPcm[i * 2] = (s and 0xFF).toByte()
            inputPcm[i * 2 + 1] = ((s shr 8) and 0xFF).toByte()
        }

        val natural = VoicePitchShifter.pitchShiftPcm16(
            inputPcm16 = inputPcm,
            pitchFactor = VoicePitchPreset.NATURAL.pitchFactor
        )
        val playfulHigh = VoicePitchShifter.pitchShiftPcm16(
            inputPcm16 = inputPcm,
            pitchFactor = VoicePitchPreset.PLAYFUL.pitchFactor
        )
        val deepLow = VoicePitchShifter.pitchShiftPcm16(
            inputPcm16 = inputPcm,
            pitchFactor = VoicePitchPreset.DEEP.pitchFactor
        )

        assertTrue("Natural 24kHz output should have ~2400 samples (4800 bytes)", natural.size in 4700..4900)
        assertTrue("Higher pitch should play faster (shorter buffer than natural)", playfulHigh.size < natural.size)
        assertTrue("Lower pitch should play slower (longer buffer than natural)", deepLow.size > natural.size)
    }

    @Test
    fun `VoicePitchShifter synthesizes non-empty chime audio for every Talking Tom touch reaction`() {
        TouchReactionType.entries.forEach { reaction ->
            val pcm = VoicePitchShifter.synthesizeReactionChimePcm24k(reaction)
            assertTrue("Expected chime PCM for $reaction", pcm.size > 4000)
        }
    }

    @Test
    fun `hitTestPortraitZone maps forehead, nose, cheeks, and chin to matching Talking Tom reactions`() {
        val controller = TalkingTomInteractionController()
        val landmarks = FacialLandmarks() // calibrated to bundled portrait

        assertEquals(
            TouchReactionType.HEAD_PAT,
            controller.hitTestPortraitZone(landmarks.faceCenterX, landmarks.eyeCenterY - 0.08f, landmarks)
        )
        assertEquals(
            TouchReactionType.NOSE_BOOP,
            controller.hitTestPortraitZone(
                landmarks.faceCenterX,
                landmarks.eyeCenterY + (landmarks.mouthCenterY - landmarks.eyeCenterY) * 0.50f,
                landmarks
            )
        )
        assertEquals(
            TouchReactionType.CHEEK_PET,
            controller.hitTestPortraitZone(
                landmarks.leftEyeX - 0.03f,
                landmarks.eyeCenterY + (landmarks.mouthCenterY - landmarks.eyeCenterY) * 0.72f,
                landmarks
            )
        )
        assertEquals(
            TouchReactionType.TICKLE,
            controller.hitTestPortraitZone(landmarks.faceCenterX, landmarks.chinY + 0.08f, landmarks)
        )
    }

    @Test
    fun `touch reaction animates cheek blush and laugh jaw bounce then cleanly returns to neutral`() {
        val controller = TalkingTomInteractionController()
        controller.triggerReaction(TouchReactionType.LAUGH)

        var sawBlush = false
        var sawGiggleJaw = false
        repeat(60) {
            val (active, bio) = controller.step(deltaSec = 1f / 60f)
            if (active != null && bio.blushIntensity > 0.25f) sawBlush = true
            if (active != null && bio.extraJawBounce > 0.15f) sawGiggleJaw = true
        }
        assertTrue("Expected warm cheek blush during laugh reaction", sawBlush)
        assertTrue("Expected rhythmic giggle jaw bounce during laugh reaction", sawGiggleJaw)

        // Advance past full reaction duration (2.5s) -> must return cleanly to neutral
        repeat(120) {
            controller.step(deltaSec = 1f / 60f)
        }
        assertNull("Expected reaction to expire back to neutral", controller.activeReaction)
    }

    @Test
    fun `TomEchoVadRecorder records speech and emits completed phrase automatically after silence pause`() {
        val vad = TomEchoVadRecorder(
            speechStartThreshold = 0.06f,
            silenceHoldMs = 200L,
            minSpeechDurationMs = 120L
        )
        val chunk = ByteArray(1280) { 20 }
        val voiced = AudioFrameMetrics(rmsNormalized = 0.42f, isVoiceActive = true)
        val silent = AudioFrameMetrics(rmsNormalized = 0.005f, isVoiceActive = false)

        // Silence before speech -> stays idle
        assertNull(vad.onMicChunk(chunk, silent, chunkDurationMs = 40L))
        assertFalse(vad.isRecordingPhrase)

        // 4 voiced chunks (160ms of speech) -> recording active
        repeat(4) {
            assertNull(vad.onMicChunk(chunk, voiced, chunkDurationMs = 40L))
        }
        assertTrue(vad.isRecordingPhrase)

        // 5 silent chunks (200ms pause) -> automatically completes and returns captured PCM
        var captured: ByteArray? = null
        repeat(5) {
            val out = vad.onMicChunk(chunk, silent, chunkDurationMs = 40L)
            if (out != null) captured = out
        }

        assertNotNull("Expected VAD to emit captured phrase after natural pause", captured)
        assertEquals(9 * chunk.size, captured!!.size)
        assertFalse("Expected VAD to reset after emitting phrase", vad.isRecordingPhrase)
    }
}
