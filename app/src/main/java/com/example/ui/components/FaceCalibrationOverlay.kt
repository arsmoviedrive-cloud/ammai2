package com.example.ui.components

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FacialLandmarks
import com.example.ui.theme.DeepSandalwood
import com.example.ui.theme.HairlineOutline
import com.example.ui.theme.JasmineCream
import com.example.ui.theme.ListeningEmerald
import com.example.ui.theme.MarigoldGold
import com.example.ui.theme.SoftAmberGlow
import com.example.ui.theme.SoftIvory
import com.example.ui.theme.WarmGlassElevated
import com.example.ui.theme.WarmTaupe
import kotlin.math.roundToInt

/**
 * Interactive overlay enabling users to verify or drag the Left Eye, Right Eye, and Mouth
 * calibration pins directly on their uploaded mother's photograph for surgical blink & lip-sync alignment.
 */
@Composable
fun FaceCalibrationOverlay(
    bitmap: Bitmap?,
    landmarks: FacialLandmarks,
    isDetecting: Boolean,
    onLandmarksChange: (FacialLandmarks) -> Unit,
    onAutoDetect: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDone)

    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("face_calibration_overlay")
    ) {
        val canvasWidthPx = with(density) { maxWidth.toPx() }
        val canvasHeightPx = with(density) { maxHeight.toPx() }
        val drawRect = computePortraitCropRect(
            bitmapWidth = bitmap?.width ?: 1080,
            bitmapHeight = bitmap?.height ?: 1920,
            canvasWidth = canvasWidthPx,
            canvasHeight = canvasHeightPx
        )

        val leftEyePx = Offset(
            x = drawRect.left + landmarks.leftEyeX * drawRect.width(),
            y = drawRect.top + landmarks.leftEyeY * drawRect.height()
        )
        val rightEyePx = Offset(
            x = drawRect.left + landmarks.rightEyeX * drawRect.width(),
            y = drawRect.top + landmarks.rightEyeY * drawRect.height()
        )
        val mouthPx = Offset(
            x = drawRect.left + landmarks.mouthCenterX * drawRect.width(),
            y = drawRect.top + landmarks.mouthCenterY * drawRect.height()
        )

        // Subtle alignment triangle guides between eyes and mouth
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawLine(
                color = MarigoldGold.copy(alpha = 0.55f),
                start = leftEyePx,
                end = rightEyePx,
                strokeWidth = 2.dp.toPx()
            )
            drawLine(
                color = MarigoldGold.copy(alpha = 0.45f),
                start = leftEyePx,
                end = mouthPx,
                strokeWidth = 1.5.dp.toPx()
            )
            drawLine(
                color = MarigoldGold.copy(alpha = 0.45f),
                start = rightEyePx,
                end = mouthPx,
                strokeWidth = 1.5.dp.toPx()
            )
        }

        // Draggable Left Eye Pin
        CalibrationPin(
            centerPx = leftEyePx,
            label = "L Eye",
            color = ListeningEmerald,
            tag = "calibration_pin_left_eye",
            onDragDelta = { delta ->
                val newX = ((leftEyePx.x + delta.x - drawRect.left) / drawRect.width())
                    .coerceIn(0.10f, 0.85f)
                val newY = ((leftEyePx.y + delta.y - drawRect.top) / drawRect.height())
                    .coerceIn(0.10f, 0.80f)
                onLandmarksChange(landmarks.copy(leftEyeX = newX, leftEyeY = newY))
            }
        )

        // Draggable Right Eye Pin
        CalibrationPin(
            centerPx = rightEyePx,
            label = "R Eye",
            color = ListeningEmerald,
            tag = "calibration_pin_right_eye",
            onDragDelta = { delta ->
                val newX = ((rightEyePx.x + delta.x - drawRect.left) / drawRect.width())
                    .coerceIn(0.15f, 0.90f)
                val newY = ((rightEyePx.y + delta.y - drawRect.top) / drawRect.height())
                    .coerceIn(0.10f, 0.80f)
                onLandmarksChange(landmarks.copy(rightEyeX = newX, rightEyeY = newY))
            }
        )

        // Draggable Mouth Pin (also shifts chin proportionally)
        CalibrationPin(
            centerPx = mouthPx,
            label = "Lips",
            color = MarigoldGold,
            tag = "calibration_pin_mouth",
            onDragDelta = { delta ->
                val newX = ((mouthPx.x + delta.x - drawRect.left) / drawRect.width())
                    .coerceIn(0.12f, 0.88f)
                val newY = ((mouthPx.y + delta.y - drawRect.top) / drawRect.height())
                    .coerceIn(0.18f, 0.90f)
                val chinOffset = (landmarks.chinY - landmarks.mouthCenterY).coerceIn(0.03f, 0.12f)
                onLandmarksChange(
                    landmarks.copy(
                        mouthCenterX = newX,
                        mouthCenterY = newY,
                        chinY = (newY + chinOffset).coerceAtMost(0.97f)
                    )
                )
            }
        )

        // Top Instruction Card
        Surface(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .widthIn(max = 520.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = WarmGlassElevated,
            border = BorderStroke(1.dp, HairlineOutline)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.calibration_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = SoftAmberGlow
                )
                Text(
                    text = stringResource(R.string.calibration_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = SoftIvory
                )
            }
        }

        // Bottom Actions Bar
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 16.dp)
                .widthIn(max = 520.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            color = WarmGlassElevated,
            border = BorderStroke(1.dp, HairlineOutline)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onAutoDetect,
                    enabled = !isDetecting,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("calibration_auto_detect_button"),
                    shape = RoundedCornerShape(25.dp),
                    border = BorderStroke(1.dp, HairlineOutline)
                ) {
                    if (isDetecting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MarigoldGold
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.AutoFixHigh,
                            contentDescription = null,
                            tint = SoftAmberGlow,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.calibration_auto_detect),
                        style = MaterialTheme.typography.labelLarge,
                        color = JasmineCream
                    )
                }

                Button(
                    onClick = onDone,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("calibration_done_button"),
                    shape = RoundedCornerShape(25.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MarigoldGold,
                        contentColor = DeepSandalwood
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.calibration_done),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun CalibrationPin(
    centerPx: Offset,
    label: String,
    color: Color,
    tag: String,
    onDragDelta: (Offset) -> Unit
) {
    val pinSize = 52.dp
    val halfPx = with(LocalDensity.current) { (pinSize / 2).toPx() }

    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    x = (centerPx.x - halfPx).roundToInt(),
                    y = (centerPx.y - halfPx).roundToInt()
                )
            }
            .size(pinSize)
            .pointerInput(tag) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onDragDelta(dragAmount)
                }
            }
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(34.dp)) {
            drawCircle(
                color = color.copy(alpha = 0.25f),
                radius = size.minDimension * 0.5f
            )
            drawCircle(
                color = color,
                radius = size.minDimension * 0.45f,
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                color = color,
                radius = 3.dp.toPx()
            )
        }
        Surface(
            modifier = Modifier.offset(y = (-24).dp),
            shape = CircleShape,
            color = DeepSandalwood.copy(alpha = 0.85f),
            border = BorderStroke(0.5.dp, color.copy(alpha = 0.7f))
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = WarmTaupe,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
            )
        }
    }
}
