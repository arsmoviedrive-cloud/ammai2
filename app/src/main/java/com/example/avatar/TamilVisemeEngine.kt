package com.example.avatar

import com.example.data.VisemeShape
import java.util.ArrayDeque

/**
 * Synchronized Tamil (Unicode U+0B80..U+0BFF) and English phoneme-to-viseme engine.
 * Combines live streaming transcript characters with real-time PCM audio energy & spectral
 * balance to produce anatomically natural lip shapes for spoken Chennai Tamil and English.
 */
class TamilVisemeEngine {

    private val visemeQueue = ArrayDeque<VisemeShape>()
    private var currentTextViseme = VisemeShape()
    private var visemeHoldTimerSec = 0f

    @Synchronized
    fun enqueueTranscriptDelta(textDelta: String) {
        if (textDelta.isBlank()) return
        for (ch in textDelta) {
            val shape = mapCharToViseme(ch)
            if (shape != null) {
                // Prevent unbounded queue buildup during fast streaming bursts
                if (visemeQueue.size < 48) {
                    visemeQueue.addLast(shape)
                }
            }
        }
    }

    @Synchronized
    fun reset() {
        visemeQueue.clear()
        currentTextViseme = VisemeShape()
        visemeHoldTimerSec = 0f
    }

    /**
     * Advances the viseme timeline by [deltaSec] and blends the Tamil/English phonetic viseme
     * with live PCM [audioMetrics] so lip motion never drifts from actual spoken sound.
     */
    @Synchronized
    fun computeBlendedViseme(
        deltaSec: Float,
        audioMetrics: AudioFrameMetrics,
        isSpeaking: Boolean,
        expressiveness: Float = 1.0f
    ): VisemeShape {
        if (!isSpeaking || audioMetrics.rmsNormalized < 0.03f) {
            if (!isSpeaking) {
                visemeQueue.clear()
                currentTextViseme = VisemeShape()
            }
            return VisemeShape()
        }

        visemeHoldTimerSec -= deltaSec
        if (visemeHoldTimerSec <= 0f && visemeQueue.isNotEmpty()) {
            currentTextViseme = visemeQueue.removeFirst()
            // Pace syllable progression faster when queue has backlog
            visemeHoldTimerSec = when {
                visemeQueue.size > 16 -> 0.045f
                visemeQueue.size > 6 -> 0.068f
                else -> 0.095f
            }
        }

        val energy = audioMetrics.rmsNormalized
        val zcr = audioMetrics.zeroCrossingRate // high = sibilants/consonants, low = open vowels

        // Pure acoustic viseme estimate derived directly from live 24kHz PCM audio
        val acousticOpenness = (energy * (1.15f - zcr * 0.55f)).coerceIn(0f, 1f)
        val acousticWidth = ((zcr - 0.38f) * 1.4f * energy).coerceIn(-0.45f, 0.7f)
        val acousticRounding = ((0.42f - zcr).coerceAtLeast(0f) * 1.3f * energy).coerceIn(0f, 0.65f)
        val acousticJaw = (acousticOpenness * 0.88f).coerceIn(0f, 1f)

        val hasPhoneticCue = currentTextViseme.openness > 0.01f ||
            currentTextViseme.lipPress > 0.5f ||
            currentTextViseme.rounding > 0.1f ||
            visemeQueue.isNotEmpty()

        // Blend acoustic ground truth (always 100% synced to real sound) with Tamil phonetic shape
        val openness: Float
        val width: Float
        val rounding: Float
        val jawDrop: Float
        val lipPress: Float

        if (hasPhoneticCue) {
            val bilabialDamp = 1f - currentTextViseme.lipPress * 0.72f
            openness = ((acousticOpenness * 0.62f + currentTextViseme.openness * energy * 0.48f) *
                bilabialDamp * expressiveness).coerceIn(0f, 1f)
            width = ((acousticWidth * 0.4f + currentTextViseme.width * 0.6f) * expressiveness)
                .coerceIn(-0.85f, 0.9f)
            rounding = ((acousticRounding * 0.4f + currentTextViseme.rounding * 0.6f) * expressiveness)
                .coerceIn(0f, 0.9f)
            jawDrop = ((acousticJaw * 0.65f + currentTextViseme.jawDrop * energy * 0.45f) *
                bilabialDamp * expressiveness).coerceIn(0f, 1f)
            lipPress = currentTextViseme.lipPress
        } else {
            openness = (acousticOpenness * expressiveness).coerceIn(0f, 1f)
            width = (acousticWidth * expressiveness).coerceIn(-0.8f, 0.85f)
            rounding = (acousticRounding * expressiveness).coerceIn(0f, 0.85f)
            jawDrop = (acousticJaw * expressiveness).coerceIn(0f, 1f)
            lipPress = 0f
        }

        return VisemeShape(
            openness = openness,
            width = width,
            rounding = rounding,
            jawDrop = jawDrop,
            lipPress = lipPress
        )
    }

