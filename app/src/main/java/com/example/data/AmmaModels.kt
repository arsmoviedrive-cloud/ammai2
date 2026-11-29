package com.example.data

import androidx.compose.runtime.Immutable

/**
 * Supported conversation language modes for Amma AI.
 */
enum class AmmaLanguage(
    val id: String,
    val displayName: String,
    val nativeLabel: String,
    val subtitle: String
) {
    TAMIL(
        id = "ta",
        displayName = "Chennai Tamil",
        nativeLabel = "தமிழ்",
        subtitle = "Natural spoken Chennai Tamil"
    ),
    BILINGUAL(
        id = "ta-en",
        displayName = "Tamil & English",
        nativeLabel = "தமிழ் + English",
        subtitle = "Warm everyday Tanglish blend"
    ),
    ENGLISH(
        id = "en",
        displayName = "Warm English",
        nativeLabel = "English",
        subtitle = "Gentle South Indian English with Tamil affection"
    );

    companion object {
        fun fromId(id: String?): AmmaLanguage = entries.firstOrNull { it.id == id } ?: TAMIL
    }
}

/**
 * Curated mature, warm female Gemini Live prebuilt voices.
 */
enum class AmmaVoice(
    val voiceName: String,
    val displayName: String,
    val toneDescription: String
) {
    KORE("Kore", "Kore — Warm & Gentle", "Soft, nurturing and calm maternal tone"),
    AOEDE("Aoede", "Aoede — Expressive", "Melodic, warm and conversational"),
    LEDA("Leda", "Leda — Soft & Caring", "Patient, soothing and gentle cadence"),
    VINDEMIATRIX("Vindemiatrix", "Vindemiatrix — Mature", "Steady, reassuring and wise"),
    PUCK("Puck", "Puck — Clear & Lively", "Crisp, natural Gemini Live voice");

    companion object {
        fun fromName(name: String?): AmmaVoice =
            entries.firstOrNull { it.voiceName.equals(name, ignoreCase = true) } ?: KORE
    }
}

/**
 * Connection and turn-taking lifecycle for the Gemini Live voice call.
 */
enum class CallConnectionState {
    IDLE,
    CONNECTING,
    LISTENING,
    SPEAKING,
    MUTED,
    RECONNECTING,
    ERROR
}

/**
 * Emotional expression state reflected by the mother avatar's cheeks, eyes, and head posture.
 */
enum class AvatarEmotion {
    WARM_IDLE,
    ATTENTIVE_LISTENING,
    SPEAKING_JOYFUL,
    SPEAKING_CARING,
    THINKING
}

/**
 * Normalized [0f..1f] facial anchor coordinates on the mother's photograph bitmap,
 * used by the real-time 2D facial mesh deformer to animate her exact eyes, lips, and jaw.
 * Default coordinates are calibrated to the bundled portrait (img_amma_default_portrait).
 */
@Immutable
data class FacialLandmarks(
    val leftEyeX: Float = 0.418f,
    val leftEyeY: Float = 0.191f,
    val rightEyeX: Float = 0.555f,
    val rightEyeY: Float = 0.186f,
    val eyeWidth: Float = 0.068f,
    val mouthCenterX: Float = 0.494f,
    val mouthCenterY: Float = 0.264f,
    val mouthWidth: Float = 0.128f,
    val chinY: Float = 0.308f,
    val skinToneArgb: Int = 0xFFD9956C.toInt(),
    val lipToneArgb: Int = 0xFFC24A4F.toInt(),
    val isAiDetected: Boolean = false
) {
    val faceCenterX: Float get() = (leftEyeX + rightEyeX) * 0.5f
    val eyeCenterY: Float get() = (leftEyeY + rightEyeY) * 0.5f
    val eyeDistance: Float get() = kotlin.math.hypot(
        (rightEyeX - leftEyeX).toDouble(),
        (rightEyeY - leftEyeY).toDouble()
    ).toFloat().coerceIn(0.06f, 0.45f)
}

/**
 * Viseme target parameters for synchronized Tamil & English lip articulation.
 */
@Immutable
data class VisemeShape(
    val openness: Float = 0f,     // 0 = closed, 1 = wide open (அ/ஆ)
    val width: Float = 0f,        // -1 = narrow/pursed (உ/ஊ/ஒ), +1 = wide smile/spread (இ/ஈ)
    val rounding: Float = 0f,     // 0 = relaxed, 1 = rounded lips (உ/ஊ/ஓ)
    val jawDrop: Float = 0f,      // 0 = closed jaw, 1 = lower jaw drop
    val lipPress: Float = 0f      // 0 = neutral, 1 = bilabial closure (ப/ம/வ)
)

/**
 * Real-time 60 FPS biomechanical state driving the animated mother portrait.
 */
