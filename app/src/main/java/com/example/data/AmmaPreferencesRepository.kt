package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.ammaDataStore: DataStore<Preferences> by preferencesDataStore(name = "amma_ai_settings")

/**
 * Persists user preferences (language, voice, affectionate name, uploaded portrait file path,
 * and calibrated facial landmarks) in Jetpack DataStore.
 */
interface SettingsStore {
    val settingsFlow: Flow<AmmaSettings>
    suspend fun updateLanguage(language: AmmaLanguage)
    suspend fun updateVoice(voice: AmmaVoice)
    suspend fun updatePetName(petName: String)
    suspend fun updateCustomPortrait(filePath: String?, landmarks: FacialLandmarks)
    suspend fun updateLandmarks(landmarks: FacialLandmarks)
    suspend fun updateExpressiveness(value: Float)
    suspend fun updateShowTranscript(show: Boolean)
    suspend fun updateAvatarEngine(engine: AmmaAvatarEngine)
    suspend fun updateVertexAvatarSource(source: VertexAvatarSource)
    suspend fun updatePrebuiltAvatarName(name: String)
    suspend fun updateCustomGlbPath(filePath: String?)
    suspend fun updateAutoCheckUpdates(enabled: Boolean) {}
    suspend fun updateDismissedUpdateVersion(versionTag: String?) {}
    suspend fun updateHideAllButtons(hide: Boolean) {}
    suspend fun updateFontSize(fontSize: AppFontSize) {}
    suspend fun updateAppUiLanguage(language: AppUiLanguage) {}
    suspend fun updateThemeAndFontColor(
        themePreset: AppThemePreset,
        fontColorPreset: AppFontColorPreset,
        customFontColorArgb: Int
    ) {}
    suspend fun updateLastUpdateCheckedEpochMs(epochMs: Long) {}
    suspend fun updateVoiceEngine(engine: AmmaVoiceEngine) {}
}

