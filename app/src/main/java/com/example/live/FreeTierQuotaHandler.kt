package com.example.live

import androidx.compose.runtime.Immutable

/**
 * Classifies Gemini / Firebase AI Logic runtime errors so the app always surfaces
 * friendly, transparent ₹0 free-tier messages without ever triggering paid billing.
 */
enum class FreeTierErrorKind {
    QUOTA_EXHAUSTED,
    MODEL_UNAVAILABLE,
    BILLING_REQUIRED,
    NETWORK_OR_TIMEOUT,
    GENERIC
}

@Immutable
data class FreeTierErrorClassification(
    val kind: FreeTierErrorKind,
    val userMessage: String,
    val suggestLocalVoiceFallback: Boolean
)

/**
 * Registry of ₹0 free-tier models and transparent limitations disclosed to the user.
 */
object FreeTierModelRegistry {
    const val GEMINI_LIVE_FREE_MODEL = "gemini-3.1-flash-live-preview"
    const val GEMINI_TEXT_FREE_MODEL = "gemini-3.8-flash"

    /**
     * Explicit list of free-tier limitations disclosed transparently in Settings.
     */
    val FREE_TIER_LIMITATIONS: List<String> = listOf(
        "AI uses Firebase AI Logic Gemini free tier ($GEMINI_LIVE_FREE_MODEL / $GEMINI_TEXT_FREE_MODEL) with Firebase App Check, no embedded secret API keys, and no automatic paid billing; daily and per-minute quotas are controlled by Google.",
        "Voice & Privacy: Uses a natural supported AI or local Tamil female voice (never clones a real human voice). Microphone audio is streamed live in memory only and is never saved to device storage by default.",
        "Free local Tamil voice uses Android's on-device TextToSpeech engine and automatically prefers an installed open-source Piper Tamil voice (e.g., Rasa Female) when available on your phone.",
        "3D GLB rendering uses free local Google Filament on-device. Creating a custom 3D model from a photograph with Blender or TripoSR requires a computer; on Android-only devices, the 2.5D animated mother portrait works immediately at ₹0 cost."
    )
}

/**
 * Translates raw Gemini / network exceptions into friendly Tamil + English guidance
 * whenever free-tier limits or model availability issues occur.
 */
object FreeTierQuotaHandler {

    fun classify(rawMessage: String?): FreeTierErrorClassification {
        val msg = rawMessage?.trim().orEmpty()
        val lower = msg.lowercase()

        return when {
            lower.contains("429") ||
                lower.contains("resource_exhausted") ||
                lower.contains("resource exhausted") ||
                lower.contains("quota") ||
                lower.contains("rate limit") ||
                lower.contains("too many requests") ||
                lower.contains("daily limit") -> FreeTierErrorClassification(
                kind = FreeTierErrorKind.QUOTA_EXHAUSTED,
                userMessage = "இன்றைய இலவச AI வரம்பு தற்காலிகமாக முடிந்துவிட்டது. கட்டணம் எதுவும் இல்லை — சிறிது நேரம் கழித்து மீண்டும் முயற்சிக்கவும்! " +
                    "(Free Gemini quota is temporarily reached. No paid billing was triggered — wait a moment and retry, or switch to Free Local Tamil Voice / offline Repeat Mode.)",
                suggestLocalVoiceFallback = true
            )

            lower.contains("billing") ||
                lower.contains("blaze") ||
                lower.contains("payment required") ||
                lower.contains("paid tier") -> FreeTierErrorClassification(
                kind = FreeTierErrorKind.BILLING_REQUIRED,
                userMessage = "₹0 Free Mode is active — paid billing and paid upgrades are strictly disabled. Switch to Free Local Tamil Voice (Gemini 3.8 Flash free tier) or offline Repeat Mode.",
                suggestLocalVoiceFallback = true
            )

            lower.contains("404") ||
                lower.contains("not found") ||
                lower.contains("not supported") ||
                lower.contains("unsupported") ||
                lower.contains("unavailable") ||
                lower.contains("model") && lower.contains("invalid") -> FreeTierErrorClassification(
                kind = FreeTierErrorKind.MODEL_UNAVAILABLE,
                userMessage = "The selected free-tier live voice model is currently unavailable in this tier/region. Tap 'Use Free Local Voice' to continue speaking with Amma using Gemini 3.8 Flash free tier + Local Tamil TTS.",
                suggestLocalVoiceFallback = true
            )

            lower.contains("timeout") ||
                lower.contains("timed out") ||
                lower.contains("unable to resolve host") ||
                lower.contains("network") ||
                lower.contains("offline") ||
                lower.contains("failed to connect") -> FreeTierErrorClassification(
                kind = FreeTierErrorKind.NETWORK_OR_TIMEOUT,
                userMessage = "இணைய இணைப்பைச் சரிபார்க்கவும். (Could not reach Gemini free tier right now. Please check your internet connection or use offline Talking Tom Repeat Mode.)",
                suggestLocalVoiceFallback = false
            )

            else -> FreeTierErrorClassification(
                kind = FreeTierErrorKind.GENERIC,
                userMessage = if (msg.isNotBlank()) {
                    msg
                } else {
                    "Could not connect to Amma AI right now. Please try again."
                },
                suggestLocalVoiceFallback = false
            )
        }
    }

    fun classify(error: Throwable): FreeTierErrorClassification {
        val combined = listOfNotNull(
            error.localizedMessage,
            error.message,
            error.cause?.localizedMessage
        ).joinToString(" ")
        return classify(combined)
    }
}