@Immutable
data class AvatarAnimationState(
    val blinkLeft: Float = 0f,         // 0 = open, 1 = fully closed
    val blinkRight: Float = 0f,
    val smileIntensity: Float = 0.28f, // Warm baseline maternal smile
    val mouthOpenness: Float = 0f,
    val mouthWidth: Float = 0f,
    val lipRounding: Float = 0f,
    val jawDrop: Float = 0f,
    val headTiltDeg: Float = 0f,       // Subtle Z-roll tilt
    val headYawDeg: Float = 0f,        // Subtle Y-axis turn
    val headPitchDeg: Float = 0f,      // Subtle X-axis nod
    val breathingPhase: Float = 0f,    // -1..1 gentle chest rise
    val eyebrowLift: Float = 0f,       // 0..1 gentle expressive brow raise
    val speakingEnergy: Float = 0f,    // 0..1 live voice RMS energy
    val listeningEnergy: Float = 0f,   // 0..1 live user mic RMS energy
    val blushIntensity: Float = 0f,    // 0..1 warm rosy cheek blush on affectionate touch
    val scaleBounce: Float = 1f,       // ~0.97..1.04 playful squash-and-stretch reaction bounce
    val emotion: AvatarEmotion = AvatarEmotion.WARM_IDLE
)

enum class TranscriptSpeaker {
    USER,
    AMMA
}

@Immutable
data class TranscriptEntry(
    val id: Long,
    val speaker: TranscriptSpeaker,
    val text: String,
    val isFinal: Boolean = true,
    val timestampMs: Long = System.currentTimeMillis()
)

/**
 * Selects the ₹0 free-tier AI voice conversation engine:
 *  - [GEMINI_LIVE_FREE]: Bidirectional Gemini Live free tier via Firebase AI Logic.
 *  - [LOCAL_TAMIL_PIPER_TTS]: Free local Tamil female TTS (prefers installed Piper Rasa Female,
 *    or built-in Android ta-IN TTS) paired with Gemini 3.8 Flash free tier.
 */
enum class AmmaVoiceEngine(
    val id: String,
    val displayName: String,
    val badge: String,
    val subtitle: String
) {
    GEMINI_LIVE_FREE(
        id = "gemini_live_free",
        displayName = "Gemini Live Voice (Free Tier)",
        badge = "₹0 Free Tier",
        subtitle = "Real-time two-way Tamil voice via Firebase AI Logic (subject to Google free quota)"
    ),
    LOCAL_TAMIL_PIPER_TTS(
        id = "local_tamil_piper_tts",
        displayName = "Free Local Tamil Voice (Piper / Device TTS)",
        badge = "₹0 Local Voice",
        subtitle = "Prefers open-source Piper Tamil (Rasa Female) or device ta-IN TTS + Gemini 3.8 Flash free tier"
    );

    companion object {
        fun fromId(id: String?): AmmaVoiceEngine =
            entries.firstOrNull { it.id == id } ?: GEMINI_LIVE_FREE
    }
}

/**
 * Selects which talking avatar engine drives the conversation.
 */
enum class AmmaAvatarEngine(
    val id: String,
    val displayName: String,
    val subtitle: String
) {
    AVATAR_3D_GLB(
        id = "avatar_3d_glb",
        displayName = "3D Mother Avatar — Filament GLB (₹0 Local)",
        subtitle = "Free local Google Filament 3D model from Blender/TripoSR with blinking, smiling & lip-sync"
    ),
    FIREBASE_MESH(
        id = "firebase_mesh",
        displayName = "2.5D Animated Mother Portrait (₹0 Local)",
        subtitle = "Instant ₹0 on-device 60 FPS animated portrait over her photo (blinking, smiling, head & mouth)"
    ),
    VERTEX_LIVE_VIDEO(
        id = "vertex_live_video",
        displayName = "External Vertex Video (Optional / May Require Billing)",
        subtitle = "Optional external cloud video stream — disabled by default in ₹0 Free Mode"
    );

    companion object {
        fun fromId(id: String?): AmmaAvatarEngine =
            entries.firstOrNull { it.id == id } ?: FIREBASE_MESH
    }
}

/**
 * Configures whether Vertex AI gemini-3.8-live sends the user's uploaded mother photo
 * (`customized_avatar`) or a prebuilt stock avatar (`avatar_name`).
 */
enum class VertexAvatarSource(
    val id: String,
    val displayName: String
) {
    CUSTOM_MOTHER_PHOTO("custom_photo", "Uploaded Mother's Photo (customized_avatar)"),
    PREBUILT_AVATAR("prebuilt", "Named Avatar (avatar_name)");

    companion object {
        fun fromId(id: String?): VertexAvatarSource =
            entries.firstOrNull { it.id == id } ?: CUSTOM_MOTHER_PHOTO
    }
}

