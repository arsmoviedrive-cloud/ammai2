package com.example

import android.graphics.RectF
import com.example.avatar.PortraitMeshRenderer
import com.example.data.AvatarAnimationState
import com.example.data.FacialLandmarks
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.roundToInt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PortraitMeshRendererTest {

    private val drawRect = RectF(0f, 0f, 1000f, 1800f)
    private val landmarks = FacialLandmarks()

    @Test
    fun `jaw drop displaces lower mouth and chin vertices downward while keeping forehead stable`() {
        val renderer = PortraitMeshRenderer(meshCols = 24, meshRows = 32)
        val restVerts = renderer.computeDeformedVertices(
            drawRect = drawRect,
            landmarks = landmarks,
            anim = AvatarAnimationState(smileIntensity = 0f, jawDrop = 0f, mouthOpenness = 0f)
        ).copyOf()

        val speakingVerts = renderer.computeDeformedVertices(
            drawRect = drawRect,
            landmarks = landmarks,
            anim = AvatarAnimationState(smileIntensity = 0f, jawDrop = 0.9f, mouthOpenness = 0.9f)
        ).copyOf()

        val lowerLipCol = (landmarks.mouthCenterX * renderer.meshCols).roundToInt()
        val lowerLipRow = ((landmarks.mouthCenterY + 0.02f) * renderer.meshRows).roundToInt()
        val lowerLipIdx = (lowerLipRow * (renderer.meshCols + 1) + lowerLipCol) * 2

        val restY = restVerts[lowerLipIdx + 1]
        val speakingY = speakingVerts[lowerLipIdx + 1]
        assertTrue(
            "Expected lower lip vertex to move downward when speaking (rest=$restY, speaking=$speakingY)",
            speakingY > restY + 5f
        )

        // Top forehead corner vertex should stay completely anchored
        val topCornerRestY = restVerts[1]
        val topCornerSpeakY = speakingVerts[1]
        assertTrue(
            "Expected forehead border to remain anchored",
            kotlin.math.abs(topCornerSpeakY - topCornerRestY) < 0.01f
        )
    }

    @Test
    fun `blinking moves upper eyelid vertices downward over left eye`() {
        val renderer = PortraitMeshRenderer(meshCols = 24, meshRows = 32)
        val openVerts = renderer.computeDeformedVertices(
            drawRect = drawRect,
            landmarks = landmarks,
            anim = AvatarAnimationState(smileIntensity = 0f, blinkLeft = 0f, blinkRight = 0f)
        ).copyOf()

        val closedVerts = renderer.computeDeformedVertices(
            drawRect = drawRect,
            landmarks = landmarks,
            anim = AvatarAnimationState(smileIntensity = 0f, blinkLeft = 1f, blinkRight = 1f)
        ).copyOf()

        val eyeCol = (landmarks.leftEyeX * renderer.meshCols).roundToInt()
        val eyeRow = ((landmarks.leftEyeY - 0.01f) * renderer.meshRows).roundToInt()
        val idx = (eyeRow * (renderer.meshCols + 1) + eyeCol) * 2

        assertTrue(
            "Expected upper eyelid vertex to move down during blink",
            closedVerts[idx + 1] > openVerts[idx + 1] + 4f
        )
    }

    @Test
    fun `smiling lifts mouth corner vertices upward`() {
        val renderer = PortraitMeshRenderer(meshCols = 24, meshRows = 32)
        val neutralVerts = renderer.computeDeformedVertices(
            drawRect = drawRect,
            landmarks = landmarks,
            anim = AvatarAnimationState(smileIntensity = 0f)
        ).copyOf()

        val smilingVerts = renderer.computeDeformedVertices(
            drawRect = drawRect,
            landmarks = landmarks,
            anim = AvatarAnimationState(smileIntensity = 0.85f)
        ).copyOf()

        val rightCornerX = landmarks.mouthCenterX + landmarks.mouthWidth * 0.5f
        val col = (rightCornerX * renderer.meshCols).roundToInt()
        val row = (landmarks.mouthCenterY * renderer.meshRows).roundToInt()
        val idx = (row * (renderer.meshCols + 1) + col) * 2

        assertTrue(
            "Expected right mouth corner to lift upward when smiling",
            smilingVerts[idx + 1] < neutralVerts[idx + 1] - 2f
        )
    }
}