    companion object {
        /**
         * Maps a single Tamil Unicode character or English letter to its canonical viseme shape.
         */
        fun mapCharToViseme(ch: Char): VisemeShape? {
            return when (ch) {
                // Wide open Tamil vowels: அ, ஆ, ா (aa sign)
                'அ', 'ஆ', '\u0BBE' -> VisemeShape(
                    openness = 0.92f, width = 0.12f, rounding = 0.05f, jawDrop = 0.90f
                )

                // Spread smile Tamil vowels: இ, ஈ, ி, ீ
                'இ', 'ஈ', '\u0BBF', '\u0BC0' -> VisemeShape(
                    openness = 0.36f, width = 0.78f, rounding = 0f, jawDrop = 0.30f
                )

                // Rounded lip Tamil vowels: உ, ஊ, ு, ூ
                'உ', 'ஊ', '\u0BC1', '\u0BC2' -> VisemeShape(
                    openness = 0.34f, width = -0.68f, rounding = 0.90f, jawDrop = 0.32f
                )

                // Mid-front Tamil vowels: எ, ஏ, ஐ, ெ, ே, ை
                'எ', 'ஏ', 'ஐ', '\u0BC6', '\u0BC7', '\u0BC8' -> VisemeShape(
                    openness = 0.60f, width = 0.48f, rounding = 0f, jawDrop = 0.56f
                )

                // Rounded open-mid Tamil vowels: ஒ, ஓ, ஔ, ொ, ோ, ௌ
                'ஒ', 'ஓ', 'ஔ', '\u0BCA', '\u0BCB', '\u0BCC' -> VisemeShape(
                    openness = 0.64f, width = -0.52f, rounding = 0.82f, jawDrop = 0.62f
                )

                // Tamil bilabials & labiodental: ப, ம, வ (brief lip press!)
                'ப', 'ம', 'வ' -> VisemeShape(
                    openness = 0.12f, width = -0.05f, rounding = 0.10f, jawDrop = 0.10f, lipPress = 0.92f
                )

                // Tamil dentals, alveolars, retroflexes: த, ந, ன, ட, ண, ல, ள, ழ, ர, ற
                'த', 'ந', 'ன', 'ட', 'ண', 'ல', 'ள', 'ழ', 'ர', 'ற' -> VisemeShape(
                    openness = 0.52f, width = 0.16f, rounding = 0.08f, jawDrop = 0.48f
                )

                // Tamil velars, palatals, sibilants: க, ங, ச, ஞ, ய, ஸ, ஷ, ஹ, ஜ
                'க', 'ங', 'ச', 'ஞ', 'ய', 'ஸ', 'ஷ', 'ஹ', 'ஜ' -> VisemeShape(
                    openness = 0.46f, width = 0.32f, rounding = 0.05f, jawDrop = 0.42f
                )

                // Tamil virama / pulli (consonant cluster closure)
                '\u0BCD' -> VisemeShape(
                    openness = 0.18f, width = 0.05f, rounding = 0f, jawDrop = 0.14f
                )

                // English vowels & consonants
                'a', 'A' -> VisemeShape(openness = 0.88f, width = 0.18f, jawDrop = 0.85f)
                'e', 'E' -> VisemeShape(openness = 0.54f, width = 0.52f, jawDrop = 0.48f)
                'i', 'I', 'y', 'Y' -> VisemeShape(openness = 0.35f, width = 0.72f, jawDrop = 0.28f)
                'o', 'O' -> VisemeShape(openness = 0.62f, width = -0.50f, rounding = 0.82f, jawDrop = 0.60f)
                'u', 'U', 'w', 'W' -> VisemeShape(openness = 0.32f, width = -0.68f, rounding = 0.90f, jawDrop = 0.30f)
                'p', 'P', 'b', 'B', 'm', 'M' -> VisemeShape(
                    openness = 0.10f, width = -0.05f, jawDrop = 0.08f, lipPress = 0.92f
                )
                'f', 'F', 'v', 'V' -> VisemeShape(
                    openness = 0.22f, width = 0.22f, jawDrop = 0.18f, lipPress = 0.55f
                )
                's', 'S', 'z', 'Z', 'c', 'C' -> VisemeShape(
                    openness = 0.28f, width = 0.58f, jawDrop = 0.24f
                )
                't', 'T', 'd', 'D', 'n', 'N', 'l', 'L', 'r', 'R', 'k', 'K', 'g', 'G', 'h', 'H', 'j', 'J' ->
                    VisemeShape(openness = 0.48f, width = 0.16f, jawDrop = 0.44f)

                // Natural micro-pause on punctuation or spaces
                ' ', ',', '.', '!', '?', '—' -> VisemeShape(openness = 0.08f, jawDrop = 0.06f)
                else -> null
            }
        }
    }
}