/**
 * Five selectable app-wide font size tiers for Amma AI V6.
 */
enum class AppFontSize(
    val id: String,
    val label: String,
    val scaleFactor: Float
) {
    EXTRA_SMALL("xs", "Extra Small", 0.82f),
    SMALL("sm", "Small", 0.92f),
    MEDIUM("md", "Medium", 1.00f),
    LARGE("lg", "Large", 1.15f),
    EXTRA_LARGE("xl", "Extra Large", 1.30f);

    companion object {
        fun fromId(id: String?): AppFontSize =
            entries.firstOrNull { it.id == id } ?: MEDIUM
    }
}

/**
 * Six selectable UI localization languages for menus, buttons, settings, and status notices.
 * Keeps Tamil and English voice conversation active regardless of UI language.
 */
enum class AppUiLanguage(
    val id: String,
    val nativeName: String,
    val englishName: String
) {
    TAMIL("ta", "தமிழ்", "Tamil"),
    ENGLISH("en", "English", "English"),
    HINDI("hi", "हिन्दी", "Hindi"),
    MALAYALAM("ml", "മലയാളം", "Malayalam"),
    TELUGU("te", "తెలుగు", "Telugu"),
    KANNADA("kn", "ಕನ್ನಡ", "Kannada");

    companion object {
        fun fromId(id: String?): AppUiLanguage =
            entries.firstOrNull { it.id == id } ?: ENGLISH
    }
}

/**
 * Eight selectable text colour options (7 presets + custom colour picker).
 */
enum class AppFontColorPreset(
    val id: String,
    val label: String,
    val colorArgb: Int
) {
    WHITE("white", "White", 0xFFFAF4EC.toInt()),
    GOLDEN("golden", "Golden", 0xFFF6CB82.toInt()),
    YELLOW("yellow", "Yellow", 0xFFFFE066.toInt()),
    BLACK("black", "Black", 0xFF1A1412.toInt()),
    PINK("pink", "Pink", 0xFFFFB3D9.toInt()),
    LIGHT_BLUE("light_blue", "Light Blue", 0xFF9AD9FF.toInt()),
    GREEN("green", "Green", 0xFF8BE8B0.toInt()),
    CUSTOM("custom", "Custom Colour", 0xFFE8A849.toInt());

    companion object {
        fun fromId(id: String?): AppFontColorPreset =
            entries.firstOrNull { it.id == id } ?: WHITE
    }
}

/**
 * Five selectable visual themes for Amma AI V6.
 */
enum class AppThemePreset(
    val id: String,
    val label: String
) {
    PREMIUM_GOLD("premium_gold", "Premium Gold Theme"),
    DARK("dark", "Dark Theme"),
    LIGHT("light", "Light Theme"),
    ROSE_GOLD("rose_gold", "Rose Gold Theme"),
    TRADITIONAL_TAMIL("traditional_tamil", "Traditional Tamil Theme");

    companion object {
        fun fromId(id: String?): AppThemePreset =
            entries.firstOrNull { it.id == id } ?: PREMIUM_GOLD
    }
}

@Immutable
data class AmmaSettings(
    val language: AmmaLanguage = AmmaLanguage.TAMIL,
    val voice: AmmaVoice = AmmaVoice.KORE,
    val voiceEngine: AmmaVoiceEngine = AmmaVoiceEngine.GEMINI_LIVE_FREE,
    val petName: String = "கண்ணா",
    val customPortraitPath: String? = null,
    val customGlbPath: String? = null,
    val landmarks: FacialLandmarks = FacialLandmarks(),
    val animationExpressiveness: Float = 0.85f,
    val showTranscript: Boolean = true,
    val avatarEngine: AmmaAvatarEngine = AmmaAvatarEngine.FIREBASE_MESH,
    val vertexAvatarSource: VertexAvatarSource = VertexAvatarSource.CUSTOM_MOTHER_PHOTO,
    val prebuiltAvatarName: String = "THILAGAVATHI",
    val autoCheckUpdates: Boolean = true,
    val dismissedUpdateVersion: String? = null,
    val hideAllButtons: Boolean = false,
    val fontSize: AppFontSize = AppFontSize.MEDIUM,
    val appUiLanguage: AppUiLanguage = AppUiLanguage.ENGLISH,
    val fontColorPreset: AppFontColorPreset = AppFontColorPreset.WHITE,
    val customFontColorArgb: Int = 0xFFE8A849.toInt(),
    val themePreset: AppThemePreset = AppThemePreset.PREMIUM_GOLD,
    val lastUpdateCheckedEpochMs: Long = 0L
) {
    val resolvedFontColorArgb: Int
        get() = if (fontColorPreset == AppFontColorPreset.CUSTOM) {
            customFontColorArgb
        } else {
            fontColorPreset.colorArgb
        }
}
