package com.example.avatar

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.example.data.AvatarAnimationState
import com.example.data.FacialLandmarks
import kotlin.math.exp

/**
 * Real-time 60 FPS GPU-accelerated facial mesh deformer for Android Canvas.
 *
 * Uses a 24x32 deformable 2D vertex grid rendered via [Canvas.drawBitmapMesh] directly on
 * the user's mother's photograph, preserving 100% of her facial identity while animating:
 *  - Natural asymmetric upper-eyelid blinks with skin-matched eyelid crease shading
 *  - Warm loving Duchenne smile (zygomatic cheek & mouth-corner elevation)
 *  - Synchronized Tamil & English lip/jaw viseme articulation with color-matched oral interior
 *  - Subtle brow expressiveness and breathing micro-motion
 */
class PortraitMeshRenderer(
    val meshCols: Int = 24,
    val meshRows: Int = 32
) {
    private val vertexCount = (meshCols + 1) * (meshRows + 1)
    private val verts = FloatArray(vertexCount * 2)

    private val meshPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val cavityPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val teethPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val lipRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val eyelidPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val lashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val blushPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val catchlightPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val lightSheenPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val mouthPath = Path()
    private val teethPath = Path()
    private val lidPath = Path()

    /**
     * Computes deformed mesh vertices in canvas coordinates for [drawRect] and returns the
     * internal vertex array (exposed for deterministic unit tests as well as rendering).
     */
    fun computeDeformedVertices(
        drawRect: RectF,
        landmarks: FacialLandmarks,
        anim: AvatarAnimationState
    ): FloatArray {
        val left = drawRect.left
        val top = drawRect.top
        val width = drawRect.width()
        val height = drawRect.height()

        val eyeRadiusX = (landmarks.eyeWidth * 0.72f).coerceIn(0.03f, 0.14f)
        val eyeRadiusY = (eyeRadiusX * 0.62f * (width / height.coerceAtLeast(1f))).coerceIn(0.014f, 0.08f)

        val mouthHalfW = (landmarks.mouthWidth * 0.56f).coerceIn(0.035f, 0.16f)
        val jawSpanY = (landmarks.chinY - landmarks.mouthCenterY).coerceIn(0.025f, 0.12f)

        val maxJawDropNorm = jawSpanY * 0.52f * anim.jawDrop
        val maxUpperLipLiftNorm = jawSpanY * 0.14f * anim.mouthOpenness
        val smileLiftNorm = jawSpanY * 0.24f * anim.smileIntensity
        val smileExpandNorm = mouthHalfW * 0.14f * anim.smileIntensity
        val widthModNorm = mouthHalfW * 0.20f * anim.mouthWidth
        val roundingPullNorm = mouthHalfW * 0.18f * anim.lipRounding
        val browLiftNorm = eyeRadiusY * 0.38f * anim.eyebrowLift

        var idx = 0
        for (row in 0..meshRows) {
            val v = row.toFloat() / meshRows.toFloat()
            for (col in 0..meshCols) {
                val u = col.toFloat() / meshCols.toFloat()

                var dx = 0f
                var dy = 0f

                // 1. Left & Right Eyelid Blink Deformation (pulls upper eyelid smoothly downward)
                if (anim.blinkLeft > 0.01f) {
                    val ex = (u - landmarks.leftEyeX) / (eyeRadiusX * 1.15f)
                    val ey = (v - (landmarks.leftEyeY - eyeRadiusY * 0.45f)) / (eyeRadiusY * 1.15f)
                    val distSq = ex * ex + ey * ey
                    if (distSq < 4.5f) {
                        val influence = exp(-distSq * 1.25f)
                        dy += eyeRadiusY * 1.05f * anim.blinkLeft * influence
                    }
                }
                if (anim.blinkRight > 0.01f) {
                    val ex = (u - landmarks.rightEyeX) / (eyeRadiusX * 1.15f)
                    val ey = (v - (landmarks.rightEyeY - eyeRadiusY * 0.45f)) / (eyeRadiusY * 1.15f)
                    val distSq = ex * ex + ey * ey
                    if (distSq < 4.5f) {
                        val influence = exp(-distSq * 1.25f)
                        dy += eyeRadiusY * 1.05f * anim.blinkRight * influence
                    }
                }

                // 2. Gentle Expressive Eyebrow Lift
                if (anim.eyebrowLift > 0.01f) {
                    val browY = landmarks.eyeCenterY - eyeRadiusY * 2.1f
                    val bx = (u - landmarks.faceCenterX) / (landmarks.eyeDistance * 0.95f)
                    val by = (v - browY) / (eyeRadiusY * 1.4f)
                    val distSq = bx * bx + by * by
                    if (distSq < 4.0f) {
                        dy -= browLiftNorm * exp(-distSq * 1.1f)
                    }
                }

                // 3. Mouth & Jaw Articulation (Tamil Viseme Lip Sync + Lower Jaw Drop)
                val mx = (u - landmarks.mouthCenterX) / (mouthHalfW * 1.45f)
                val my = (v - landmarks.mouthCenterY) / (jawSpanY * 1.15f)
                val mouthDistSq = mx * mx + my * my

                if (mouthDistSq < 6.5f) {
                    val radialWeight = exp(-mouthDistSq * 0.85f)

                    // Lower lip & chin drop smoothly downward
                    if (v >= landmarks.mouthCenterY - jawSpanY * 0.12f) {
                        val lowerMask = ((v - (landmarks.mouthCenterY - jawSpanY * 0.12f)) /
                            (jawSpanY * 0.55f)).coerceIn(0f, 1f)
                        val chinFalloff = exp(-(((v - landmarks.mouthCenterY) / (jawSpanY * 1.6f))
                            .let { it * it }) * 0.9f)
                        val horizFalloff = exp(-(mx * mx) * 0.85f)
                        dy += maxJawDropNorm * lowerMask * chinFalloff * horizFalloff
                    } else {
                        // Subtle upper lip lift on wide open vowels (அ/ஆ)
                        val upperDist = (landmarks.mouthCenterY - v) / (jawSpanY * 0.7f)
                        val upperWeight = exp(-(upperDist * upperDist) * 1.8f) * exp(-(mx * mx) * 1.2f)
                        dy -= maxUpperLipLiftNorm * upperWeight
                    }

                    // Horizontal width modulation (spread for இ/ஈ, purse inward for உ/ஊ/ஓ)
                    val horizDelta = (widthModNorm - roundingPullNorm + smileExpandNorm)
                    dx += (u - landmarks.mouthCenterX) * (horizDelta / mouthHalfW) * radialWeight * 0.65f
                }

                // 4. Warm Loving Duchenne Smile (mouth corners + subtle cheek elevation)
                if (anim.smileIntensity > 0.02f) {
                    val leftCornerX = landmarks.mouthCenterX - mouthHalfW * 0.92f
                    val rightCornerX = landmarks.mouthCenterX + mouthHalfW * 0.92f
                    val cornerRadiusX = mouthHalfW * 0.78f
                    val cornerRadiusY = jawSpanY * 0.85f

                    val lcx = (u - leftCornerX) / cornerRadiusX
                    val lcy = (v - landmarks.mouthCenterY) / cornerRadiusY
                    val lDistSq = lcx * lcx + lcy * lcy
                    if (lDistSq < 4.5f) {
                        val w = exp(-lDistSq * 1.15f)
                        dy -= smileLiftNorm * w
                        dx -= smileExpandNorm * 0.32f * w
                    }

                    val rcx = (u - rightCornerX) / cornerRadiusX
                    val rcy = (v - landmarks.mouthCenterY) / cornerRadiusY
                    val rDistSq = rcx * rcx + rcy * rcy
                    if (rDistSq < 4.5f) {
                        val w = exp(-rDistSq * 1.15f)
                        dy -= smileLiftNorm * w
                        dx += smileExpandNorm * 0.32f * w
                    }

                    // Subtle lower-eyelid cheek lift (eyes smiling warmly)
                    val cheekY = landmarks.eyeCenterY + eyeRadiusY * 1.9f
                    val chLx = (u - landmarks.leftEyeX) / (eyeRadiusX * 1.5f)
                    val chLy = (v - cheekY) / (eyeRadiusY * 1.4f)
                    val chLDistSq = chLx * chLx + chLy * chLy
                    if (chLDistSq < 4.0f) {
                        dy -= eyeRadiusY * 0.24f * anim.smileIntensity * exp(-chLDistSq * 1.2f)
                    }
                    val chRx = (u - landmarks.rightEyeX) / (eyeRadiusX * 1.5f)
                    val chRy = (v - cheekY) / (eyeRadiusY * 1.4f)
                    val chRDistSq = chRx * chRx + chRy * chRy
                    if (chRDistSq < 4.0f) {
                        dy -= eyeRadiusY * 0.24f * anim.smileIntensity * exp(-chRDistSq * 1.2f)
                    }
                }

                // 5. Spherical 3D Face-Turn Parallax (center of face leads slightly over hair/background)
                if (kotlin.math.abs(anim.headYawDeg) > 0.05f || kotlin.math.abs(anim.headPitchDeg) > 0.05f) {
                    val faceCenterY = (landmarks.eyeCenterY + landmarks.mouthCenterY) * 0.5f
                    val fx = (u - landmarks.faceCenterX) / (landmarks.eyeDistance * 1.45f)
                    val fy = (v - faceCenterY) / ((landmarks.chinY - landmarks.eyeCenterY) * 1.55f)
                    val fDistSq = fx * fx + fy * fy
                    if (fDistSq < 4.5f) {
                        val depthWeight = exp(-fDistSq * 0.95f)
                        dx += (anim.headYawDeg * 0.0024f) * depthWeight
                        dy += (anim.headPitchDeg * 0.0018f) * depthWeight
                    }
                }

                // 6. Gentle Chest/Shoulder Breathing Rhythm in lower third
                if (v > 0.56f) {
                    val chestFactor = ((v - 0.56f) / 0.44f).coerceIn(0f, 1f)
                    dy -= 0.0052f * anim.breathingPhase * chestFactor
                }

                verts[idx] = left + (u + dx) * width
                verts[idx + 1] = top + (v + dy) * height
                idx += 2
            }
        }
        return verts
    }

    /**
     * Renders the deformed mother photograph onto [canvas] with natural eyelid & mouth shading.
     */
    fun drawAnimatedPortrait(
        canvas: Canvas,
        bitmap: Bitmap,
        drawRect: RectF,
        landmarks: FacialLandmarks,
        anim: AvatarAnimationState
    ) {
        val deformedVerts = computeDeformedVertices(drawRect, landmarks, anim)

        // Draw GPU-accelerated deformed photograph preserving her exact facial identity
        canvas.drawBitmapMesh(
            bitmap,
            meshCols,
            meshRows,
            deformedVerts,
            0,
            null,
            0,
            meshPaint
        )

        // Subtle 3D golden-hour directional light sheen that shifts naturally with head motion
        drawDynamic3DLightSheen(canvas, drawRect, landmarks, anim)

        // Luminous living eye specular catchlights (fade out seamlessly when eyes blink)
        drawLivingEyeCatchlights(canvas, drawRect, landmarks, anim)

        // Blend subtle skin-matched eyelid fold during blinks to keep closed eyes organic
        drawEyelidShading(canvas, drawRect, landmarks, anim)

        // Warm rosy cheek blush during playful Talking Tom petting/love reactions
        if (anim.blushIntensity > 0.02f) {
            drawCheekBlushOverlay(canvas, drawRect, landmarks, anim.blushIntensity)
        }

        // Blend realistic inner oral cavity & warm shaded teeth/lips strictly when speaking
        if (anim.mouthOpenness > 0.045f) {
            drawOralCavityOverlay(canvas, drawRect, landmarks, anim)
        }
    }

    private fun drawDynamic3DLightSheen(
        canvas: Canvas,
        drawRect: RectF,
        landmarks: FacialLandmarks,
        anim: AvatarAnimationState
    ) {
        val w = drawRect.width()
        val h = drawRect.height()
        // Golden lamp light glides subtly across face/cheekbone as Amma turns her head or speaks
        val sheenX = drawRect.left + (landmarks.faceCenterX - 0.06f + anim.headYawDeg * 0.006f) * w
        val sheenY = drawRect.top + (landmarks.eyeCenterY + 0.02f + anim.headPitchDeg * 0.004f) * h
        val radius = (landmarks.eyeDistance * w * 1.45f).coerceIn(36f, w * 0.38f)
        val alpha = (20 + (anim.speakingEnergy * 18f).toInt() + (anim.breathingPhase * 4f).toInt())
            .coerceIn(10, 44)

        val warmGold = Color.rgb(255, 224, 178)
        lightSheenPaint.shader = RadialGradient(
            sheenX,
            sheenY,
            radius,
            intArrayOf(
                withAlpha(warmGold, alpha),
                withAlpha(warmGold, (alpha * 0.35f).toInt()),
                withAlpha(warmGold, 0)
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(sheenX, sheenY, radius, lightSheenPaint)
    }

    private fun drawLivingEyeCatchlights(
        canvas: Canvas,
        drawRect: RectF,
        landmarks: FacialLandmarks,
        anim: AvatarAnimationState
    ) {
        val w = drawRect.width()
        val h = drawRect.height()
        val eyeW = landmarks.eyeWidth * w
        val glintRadius = (eyeW * 0.055f).coerceIn(1.3f, 3.6f)
        val shiftX = anim.headYawDeg * 0.35f
        val shiftY = anim.headPitchDeg * 0.25f

        val leftOpen = (1f - anim.blinkLeft * 1.8f).coerceIn(0f, 1f)
        if (leftOpen > 0.1f) {
            val cx = drawRect.left + landmarks.leftEyeX * w - eyeW * 0.08f + shiftX
            val cy = drawRect.top + landmarks.leftEyeY * h - eyeW * 0.06f + shiftY
            catchlightPaint.color = Color.argb((leftOpen * 165f).toInt(), 255, 246, 232)
            canvas.drawCircle(cx, cy, glintRadius, catchlightPaint)
            catchlightPaint.color = Color.argb((leftOpen * 95f).toInt(), 255, 232, 196)
            canvas.drawCircle(cx + glintRadius * 1.5f, cy + glintRadius * 1.2f, glintRadius * 0.55f, catchlightPaint)
        }

        val rightOpen = (1f - anim.blinkRight * 1.8f).coerceIn(0f, 1f)
        if (rightOpen > 0.1f) {
            val cx = drawRect.left + landmarks.rightEyeX * w - eyeW * 0.08f + shiftX
            val cy = drawRect.top + landmarks.rightEyeY * h - eyeW * 0.06f + shiftY
            catchlightPaint.color = Color.argb((rightOpen * 165f).toInt(), 255, 246, 232)
            canvas.drawCircle(cx, cy, glintRadius, catchlightPaint)
            catchlightPaint.color = Color.argb((rightOpen * 95f).toInt(), 255, 232, 196)
            canvas.drawCircle(cx + glintRadius * 1.5f, cy + glintRadius * 1.2f, glintRadius * 0.55f, catchlightPaint)
        }
    }

    private fun drawCheekBlushOverlay(
        canvas: Canvas,
        drawRect: RectF,
        landmarks: FacialLandmarks,
        blushIntensity: Float
    ) {
        val w = drawRect.width()
        val h = drawRect.height()
        val cheekRadius = (landmarks.eyeDistance * w * 0.44f).coerceIn(14f, w * 0.16f)
        val cheekY = drawRect.top + (landmarks.eyeCenterY + (landmarks.mouthCenterY - landmarks.eyeCenterY) * 0.62f) * h
        val leftX = drawRect.left + (landmarks.leftEyeX - landmarks.eyeDistance * 0.14f) * w
        val rightX = drawRect.left + (landmarks.rightEyeX + landmarks.eyeDistance * 0.14f) * w
        val alpha = (blushIntensity.coerceIn(0f, 1f) * 95f).toInt()
        if (alpha <= 1) return

        val roseColor = Color.rgb(236, 102, 118)
        for (cx in floatArrayOf(leftX, rightX)) {
            blushPaint.shader = RadialGradient(
                cx,
                cheekY,
                cheekRadius,
                intArrayOf(
                    withAlpha(roseColor, alpha),
                    withAlpha(roseColor, (alpha * 0.45f).toInt()),
                    withAlpha(roseColor, 0)
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cheekY, cheekRadius, blushPaint)
        }
    }

    private fun drawEyelidShading(
        canvas: Canvas,
        drawRect: RectF,
        landmarks: FacialLandmarks,
        anim: AvatarAnimationState
    ) {
        val w = drawRect.width()
        val h = drawRect.height()
        val eyeW = landmarks.eyeWidth * w
        val eyeH = eyeW * 0.42f

        val lidColor = darkenColor(landmarks.skinToneArgb, 0.88f)
        val lashColor = darkenColor(landmarks.skinToneArgb, 0.28f)

        drawSingleEyelid(
            canvas = canvas,
            cx = drawRect.left + landmarks.leftEyeX * w,
            cy = drawRect.top + landmarks.leftEyeY * h,
            eyeW = eyeW,
            eyeH = eyeH,
            blink = anim.blinkLeft,
            lidColor = lidColor,
            lashColor = lashColor
        )
        drawSingleEyelid(
            canvas = canvas,
            cx = drawRect.left + landmarks.rightEyeX * w,
            cy = drawRect.top + landmarks.rightEyeY * h,
            eyeW = eyeW,
            eyeH = eyeH,
            blink = anim.blinkRight,
            lidColor = lidColor,
            lashColor = lashColor
        )
    }

    private fun drawSingleEyelid(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        eyeW: Float,
        eyeH: Float,
        blink: Float,
        lidColor: Int,
        lashColor: Int
    ) {
        if (blink <= 0.14f) return
        val alphaFactor = ((blink - 0.14f) / 0.86f).coerceIn(0f, 1f)
        val halfW = eyeW * 0.52f
        val lidDropY = cy - eyeH * 0.55f + eyeH * 1.15f * blink

        lidPath.reset()
        lidPath.moveTo(cx - halfW, cy + eyeH * 0.08f)
        lidPath.quadTo(cx, cy - eyeH * 0.88f, cx + halfW, cy + eyeH * 0.08f)
        lidPath.quadTo(cx, lidDropY + eyeH * 0.25f, cx - halfW, cy + eyeH * 0.08f)
        lidPath.close()

        eyelidPaint.color = withAlpha(lidColor, (alphaFactor * 205).toInt())
        canvas.drawPath(lidPath, eyelidPaint)

        // Soft curved eyelash line along the closing lid edge
        lashPaint.color = withAlpha(lashColor, (alphaFactor * 165).toInt())
        lashPaint.strokeWidth = (eyeH * 0.14f).coerceAtLeast(1.5f)
        lidPath.reset()
        lidPath.moveTo(cx - halfW * 0.92f, cy + eyeH * 0.06f)
        lidPath.quadTo(cx, lidDropY + eyeH * 0.16f, cx + halfW * 0.92f, cy + eyeH * 0.06f)
        canvas.drawPath(lidPath, lashPaint)
    }

    private fun drawOralCavityOverlay(
        canvas: Canvas,
        drawRect: RectF,
        landmarks: FacialLandmarks,
        anim: AvatarAnimationState
    ) {
        val w = drawRect.width()
        val h = drawRect.height()
        val cx = drawRect.left + landmarks.mouthCenterX * w
        val cy = drawRect.top + landmarks.mouthCenterY * h

        val widthScale = (1f + anim.mouthWidth * 0.22f - anim.lipRounding * 0.26f)
            .coerceIn(0.62f, 1.24f)
        val halfW = landmarks.mouthWidth * w * 0.44f * widthScale
        val openH = (landmarks.chinY - landmarks.mouthCenterY) * h * 0.42f * anim.mouthOpenness
        if (openH < 1.5f || halfW < 4f) return

        val cornerLift = openH * 0.22f * anim.smileIntensity
        val upperY = cy - openH * 0.24f
        val lowerY = cy + openH * 0.88f

        mouthPath.reset()
        mouthPath.moveTo(cx - halfW, cy - cornerLift)
        mouthPath.quadTo(cx, upperY, cx + halfW, cy - cornerLift)
        mouthPath.quadTo(cx, lowerY, cx - halfW, cy - cornerLift)
        mouthPath.close()

        // Warm deep shadow interior tinted from her actual lip/skin tone (never harsh pitch-black)
        val deepCavity = darkenColor(landmarks.lipToneArgb, 0.22f)
        val midCavity = darkenColor(landmarks.lipToneArgb, 0.38f)
        val cavityAlpha = ((anim.mouthOpenness - 0.04f) * 3.4f).coerceIn(0f, 0.88f)

        cavityPaint.shader = RadialGradient(
            cx,
            cy + openH * 0.20f,
            maxOf(halfW, openH) * 1.1f,
            intArrayOf(
                withAlpha(deepCavity, (cavityAlpha * 235).toInt()),
                withAlpha(midCavity, (cavityAlpha * 210).toInt()),
                withAlpha(landmarks.lipToneArgb, (cavityAlpha * 95).toInt())
            ),
            floatArrayOf(0f, 0.65f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(mouthPath, cavityPaint)

        // Subtle warm ivory upper-teeth glint when mouth opens cleanly on open vowels
        if (anim.mouthOpenness > 0.22f) {
            val teethAlpha = ((anim.mouthOpenness - 0.22f) * 1.7f).coerceIn(0f, 0.68f)
            val teethBottomY = upperY + (openH * 0.34f).coerceAtMost(halfW * 0.24f)
            canvas.save()
            canvas.clipPath(mouthPath)
            teethPath.reset()
            teethPath.moveTo(cx - halfW * 0.68f, upperY - 1f)
            teethPath.lineTo(cx + halfW * 0.68f, upperY - 1f)
            teethPath.quadTo(cx, teethBottomY + 2f, cx - halfW * 0.68f, upperY - 1f)
            teethPath.close()
            teethPaint.color = Color.argb((teethAlpha * 215).toInt(), 238, 228, 214)
            canvas.drawPath(teethPath, teethPaint)
            canvas.restore()
        }

        // Soft color-matched lip contour to blend seamlessly with the bitmap mesh edges
        lipRimPaint.color = withAlpha(darkenColor(landmarks.lipToneArgb, 0.86f), (cavityAlpha * 175).toInt())
        lipRimPaint.strokeWidth = (openH * 0.16f).coerceIn(1.5f, 4.5f)
        canvas.drawPath(mouthPath, lipRimPaint)
    }

    private fun darkenColor(color: Int, factor: Float): Int {
        val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    private fun withAlpha(color: Int, alpha: Int): Int {
        return Color.argb(
            alpha.coerceIn(0, 255),
            Color.red(color),
            Color.green(color),
            Color.blue(color)
        )
    }
}
