package com.example.avatar

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PointF
import android.media.FaceDetector
import android.util.Log
import com.example.data.FacialLandmarks
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.roundToInt

private const val TAG = "FacialLandmarkDetector"

/**
 * Detects normalized facial coordinates (left eye, right eye, mouth center/width, chin)
 * and samples natural skin & lip colors from any uploaded mother photograph so the
 * real-time mesh animator locks accurately onto her exact facial identity.
 */
class FacialLandmarkDetector {

    private val landmarkSchema = Schema.obj(
        properties = mapOf(
            "faceFound" to Schema.boolean(description = "True if a human face is clearly visible"),
            "leftEyeX" to Schema.double(description = "Viewer-left eye center X normalized 0.0 to 1.0"),
            "leftEyeY" to Schema.double(description = "Viewer-left eye center Y normalized 0.0 to 1.0"),
            "rightEyeX" to Schema.double(description = "Viewer-right eye center X normalized 0.0 to 1.0"),
            "rightEyeY" to Schema.double(description = "Viewer-right eye center Y normalized 0.0 to 1.0"),
            "eyeWidth" to Schema.double(description = "Single eye horizontal width normalized 0.03 to 0.18"),
            "mouthCenterX" to Schema.double(description = "Mouth center X normalized 0.0 to 1.0"),
            "mouthCenterY" to Schema.double(description = "Mouth center Y (where lips meet) normalized 0.0 to 1.0"),
            "mouthWidth" to Schema.double(description = "Mouth horizontal width normalized 0.06 to 0.30"),
            "chinY" to Schema.double(description = "Bottom of chin Y normalized 0.0 to 1.0")
        )
    )

