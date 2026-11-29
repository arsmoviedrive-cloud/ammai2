package com.example

import com.example.avatar.AudioFrameMetrics
import com.example.avatar.AvatarAnimationController
import com.example.avatar.AvatarBlendshapeChannel
import com.example.avatar.EntityMorphBinding
import com.example.avatar.GlbAvatarRig
import com.example.avatar.GlbModelSource
import com.example.avatar.LipSyncSpeakingStatus
import com.example.viewmodel.AvatarViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class AvatarViewModelTest {

    @Test
    fun `default state reports avatars amma_glb first in missing placeholder paths`() {
        val vm = AvatarViewModel(
            animationController = AvatarAnimationController(random = Random(5))
        )
        val state = vm.uiState.value
        assertTrue(state.modelSource is GlbModelSource.Missing)
        val missing = state.modelSource as GlbModelSource.Missing
        assertEquals("app/src/main/assets/avatars/amma.glb", missing.searchedLocations.first())
        assertFalse(state.isModelReady)
        assertFalse(state.isLifecyclePaused)
    }

    @Test
    fun `model loading, rig capability inspection, and failure states transition cleanly`() {
        val vm = AvatarViewModel(
            animationController = AvatarAnimationController(random = Random(5))
        )

        vm.syncModelSource(GlbModelSource.BundledAsset("avatars/amma.glb"))
        assertTrue(vm.uiState.value.isLoadingModel)
        assertFalse(vm.uiState.value.isModelReady)

        val rig = GlbAvatarRig(
            morphBindings = listOf(
                EntityMorphBinding(
                    entity = 1,
                    totalMorphTargets = 8,
                    indexToChannel = mapOf(
                        0 to AvatarBlendshapeChannel.JAW_OPEN,
                        1 to AvatarBlendshapeChannel.BLINK_LEFT,
                        2 to AvatarBlendshapeChannel.BLINK_RIGHT,
                        3 to AvatarBlendshapeChannel.SMILE_LEFT,
                        4 to AvatarBlendshapeChannel.BROW_INNER_UP,
                        5 to AvatarBlendshapeChannel.BROW_OUTER_UP_LEFT,
                        6 to AvatarBlendshapeChannel.VISEME_AA
                    )
                )
            ),
            headEntity = 10,
            neckEntity = 11,
            jawEntity = 12,
            spineEntity = 13
        )
        vm.onModelRigLoaded(rig)

        val ready = vm.uiState.value
        assertFalse(ready.isLoadingModel)
        assertTrue(ready.isModelReady)
        assertNull(ready.loadError)
        assertTrue(ready.rigCapabilities.hasJawBlendshape)
        assertTrue(ready.rigCapabilities.hasVisemeBlendshapes)
        assertTrue(ready.rigCapabilities.hasBlinkBlendshapes)
        assertTrue(ready.rigCapabilities.hasSmileBlendshapes)
        assertTrue(ready.rigCapabilities.hasEyebrowBlendshapes)
        assertTrue(ready.rigCapabilities.hasHeadBone)
        assertTrue(ready.rigCapabilities.hasSpineBone)

        vm.onModelLoadFailed("Corrupt GLB buffer")
        assertFalse(vm.uiState.value.isModelReady)
        assertEquals("Corrupt GLB buffer", vm.uiState.value.loadError)
    }

    @Test
    fun `live audio drives jaw lip-sync and pauses cleanly during Android lifecycle pause`() {
        val vm = AvatarViewModel(
            animationController = AvatarAnimationController(random = Random(17))
        )
        vm.enqueueSpokenTranscript("வணக்கம் கண்ணா")
        vm.onAudioPlaybackState(
            isPlaying = true,
            metrics = AudioFrameMetrics(rmsNormalized = 0.82f, isVoiceActive = true),
            playbackDurationAdvanceMs = 25L
        )
        vm.updateSmileControl(0.25f)
        vm.updateEyebrowControl(0.30f)

        repeat(15) {
            vm.stepAnimationFrame(
                deltaSec = 1f / 60f,
                audioAmplitude = 0.82f,
                isAiSpeechPlaying = true
            )
        }

        val speakingState = vm.uiState.value
        assertTrue("Expected jaw open during Gemini Live audio", speakingState.currentPose.jawOpenWeight > 0.25f)
        assertTrue("Expected raised eyebrow control weight", speakingState.currentPose.browLiftWeight > 0.20f)
        assertEquals(LipSyncSpeakingStatus.AI_SPEAKING, speakingState.lipSyncFrame.speakingStatus)

        // Lifecycle pause freezes stepping and stops active lip-sync playback cleanly
        vm.onLifecyclePaused()
        assertTrue(vm.uiState.value.isLifecyclePaused)
        val frozenPose = vm.uiState.value.currentPose
        val returnedWhilePaused = vm.stepAnimationFrame(
            deltaSec = 1f / 60f,
            audioAmplitude = 0.9f,
            isAiSpeechPlaying = true
        )
        assertEquals(frozenPose, returnedWhilePaused)

        // Resume and step silence -> mouth returns smoothly to neutral
        vm.onLifecycleResumed()
        assertFalse(vm.uiState.value.isLifecyclePaused)
        repeat(30) {
            vm.stepAnimationFrame(
                deltaSec = 1f / 60f,
                audioAmplitude = 0f,
                isAiSpeechPlaying = false
            )
        }
        assertEquals(0f, vm.uiState.value.currentPose.jawOpenWeight, 0.001f)
        assertEquals(LipSyncSpeakingStatus.NEUTRAL_IDLE, vm.uiState.value.lipSyncFrame.speakingStatus)
    }
}
