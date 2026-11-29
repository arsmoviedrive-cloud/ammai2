package com.example

import com.example.avatar.AvatarAnimationController
import com.example.avatar.AvatarBlendshapeChannel
import com.example.avatar.EntityMorphBinding
import com.example.avatar.GlbAssetLocator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class AvatarAnimationControllerTest {

    @Test
    fun `idle breathing, smiling, and gentle head movements animate smoothly with neutral mouth`() {
        val controller = AvatarAnimationController(random = Random(42))
        var minBreathY = Float.POSITIVE_INFINITY
        var maxBreathY = Float.NEGATIVE_INFINITY
        var maxHeadYaw = 0f
        var sawSmile = false

        repeat(300) {
            val pose = controller.step(
                deltaSec = 1f / 60f,
                audioAmplitude = 0f,
                isAiSpeechPlaying = false,
                isUserListening = false,
                expressiveness = 1.0f
            )
            minBreathY = minOf(minBreathY, pose.breathingOffsetY)
            maxBreathY = maxOf(maxBreathY, pose.breathingOffsetY)
            maxHeadYaw = maxOf(maxHeadYaw, abs(pose.headYawDeg))
            if (pose.smileWeight > 0.18f) sawSmile = true

            // Mouth must remain strictly neutral when no AI speech is playing
            assertEquals(0f, pose.jawOpenWeight, 0.0001f)
            assertEquals(0f, pose.jawBonePitchDeg, 0.0001f)
            assertFalse(pose.isSpeechActive)
        }

        assertTrue("Expected calm breathing rise & fall", (maxBreathY - minBreathY) > 0.006f)
        assertTrue("Expected subtle head yaw movement", maxHeadYaw in 0.5f..8.0f)
        assertTrue("Expected warm baseline maternal smile", sawSmile)
    }

    @Test
    fun `natural blinking peaks and reopens cleanly over a 6 second window`() {
        val controller = AvatarAnimationController(random = Random(7))
        var peakBlink = 0f
        var returnedOpenAfterBlink = false

        repeat(360) {
            val pose = controller.step(
                deltaSec = 1f / 60f,
                audioAmplitude = 0f,
                isAiSpeechPlaying = false
            )
            if (pose.blinkLeft > peakBlink) {
                peakBlink = pose.blinkLeft
            }
            if (peakBlink > 0.85f && pose.blinkLeft == 0f) {
                returnedOpenAfterBlink = true
            }
        }

        assertTrue("Expected natural blink closure (peak=$peakBlink)", peakBlink > 0.85f)
        assertTrue("Expected eyelids to reopen cleanly after blinking", returnedOpenAfterBlink)
    }

    @Test
    fun `jaw opens proportionally to AI speech audio amplitude and snaps back to neutral on silence`() {
        val controller = AvatarAnimationController(random = Random(11))
        controller.enqueueSpokenTranscript("வணக்கம் கண்ணா! சாப்பிட்டியா?")

        var lowAmpJaw = 0f
        repeat(15) {
            lowAmpJaw = controller.step(
                deltaSec = 1f / 60f,
                audioAmplitude = 0.20f,
                isAiSpeechPlaying = true
            ).jawOpenWeight
        }

        var highAmpJaw = 0f
        var highAmpJawBoneDeg = 0f
        var highAmpVisemeAa = 0f
        repeat(18) {
            val pose = controller.step(
                deltaSec = 1f / 60f,
                audioAmplitude = 0.88f,
                isAiSpeechPlaying = true
            )
            highAmpJaw = maxOf(highAmpJaw, pose.jawOpenWeight)
            highAmpJawBoneDeg = maxOf(highAmpJawBoneDeg, pose.jawBonePitchDeg)
            highAmpVisemeAa = maxOf(
                highAmpVisemeAa,
                pose.weightFor(AvatarBlendshapeChannel.VISEME_AA)
            )
        }

        assertTrue("High amplitude speech should open jaw wider than low amplitude ($highAmpJaw vs $lowAmpJaw)", highAmpJaw > lowAmpJaw + 0.12f)
        assertTrue("Expected skeletal jaw bone rotation while speaking", highAmpJawBoneDeg > 4f)
        assertTrue("Expected active viseme blendshape weight while speaking Tamil", highAmpVisemeAa > 0.1f)

        // Stop AI speech playback -> mouth and visemes must decay swiftly to exact 0f neutral
        var silentPose = controller.currentPose
        repeat(25) {
            silentPose = controller.step(
                deltaSec = 1f / 60f,
                audioAmplitude = 0.7f, // ignored when isAiSpeechPlaying is false
                isAiSpeechPlaying = false
            )
        }

        assertEquals(0f, silentPose.jawOpenWeight, 0.0001f)
        assertEquals(0f, silentPose.jawBonePitchDeg, 0.0001f)
        assertEquals(0f, silentPose.mouthFunnelWeight, 0.0001f)
        assertEquals(0f, silentPose.mouthPuckerWeight, 0.0001f)
        assertEquals(0f, silentPose.weightFor(AvatarBlendshapeChannel.VISEME_AA), 0.0001f)
        assertFalse(silentPose.isSpeechActive)
    }

    @Test
    fun `ARKit and Oculus viseme morph target names map accurately to Filament weight array`() {
        val morphNames = listOf(
            "jawOpen",
            "eyeBlinkLeft",
            "eyeBlinkRight",
            "mouthSmileLeft",
            "mouthSmileRight",
            "viseme_aa",
            "viseme_O",
            "unrelatedMeshTarget"
        )
        val mapping = AvatarAnimationController.mapMorphTargetNames(morphNames)

        assertEquals(AvatarBlendshapeChannel.JAW_OPEN, mapping[0])
        assertEquals(AvatarBlendshapeChannel.BLINK_LEFT, mapping[1])
        assertEquals(AvatarBlendshapeChannel.BLINK_RIGHT, mapping[2])
        assertEquals(AvatarBlendshapeChannel.SMILE_LEFT, mapping[3])
        assertEquals(AvatarBlendshapeChannel.SMILE_RIGHT, mapping[4])
        assertEquals(AvatarBlendshapeChannel.VISEME_AA, mapping[5])
        assertEquals(AvatarBlendshapeChannel.VISEME_OO, mapping[6])
        assertFalse(mapping.containsKey(7))

        val controller = AvatarAnimationController(random = Random(3))
        controller.enqueueSpokenTranscript("ஆ ஓ")
        val pose = controller.step(
            deltaSec = 1f / 30f,
            audioAmplitude = 0.8f,
            isAiSpeechPlaying = true
        )

        val binding = EntityMorphBinding(
            entity = 101,
            totalMorphTargets = morphNames.size,
            indexToChannel = mapping
        )
        val weights = AvatarAnimationController.computeMorphWeightsForEntity(binding, pose)

        assertEquals(morphNames.size, weights.size)
        assertTrue("jawOpen weight should be positive when speaking", weights[0] > 0.1f)
        assertTrue("mouthSmileLeft weight should reflect warm smile", weights[3] > 0.15f)
        assertEquals("Unmapped morph target must remain 0f", 0f, weights[7], 0.0001f)
    }

    @Test
    fun `GlbAssetLocator validates glTF 2_0 binary magic header accurately`() {
        val validGlbHeader = byteArrayOf(
            0x67, 0x6C, 0x54, 0x46, // "glTF"
            0x02, 0x00, 0x00, 0x00, // version 2
            0x20, 0x00, 0x00, 0x00  // length
        )
        val invalidPngHeader = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47,
            0x0D, 0x0A, 0x1A, 0x0A,
            0x00, 0x00, 0x00, 0x0D
        )

        assertTrue(GlbAssetLocator.hasGlbMagicHeader(validGlbHeader))
        assertFalse(GlbAssetLocator.hasGlbMagicHeader(invalidPngHeader))
        assertFalse(GlbAssetLocator.hasGlbMagicHeader(byteArrayOf(0x67, 0x6C, 0x54, 0x46)))
        assertEquals("avatars/amma.glb", GlbAssetLocator.PRIMARY_ASSET_PATH)
        assertEquals("avatars/amma.glb", GlbAssetLocator.DEFAULT_ASSET_PATHS.first())
        assertTrue(GlbAssetLocator.DEFAULT_ASSET_PATHS.contains("avatars/Amma-ai-optimized.glb"))
    }

    @Test
    fun `smile and eyebrow blendshape controls map and respond smoothly`() {
        val morphNames = listOf(
            "browInnerUp",
            "browOuterUpLeft",
            "browOuterUpRight",
            "browDownLeft",
            "browDownRight",
            "mouthSmileLeft",
            "mouthSmileRight"
        )
        val mapping = AvatarAnimationController.mapMorphTargetNames(morphNames)

        assertEquals(AvatarBlendshapeChannel.BROW_INNER_UP, mapping[0])
        assertEquals(AvatarBlendshapeChannel.BROW_OUTER_UP_LEFT, mapping[1])
        assertEquals(AvatarBlendshapeChannel.BROW_OUTER_UP_RIGHT, mapping[2])
        assertEquals(AvatarBlendshapeChannel.BROW_DOWN_LEFT, mapping[3])
        assertEquals(AvatarBlendshapeChannel.BROW_DOWN_RIGHT, mapping[4])

        val controller = AvatarAnimationController(random = Random(9))
        val baselinePose = controller.step(
            deltaSec = 1f / 30f,
            audioAmplitude = 0f,
            isAiSpeechPlaying = false
        )

        controller.setExpressionControls(smileOffset = 0.30f, eyebrowOffset = 0.35f)
        var raisedPose = baselinePose
        repeat(20) {
            raisedPose = controller.step(
                deltaSec = 1f / 30f,
                audioAmplitude = 0f,
                isAiSpeechPlaying = false
            )
        }

        assertTrue(
            "Expected smile control to increase smileWeight (${raisedPose.smileWeight} vs ${baselinePose.smileWeight})",
            raisedPose.smileWeight > baselinePose.smileWeight + 0.15f
        )
        assertTrue(
            "Expected eyebrow control to raise browInnerUp and browOuterUpLeft",
            raisedPose.browLiftWeight > 0.20f && raisedPose.browOuterUpLeft > 0.15f
        )

        controller.setExpressionControls(smileOffset = 0f, eyebrowOffset = -0.25f)
        var softenedPose = raisedPose
        repeat(20) {
            softenedPose = controller.step(
                deltaSec = 1f / 30f,
                audioAmplitude = 0f,
                isAiSpeechPlaying = false
            )
        }
        assertTrue(
            "Expected negative eyebrow control to engage browDown weight",
            softenedPose.browDownWeight > 0.10f
        )
    }
}