class AmmaPreferencesRepository(
    private val context: Context
) : SettingsStore {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language_id")
        val VOICE = stringPreferencesKey("voice_name")
        val VOICE_ENGINE = stringPreferencesKey("voice_engine_id")
        val PET_NAME = stringPreferencesKey("pet_name")
        val PORTRAIT_PATH = stringPreferencesKey("custom_portrait_path")
        val CUSTOM_GLB_PATH = stringPreferencesKey("custom_glb_path")
        val EXPRESSIVENESS = floatPreferencesKey("animation_expressiveness")
        val SHOW_TRANSCRIPT = booleanPreferencesKey("show_transcript")
        val AVATAR_ENGINE = stringPreferencesKey("avatar_engine_id")
        val VERTEX_AVATAR_SOURCE = stringPreferencesKey("vertex_avatar_source_id")
        val PREBUILT_AVATAR_NAME = stringPreferencesKey("prebuilt_avatar_name")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val DISMISSED_UPDATE_VERSION = stringPreferencesKey("dismissed_update_version")
        val HIDE_ALL_BUTTONS = booleanPreferencesKey("v6_hide_all_buttons")
        val FONT_SIZE = stringPreferencesKey("v6_font_size")
        val APP_UI_LANGUAGE = stringPreferencesKey("v6_app_ui_language")
        val FONT_COLOR_PRESET = stringPreferencesKey("v6_font_color_preset")
        val CUSTOM_FONT_COLOR = intPreferencesKey("v6_custom_font_color_argb")
        val THEME_PRESET = stringPreferencesKey("v6_theme_preset")
        val LAST_UPDATE_CHECKED_MS = longPreferencesKey("v10_last_update_checked_ms")

        val LEFT_EYE_X = floatPreferencesKey("lm_left_eye_x")
        val LEFT_EYE_Y = floatPreferencesKey("lm_left_eye_y")
        val RIGHT_EYE_X = floatPreferencesKey("lm_right_eye_x")
        val RIGHT_EYE_Y = floatPreferencesKey("lm_right_eye_y")
        val EYE_WIDTH = floatPreferencesKey("lm_eye_width")
        val MOUTH_X = floatPreferencesKey("lm_mouth_x")
        val MOUTH_Y = floatPreferencesKey("lm_mouth_y")
        val MOUTH_WIDTH = floatPreferencesKey("lm_mouth_width")
        val CHIN_Y = floatPreferencesKey("lm_chin_y")
        val SKIN_TONE = intPreferencesKey("lm_skin_tone")
        val LIP_TONE = intPreferencesKey("lm_lip_tone")
        val AI_DETECTED = booleanPreferencesKey("lm_ai_detected")
    }

    override val settingsFlow: Flow<AmmaSettings> = context.ammaDataStore.data.map { prefs ->
        val defaultLm = FacialLandmarks()
        val landmarks = FacialLandmarks(
            leftEyeX = prefs[Keys.LEFT_EYE_X] ?: defaultLm.leftEyeX,
            leftEyeY = prefs[Keys.LEFT_EYE_Y] ?: defaultLm.leftEyeY,
            rightEyeX = prefs[Keys.RIGHT_EYE_X] ?: defaultLm.rightEyeX,
            rightEyeY = prefs[Keys.RIGHT_EYE_Y] ?: defaultLm.rightEyeY,
            eyeWidth = prefs[Keys.EYE_WIDTH] ?: defaultLm.eyeWidth,
            mouthCenterX = prefs[Keys.MOUTH_X] ?: defaultLm.mouthCenterX,
            mouthCenterY = prefs[Keys.MOUTH_Y] ?: defaultLm.mouthCenterY,
            mouthWidth = prefs[Keys.MOUTH_WIDTH] ?: defaultLm.mouthWidth,
            chinY = prefs[Keys.CHIN_Y] ?: defaultLm.chinY,
            skinToneArgb = prefs[Keys.SKIN_TONE] ?: defaultLm.skinToneArgb,
            lipToneArgb = prefs[Keys.LIP_TONE] ?: defaultLm.lipToneArgb,
            isAiDetected = prefs[Keys.AI_DETECTED] ?: defaultLm.isAiDetected
        )
        AmmaSettings(
            language = AmmaLanguage.fromId(prefs[Keys.LANGUAGE]),
            voice = AmmaVoice.fromName(prefs[Keys.VOICE]),
            voiceEngine = AmmaVoiceEngine.fromId(prefs[Keys.VOICE_ENGINE]),
            petName = prefs[Keys.PET_NAME]?.takeIf { it.isNotBlank() } ?: "கண்ணா",
            customPortraitPath = prefs[Keys.PORTRAIT_PATH]?.takeIf { it.isNotBlank() },
            customGlbPath = prefs[Keys.CUSTOM_GLB_PATH]?.takeIf { it.isNotBlank() },
            landmarks = landmarks,
            animationExpressiveness = (prefs[Keys.EXPRESSIVENESS] ?: 0.85f).coerceIn(0.3f, 1.3f),
            showTranscript = prefs[Keys.SHOW_TRANSCRIPT] ?: true,
            avatarEngine = AmmaAvatarEngine.fromId(prefs[Keys.AVATAR_ENGINE]),
            vertexAvatarSource = VertexAvatarSource.fromId(prefs[Keys.VERTEX_AVATAR_SOURCE]),
            prebuiltAvatarName = prefs[Keys.PREBUILT_AVATAR_NAME]?.takeIf { it.isNotBlank() } ?: "THILAGAVATHI",
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
            dismissedUpdateVersion = prefs[Keys.DISMISSED_UPDATE_VERSION]?.takeIf { it.isNotBlank() },
            hideAllButtons = prefs[Keys.HIDE_ALL_BUTTONS] ?: false,
            fontSize = AppFontSize.fromId(prefs[Keys.FONT_SIZE]),
            appUiLanguage = AppUiLanguage.fromId(prefs[Keys.APP_UI_LANGUAGE]),
            fontColorPreset = AppFontColorPreset.fromId(prefs[Keys.FONT_COLOR_PRESET]),
            customFontColorArgb = prefs[Keys.CUSTOM_FONT_COLOR] ?: 0xFFE8A849.toInt(),
            themePreset = AppThemePreset.fromId(prefs[Keys.THEME_PRESET]),
            lastUpdateCheckedEpochMs = prefs[Keys.LAST_UPDATE_CHECKED_MS] ?: 0L
        )
    }

    override suspend fun updateLanguage(language: AmmaLanguage) {
        context.ammaDataStore.edit { it[Keys.LANGUAGE] = language.id }
    }

    override suspend fun updateVoice(voice: AmmaVoice) {
        context.ammaDataStore.edit { it[Keys.VOICE] = voice.voiceName }
    }

    override suspend fun updatePetName(petName: String) {
        context.ammaDataStore.edit { it[Keys.PET_NAME] = petName.trim().ifBlank { "கண்ணா" } }
    }

    override suspend fun updateCustomPortrait(filePath: String?, landmarks: FacialLandmarks) {
        context.ammaDataStore.edit { prefs ->
            if (filePath.isNullOrBlank()) {
                prefs.remove(Keys.PORTRAIT_PATH)
            } else {
                prefs[Keys.PORTRAIT_PATH] = filePath
            }
            writeLandmarks(prefs, landmarks)
        }
    }

    override suspend fun updateLandmarks(landmarks: FacialLandmarks) {
        context.ammaDataStore.edit { prefs ->
            writeLandmarks(prefs, landmarks)
        }
    }

    override suspend fun updateExpressiveness(value: Float) {
        context.ammaDataStore.edit { it[Keys.EXPRESSIVENESS] = value.coerceIn(0.3f, 1.3f) }
    }

    override suspend fun updateShowTranscript(show: Boolean) {
        context.ammaDataStore.edit { it[Keys.SHOW_TRANSCRIPT] = show }
    }

    override suspend fun updateAvatarEngine(engine: AmmaAvatarEngine) {
        context.ammaDataStore.edit { it[Keys.AVATAR_ENGINE] = engine.id }
    }

    override suspend fun updateVertexAvatarSource(source: VertexAvatarSource) {
        context.ammaDataStore.edit { it[Keys.VERTEX_AVATAR_SOURCE] = source.id }
    }

    override suspend fun updatePrebuiltAvatarName(name: String) {
        context.ammaDataStore.edit { it[Keys.PREBUILT_AVATAR_NAME] = name.trim().ifBlank { "THILAGAVATHI" } }
    }

    override suspend fun updateCustomGlbPath(filePath: String?) {
        context.ammaDataStore.edit { prefs ->
            if (filePath.isNullOrBlank()) {
                prefs.remove(Keys.CUSTOM_GLB_PATH)
            } else {
                prefs[Keys.CUSTOM_GLB_PATH] = filePath
            }
        }
    }

    override suspend fun updateAutoCheckUpdates(enabled: Boolean) {
        context.ammaDataStore.edit { it[Keys.AUTO_CHECK_UPDATES] = enabled }
    }

    override suspend fun updateDismissedUpdateVersion(versionTag: String?) {
        context.ammaDataStore.edit { prefs ->
            if (versionTag.isNullOrBlank()) {
                prefs.remove(Keys.DISMISSED_UPDATE_VERSION)
            } else {
                prefs[Keys.DISMISSED_UPDATE_VERSION] = versionTag.trim()
            }
        }
    }

    override suspend fun updateHideAllButtons(hide: Boolean) {
        context.ammaDataStore.edit { it[Keys.HIDE_ALL_BUTTONS] = hide }
    }

    override suspend fun updateFontSize(fontSize: AppFontSize) {
        context.ammaDataStore.edit { it[Keys.FONT_SIZE] = fontSize.id }
    }

    override suspend fun updateAppUiLanguage(language: AppUiLanguage) {
        context.ammaDataStore.edit { it[Keys.APP_UI_LANGUAGE] = language.id }
    }

    override suspend fun updateThemeAndFontColor(
        themePreset: AppThemePreset,
        fontColorPreset: AppFontColorPreset,
        customFontColorArgb: Int
    ) {
        context.ammaDataStore.edit { prefs ->
            prefs[Keys.THEME_PRESET] = themePreset.id
            prefs[Keys.FONT_COLOR_PRESET] = fontColorPreset.id
            prefs[Keys.CUSTOM_FONT_COLOR] = customFontColorArgb
        }
    }

    override suspend fun updateLastUpdateCheckedEpochMs(epochMs: Long) {
        context.ammaDataStore.edit { it[Keys.LAST_UPDATE_CHECKED_MS] = epochMs.coerceAtLeast(0L) }
    }

    override suspend fun updateVoiceEngine(engine: AmmaVoiceEngine) {
        context.ammaDataStore.edit { it[Keys.VOICE_ENGINE] = engine.id }
    }

    private fun writeLandmarks(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        lm: FacialLandmarks
    ) {
        prefs[Keys.LEFT_EYE_X] = lm.leftEyeX
        prefs[Keys.LEFT_EYE_Y] = lm.leftEyeY
        prefs[Keys.RIGHT_EYE_X] = lm.rightEyeX
        prefs[Keys.RIGHT_EYE_Y] = lm.rightEyeY
        prefs[Keys.EYE_WIDTH] = lm.eyeWidth
        prefs[Keys.MOUTH_X] = lm.mouthCenterX
        prefs[Keys.MOUTH_Y] = lm.mouthCenterY
        prefs[Keys.MOUTH_WIDTH] = lm.mouthWidth
        prefs[Keys.CHIN_Y] = lm.chinY
        prefs[Keys.SKIN_TONE] = lm.skinToneArgb
        prefs[Keys.LIP_TONE] = lm.lipToneArgb
        prefs[Keys.AI_DETECTED] = lm.isAiDetected
    }
}
