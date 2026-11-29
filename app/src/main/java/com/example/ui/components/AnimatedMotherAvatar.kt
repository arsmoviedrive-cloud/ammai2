package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.R
import com.example.avatar.PortraitMeshRenderer
import com.example.data.AvatarAnimationState
import com.example.data.CallConnectionState
import com.example.data.FacialLandmarks
import com.example.ui.theme.DeepSandalwood
import com.example.ui.theme.ListeningEmerald
import com.example.ui.theme.MarigoldGold
import com.example.ui.theme.SoftAmberGlow

/**
 * Computes the exact center-cropped destination rectangle [RectF] used to render [bitmapWidth]x[bitmapHeight]
 * inside a canvas of [canvasWidth]x[canvasHeight], matching ContentScale.Crop biased gently upward so
 * a mother's head and face stay framed clearly above the bottom controls.
 */
fun computePortraitCropRect(
    bitmapWidth: Int,
    bitmapHeight: Int,
    canvasWidth: Float,
    canvasHeight: Float
): RectF {
    if (bitmapWidth <= 0 || bitmapHeight <= 0 || canvasWidth <= 0f || canvasHeight <= 0f) {
        return RectF(0f, 0f, canvasWidth, canvasHeight)
    }
    val bmpRatio = bitmapWidth.toFloat() / bitmapHeight.toFloat()
    val canvasRatio = canvasWidth / canvasHeight

    val drawW: Float
    val drawH: Float
    if (bmpRatio > canvasRatio) {
        drawH = canvasHeight
        drawW = canvasHeight * bmpRatio
    } else {
        drawW = canvasWidth
        drawH = canvasWidth / bmpRatio
    }
    val left = (canvasWidth - drawW) * 0.5f
    // Slight upward framing bias (38% instead of 50%) keeps eyes & lips comfortably centered above HUD
    val top = (canvasHeight - drawH) * 0.38f
    return RectF(left, top, left + drawW, top + drawH)
}

/**
 * Full-screen live photorealistic mother avatar rendered with a 60 FPS GPU-deformable facial mesh,
 * subtle 3D head motion, natural eyelid blinking, warm maternal smile, and synchronized Tamil lip-sync.
 */
@Composable
fun AnimatedMotherAvatar(
    bitmap: Bitmap?,
    landmarks: FacialLandmarks,
    animState: AvatarAnimationState,
    connectionState: CallConnectionState,
    isCalibrationMode: Boolean,
    onAvatarTap: (normX: Float, normY: Float) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val meshRenderer = remember { PortraitMeshRenderer() }
    val avatarDesc = stringResource(R.string.avatar_content_description)
    val latestOnTap by rememberUpdatedState(onAvatarTap)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DeepSandalwood)
            .testTag("mother_avatar_canvas")
            .semantics { contentDescription = avatarDesc }
            .pointerInput(bitmap, isCalibrationMode) {
                if (!isCalibrationMode) {
                    detectTapGestures { tapOffset ->
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        if (bitmap != null && !bitmap.isRecycled) {
                            val drawRect = computePortraitCropRect(
                                bitmapWidth = bitmap.width,
                                bitmapHeight = bitmap.height,
                                canvasWidth = w,
                                canvasHeight = h
                            )
                            val normX = ((tapOffset.x - drawRect.left) / drawRect.width().coerceAtLeast(1f))
                                .coerceIn(0f, 1f)
                            val normY = ((tapOffset.y - drawRect.top) / drawRect.height().coerceAtLeast(1f))
                                .coerceIn(0f, 1f)
                            latestOnTap(normX, normY)
                        } else {
                            latestOnTap((tapOffset.x / w).coerceIn(0f, 1f), (tapOffset.y / h).coerceIn(0f, 1f))
                        }
                    }
                }
            }
    ) {
        // 1. Live GPU-Deformed Mother Avatar with Living 3D Perspective Head Motion & Parallax
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (!isCalibrationMode) {
                        // Rich 3D camera perspective for natural living head turn, nod, and breathing
                        cameraDistance = 14.5f * density
                        rotationX = animState.headPitchDeg * 1.15f
                        rotationY = animState.headYawDeg * 1.22f
                        rotationZ = animState.headTiltDeg
                        // Slight zoom prevents edge gaps during 3D parallax + gentle breath + touch bounce
                        val breathScale = (1.055f + animState.breathingPhase * 0.006f) * animState.scaleBounce
                        scaleX = breathScale
                        scaleY = breathScale
                        translationX = animState.headYawDeg * 0.85f * density
                        translationY = -animState.breathingPhase * 2.8f * density
                    }
                }
        ) {
            if (bitmap != null && !bitmap.isRecycled) {
                val drawRect = computePortraitCropRect(
                    bitmapWidth = bitmap.width,
                    bitmapHeight = bitmap.height,
                    canvasWidth = size.width,
                    canvasHeight = size.height
                )
                drawIntoCanvas { canvas ->
                    meshRenderer.drawAnimatedPortrait(
                        canvas = canvas.nativeCanvas,
                        bitmap = bitmap,
                        drawRect = drawRect,
                        landmarks = landmarks,
                        anim = if (isCalibrationMode) AvatarAnimationState(smileIntensity = 0f) else animState
                    )
                }
            }
        }

        // 2. Cinematic Golden-Hour Scrim, Living Lamp Bokeh Flicker & Reactive Voice Aura
        if (!isCalibrationMode) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Soft living golden-hour kuthuvilakku lamp warmth pulsing gently in background left
                val lampPulse = (0.09f + (animState.breathingPhase * 0.5f + 0.5f) * 0.05f +
                    animState.speakingEnergy * 0.06f).coerceIn(0.06f, 0.22f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            MarigoldGold.copy(alpha = lampPulse),
                            SoftAmberGlow.copy(alpha = lampPulse * 0.35f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.14f, size.height * 0.34f),
                        radius = size.width * 0.42f
                    ),
                    center = Offset(size.width * 0.14f, size.height * 0.34f),
                    radius = size.width * 0.42f
                )

                // Top scrim for crisp status bar & top action controls
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to DeepSandalwood.copy(alpha = 0.68f),
                        0.16f to DeepSandalwood.copy(alpha = 0.24f),
                        0.32f to Color.Transparent
                    )
                )

                // Bottom scrim for effortless Tamil transcript & control dock contrast
                drawRect(
                    brush = Brush.verticalGradient(
                        0.50f to Color.Transparent,
                        0.74f to DeepSandalwood.copy(alpha = 0.60f),
                        1.0f to DeepSandalwood.copy(alpha = 0.92f)
                    )
                )

                // Warm ambient golden-hour rim halo responding to Amma's live voice or user mic
                val auraAlpha = when {
                    connectionState == CallConnectionState.SPEAKING || animState.speakingEnergy > 0.05f ->
                        (0.14f + animState.speakingEnergy * 0.24f).coerceIn(0.12f, 0.38f)
                    connectionState == CallConnectionState.LISTENING ->
                        (0.08f + animState.listeningEnergy * 0.18f).coerceIn(0.06f, 0.28f)
                    else -> 0.06f
                }
                val auraColor = when {
                    connectionState == CallConnectionState.SPEAKING || animState.speakingEnergy > 0.05f -> MarigoldGold
                    connectionState == CallConnectionState.LISTENING -> ListeningEmerald
                    else -> SoftAmberGlow
                }

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            auraColor.copy(alpha = auraAlpha),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.92f),
                        radius = size.width * 0.85f
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.92f),
                    radius = size.width * 0.85f
                )
            }
        }
    }
}
