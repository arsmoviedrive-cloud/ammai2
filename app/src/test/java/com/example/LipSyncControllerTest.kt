package com.example

import com.example.avatar.AudioFrameMetrics
import com.example.avatar.AvatarBlendshapeChannel
import com.example.avatar.LipSyncController
import com.example.avatar.LipSyncMode
import com.example.avatar.LipSyncSpeakingStatus
import com.example.avatar.TimedVisemeCue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class LipSyncControllerTest {

    @Test
    fun `real-time PCM16 audio amplitude drives smooth critically damped jaw opening without overshoot`() {
        val controller = LipSyncController()
        controller.enqueueTamilTranscriptDelta("வணக்கம் கண்ணா! சாப்பிட்டியா?")

        val sinePcm = generateSinePcm16(sampleCount = 600, amplitude = 0.72f)
        controller.ingestAiPlaybackPcm(sinePcm, sampleRateHz = 24_000, isPlaying = true)

        val jawTrajectory = mutableListOf<Float>()
        repeat(24) {
            val frame = controller.step(deltaSec = 1f / 60f, expressiveness = 1.0f)
            jawTrajectory.add(frame.jawOpen)
        }

        val finalFrame = controller.latestFrame
        assertEquals(LipSyncSpeakingStatus.AI_SPEAKING, finalFrame.speakingStatus)
        assertEquals(LipSyncMode.AUDIO_AMPLITUDE_AND_HEURISTIC, finalFrame.syncMode)
        assertTrue("Expected real-time audioLevel > 0.3", finalFrame.audioLevel > 0.3f)
        assertTrue("Expected smoothed jawOpen > 0.3", finalFrame.jawOpen > 0.3f)
        assertTrue("Expected warm speaking smile > 0.28", finalFrame.mouthSmile > 0.28f)

        // Verify smooth step-to-step jaw progression (no harsh binary jumping)
        for (i in 1 until jawTrajectory.size) {
            val stepDelta = abs(jawTrajectory[i] - jawTrajectory[i - 1])
            assertTrue("Expected smooth jaw delta per 16ms frame (got $stepDelta)", stepDelta < 0.22f)
        }
    }

    @Test
    fun `user speech strictly locks mouth animation even if AI playback amplitude is non-zero`() {
        val controller = LipSyncController()
        controller.updateAudioPlaybackState(
            isPlaying = true,
            metrics = AudioFrameMetrics(rmsNormalized = 0.85f, zeroCrossingRate = 0.2f, peakNormalized = 0.9f, isVoiceActive = true),
            playbackDurationAdvanceMs = 25L
        )
        // User starts speaking -> mouth must stay closed and locked
        controller.updateUserSpeechState(true)

        var lastFrame = controller.latestFrame
        repeat(20) {
            lastFrame = controller.step(deltaSec = 1f / 60f)
        }

        assertEquals(LipSyncSpeakingStatus.USER_SPEAKING_LOCKED, lastFrame.speakingStatus)
        assertTrue(lastFrame.isUserSpeaking)
        assertEquals("Jaw must stay closed during user speech", 0f, lastFrame.jawOpen, 0.0001f)
        assertEquals("Mouth funnel must remain 0 during user speech", 0f, lastFrame.mouthFunnel, 0.0001f)
        assertEquals("Mouth pucker must remain 0 during user speech", 0f, lastFrame.mouthPucker, 0.0001f)
        assertEquals("Audio level gated to 0 during user speech lock", 0f, lastFrame.audioLevel, 0.0001f)
    }

    @Test
    fun `timed viseme cues drive exact viseme blendshapes and report TIMED_VISEME_CUES mode`() {
        val controller = LipSyncController()
        controller.setTimedVisemeCues(
            cues = listOf(
                TimedVisemeCue(AvatarBlendshapeChannel.VISEME_OO, startMs = 0L, endMs = 180L, intensity = 0.95f),
                TimedVisemeCue(AvatarBlendshapeChannel.VISEME_PP, startMs = 181L, endMs = 340L, intensity = 0.90f)
            ),
            resetClock = true
        )
        controller.updateAudioPlaybackState(
            isPlaying = true,
            metrics = AudioFrameMetrics(rmsNormalized = 0.70f, zeroCrossingRate = 0.18f, peakNormalized = 0.80f, isVoiceActive = true),
            playbackDurationAdvanceMs = 10L
        )

        // Advance ~100ms into the VISEME_OO cue
        var ooFrame = controller.latestFrame
        repeat(6) {
            ooFrame = controller.step(deltaSec = 1f / 60f)
        }
        assertEquals(LipSyncMode.TIMED_VISEME_CUES, ooFrame.syncMode)
        assertEquals(AvatarBlendshapeChannel.VISEME_OO, ooFrame.activeViseme)
        assertTrue("Expected VISEME_OO weight > 0.3", controller.getVisemeWeight(AvatarBlendshapeChannel.VISEME_OO) > 0.3f)
        assertTrue("Expected mouthFunnel > 0.2 for OO viseme", ooFrame.mouthFunnel > 0.2f)

        // Advance into the VISEME_PP bilabial cue (~250ms)
        var ppFrame = ooFrame
        repeat(10) {
            ppFrame = controller.step(deltaSec = 1f / 60f)
        }
        assertEquals(LipSyncMode.TIMED_VISEME_CUES, ppFrame.syncMode)
        assertEquals(AvatarBlendshapeChannel.VISEME_PP, ppFrame.activeViseme)
        assertTrue("Expected mouthClose > 0.3 for bilabial PP", ppFrame.mouthClose > 0.3f)
    }

    @Test
    fun `returns smoothly to neutral closed mouth and calm rest smile after AI speech ends`() {
        val controller = LipSyncController()
        controller.enqueueTamilTranscriptDelta("ஆமா கண்ணா")
        controller.updateAudioPlaybackState(
            isPlaying = true,
            metrics = AudioFrameMetrics(rmsNormalized = 0.88f, zeroCrossingRate = 0.15f, peakNormalized = 0.95f, isVoiceActive = true),
            playbackDurationAdvanceMs = 25L
        )
        repeat(16) { controller.step(deltaSec = 1f / 60f) }
        assertTrue("Expected jaw open while speaking", controller.latestFrame.jawOpen > 0.35f)

        // Stop playback
        controller.updateAudioPlaybackState(isPlaying = false, metrics = AudioFrameMetrics())
        var finalFrame = controller.latestFrame
        repeat(30) {
            finalFrame = controller.step(deltaSec = 1f / 60f)
        }

        assertEquals(LipSyncSpeakingStatus.NEUTRAL_IDLE, finalFrame.speakingStatus)
        assertFalse(finalFrame.isAiPlaybackActive)
        assertEquals(0f, finalFrame.audioLevel, 0.0001f)
        assertEquals(0f, finalFrame.jawOpen, 0.0001f)
        assertEquals(0f, finalFrame.mouthClose, 0.0001f)
        assertEquals(0f, finalFrame.mouthFunnel, 0.0001f)
        assertEquals(0f, finalFrame.mouthPucker, 0.0001f)
        assertEquals(0f, controller.getVisemeWeight(AvatarBlendshapeChannel.VISEME_AA), 0.0001f)
        assertTrue("Expected calm neutral rest smile (~0.20)", finalFrame.mouthSmile in 0.15f..0.28f)
    }

    private fun generateSinePcm16(sampleCount: Int, amplitude: Float): ByteArray {
        val bytes = ByteArray(sampleCount * 2)
        for (i in 0 until sampleCount) {
            val sample = (sin(2.0 * PI * 220.0 * i / 24_000.0) * amplitude * Short.MAX_VALUE)
                .toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            bytes[i * 2] = (sample and 0xFF).toByte()
            bytes[i * 2 + 1] = ((sample shr 8) and 0xFF).toByte()
        }
        return bytes
    }
}