    private val visionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                temperature = 0.1f
                responseMimeType = "application/json"
                responseSchema = landmarkSchema
            }
        )
    }

    /**
     * Detects facial landmarks on [bitmap], first trying high-precision Gemini 3.8 Flash Vision
     * structured JSON detection, then falling back to Android's on-device FaceDetector so
     * uploaded portraits always animate accurately even offline.
     */
    suspend fun detectLandmarks(bitmap: Bitmap): FacialLandmarks = withContext(Dispatchers.Default) {
        val aiResult = runCatching { detectWithGeminiVision(bitmap) }
            .onFailure { e ->
                if (e is CancellationException) throw e
                Log.w(TAG, "Gemini Vision landmark detection unavailable, using on-device FaceDetector", e)
            }
            .getOrNull()

        val baseLandmarks = aiResult ?: detectWithAndroidFaceDetector(bitmap) ?: FacialLandmarks()
        sampleColorsFromBitmap(bitmap, baseLandmarks)
    }

    private suspend fun detectWithGeminiVision(bitmap: Bitmap): FacialLandmarks? {
        val scaled = scaleDownForVision(bitmap, maxSide = 768)
        val prompt = """
            Locate the primary human face in this portrait photograph with high precision.
            Return normalized coordinates in [0.0, 1.0] where (0,0) is top-left and (1,1) is bottom-right.
            - leftEyeX, leftEyeY: center of the eye on the viewer's LEFT side of the image.
            - rightEyeX, rightEyeY: center of the eye on the viewer's RIGHT side of the image.
            - mouthCenterX, mouthCenterY: exact center where the upper and lower lips meet.
            - eyeWidth: width of one eye as a fraction of image width.
            - mouthWidth: corner-to-corner width of the mouth as a fraction of image width.
            - chinY: bottom edge of the chin as a fraction of image height.
        """.trimIndent()

        val response = withTimeout(30_000L) {
            visionModel.generateContent(
                content {
                    image(scaled)
                    text(prompt)
                }
            )
        }
        val jsonText = response.text ?: return null
        val json = JSONObject(jsonText)
        if (!json.optBoolean("faceFound", false)) return null

        val lx = json.optDouble("leftEyeX", 0.45).toFloat().coerceIn(0.15f, 0.80f)
        val ly = json.optDouble("leftEyeY", 0.41).toFloat().coerceIn(0.12f, 0.78f)
        val rx = json.optDouble("rightEyeX", 0.56).toFloat().coerceIn(0.20f, 0.88f)
        val ry = json.optDouble("rightEyeY", 0.41).toFloat().coerceIn(0.12f, 0.78f)

        // Ensure leftEyeX < rightEyeX
        val orderedLeftX = minOf(lx, rx)
        val orderedRightX = maxOf(lx, rx)
        val orderedLeftY = if (lx <= rx) ly else ry
        val orderedRightY = if (lx <= rx) ry else ly
        val eyeDist = (orderedRightX - orderedLeftX).coerceAtLeast(0.06f)

        val mx = json.optDouble("mouthCenterX", ((orderedLeftX + orderedRightX) / 2.0))
            .toFloat().coerceIn(0.15f, 0.85f)
        val my = json.optDouble("mouthCenterY", ((orderedLeftY + orderedRightY) / 2.0 + eyeDist * 0.65))
            .toFloat().coerceIn(maxOf(orderedLeftY, orderedRightY) + 0.03f, 0.90f)
        val ew = json.optDouble("eyeWidth", eyeDist * 0.48).toFloat().coerceIn(0.035f, 0.16f)
        val mw = json.optDouble("mouthWidth", eyeDist * 1.05).toFloat().coerceIn(0.06f, 0.28f)
        val cy = json.optDouble("chinY", my + eyeDist * 0.45).toFloat().coerceIn(my + 0.025f, 0.97f)

        return FacialLandmarks(
            leftEyeX = orderedLeftX,
            leftEyeY = orderedLeftY,
            rightEyeX = orderedRightX,
            rightEyeY = orderedRightY,
            eyeWidth = ew,
            mouthCenterX = mx,
            mouthCenterY = my,
            mouthWidth = mw,
            chinY = cy,
            isAiDetected = true
        )
    }

    /**
     * Fast on-device face detection fallback using Android's FaceDetector + facial anthropometry.
     */
    fun detectWithAndroidFaceDetector(bitmap: Bitmap): FacialLandmarks? {
        return runCatching {
            val scaled = scaleDownForVision(bitmap, maxSide = 640)
            // FaceDetector requires even width and RGB_565
            val evenWidth = (scaled.width and 1.inv()).coerceAtLeast(2)
            val rgb565 = Bitmap.createBitmap(evenWidth, scaled.height, Bitmap.Config.RGB_565)
            val canvas = android.graphics.Canvas(rgb565)
            canvas.drawBitmap(scaled, 0f, 0f, null)

            val faces = arrayOfNulls<FaceDetector.Face>(1)
            val count = FaceDetector(rgb565.width, rgb565.height, 1).findFaces(rgb565, faces)
            val face = if (count > 0) faces[0] else null
            rgb565.recycle()

            if (face == null) return null

            val midPoint = PointF()
            face.getMidPoint(midPoint)
            val eyeDistPx = face.eyesDistance()

            val w = evenWidth.toFloat()
            val h = scaled.height.toFloat()

            val leftEyeX = ((midPoint.x - eyeDistPx * 0.5f) / w).coerceIn(0.15f, 0.82f)
            val rightEyeX = ((midPoint.x + eyeDistPx * 0.5f) / w).coerceIn(0.18f, 0.85f)
            val eyeY = (midPoint.y / h).coerceIn(0.12f, 0.75f)
            val mouthX = (midPoint.x / w).coerceIn(0.18f, 0.82f)
            // Standard anthropometric eye-to-mouth vertical distance ≈ 1.06 * inter-ocular distance
            val mouthY = ((midPoint.y + eyeDistPx * 1.05f) / h).coerceIn(eyeY + 0.04f, 0.88f)
            val chinY = ((midPoint.y + eyeDistPx * 1.65f) / h).coerceIn(mouthY + 0.03f, 0.96f)
            val eyeWidthNorm = (eyeDistPx * 0.48f / w).coerceIn(0.035f, 0.16f)
            val mouthWidthNorm = (eyeDistPx * 1.02f / w).coerceIn(0.06f, 0.28f)

            FacialLandmarks(
                leftEyeX = leftEyeX,
                leftEyeY = eyeY,
                rightEyeX = rightEyeX,
                rightEyeY = eyeY,
                eyeWidth = eyeWidthNorm,
                mouthCenterX = mouthX,
                mouthCenterY = mouthY,
                mouthWidth = mouthWidthNorm,
                chinY = chinY,
                isAiDetected = false
            )
        }.getOrNull()
    }

    /**
     * Samples eyelid skin tone and lip tone directly from the mother's photograph so
     * blinking eyelid shading and inner lip transitions blend invisibly with her real skin.
     */
    fun sampleColorsFromBitmap(bitmap: Bitmap, landmarks: FacialLandmarks): FacialLandmarks {
        val skinColor = sampleAverageColor(
            bitmap = bitmap,
            normX = (landmarks.leftEyeX + landmarks.rightEyeX) * 0.5f,
            normY = (landmarks.eyeCenterY - landmarks.eyeWidth * 0.35f).coerceIn(0.05f, 0.95f)
        )
        val lipColor = sampleAverageColor(
            bitmap = bitmap,
            normX = landmarks.mouthCenterX,
            normY = landmarks.mouthCenterY
        )
        return landmarks.copy(
            skinToneArgb = skinColor,
            lipToneArgb = lipColor
        )
    }

    private fun sampleAverageColor(bitmap: Bitmap, normX: Float, normY: Float): Int {
        val cx = (normX * bitmap.width).roundToInt().coerceIn(2, (bitmap.width - 3).coerceAtLeast(2))
        val cy = (normY * bitmap.height).roundToInt().coerceIn(2, (bitmap.height - 3).coerceAtLeast(2))
        var rSum = 0
        var gSum = 0
        var bSum = 0
        var count = 0
        for (dy in -2..2) {
            for (dx in -2..2) {
                val px = (cx + dx).coerceIn(0, bitmap.width - 1)
                val py = (cy + dy).coerceIn(0, bitmap.height - 1)
                val pixel = bitmap.getPixel(px, py)
                rSum += Color.red(pixel)
                gSum += Color.green(pixel)
                bSum += Color.blue(pixel)
                count++
            }
        }
        return if (count > 0) Color.rgb(rSum / count, gSum / count, bSum / count) else Color.rgb(156, 110, 82)
    }

    private fun scaleDownForVision(bitmap: Bitmap, maxSide: Int): Bitmap {
        val largest = maxOf(bitmap.width, bitmap.height)
        if (largest <= maxSide) return bitmap
        val ratio = maxSide.toFloat() / largest.toFloat()
        val targetW = (bitmap.width * ratio).roundToInt().coerceAtLeast(2)
        val targetH = (bitmap.height * ratio).roundToInt().coerceAtLeast(2)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }
}
