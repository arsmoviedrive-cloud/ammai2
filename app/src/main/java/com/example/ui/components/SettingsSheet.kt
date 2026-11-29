package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FaceRetouchingNatural
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.avatar.GlbModelSource
import com.example.data.AmmaAvatarEngine
import com.example.data.AmmaLanguage
import com.example.data.AmmaSettings
import com.example.data.AmmaVoice
import com.example.data.AmmaVoiceEngine
import com.example.data.AppFontColorPreset
import com.example.data.AppFontSize
import com.example.data.AppThemePreset
import com.example.data.AppUiLanguage
import com.example.data.VertexAvatarSource
import com.example.live.FreeTierModelRegistry
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.LocalAmmaColors
import com.example.ui.theme.LocalAmmaTamilTypography
import com.example.update.AppUpdateState

private val SuggestedPetNames = listOf("கண்ணா", "தங்கம்", "செல்லம்", "பாப்பா", "Kanna")
private val SuggestedPrebuiltAvatars = listOf("THILAGAVATHI", "Ben", "Kore", "Aoede")

/**
 * Full-screen premium Amma AI V6 Advanced Settings & Customization screen with dark brown
 * translucent backdrop, golden borders, rounded cards, Tamil-compatible typography, smooth
 * animations, and back navigation.
 */
@Composable
fun SettingsSheet(
    settings: AmmaSettings,
    isVertexConfigured: Boolean = false,
    glbModelSource: GlbModelSource = GlbModelSource.Missing(emptyList()),
    isLipSyncDebugVisible: Boolean = true,
    onToggleLipSyncDebug: (Boolean) -> Unit = {},
    onToggleHideAllButtons: (Boolean) -> Unit = {},
    onApplyFontSize: (AppFontSize) -> Unit = {},
    onSelectAppUiLanguage: (AppUiLanguage) -> Unit = {},
    onApplyThemeAndFontColor: (AppThemePreset, AppFontColorPreset, Int) -> Unit = { _, _, _ -> },
    onSelectLanguage: (AmmaLanguage) -> Unit,
    onSelectVoice: (AmmaVoice) -> Unit,
    onSelectVoiceEngine: (AmmaVoiceEngine) -> Unit = {},
    onUpdatePetName: (String) -> Unit,
    onSelectAvatarEngine: (AmmaAvatarEngine) -> Unit = {},
    onSelectVertexAvatarSource: (VertexAvatarSource) -> Unit = {},
    onUpdatePrebuiltAvatarName: (String) -> Unit = {},
    onImportGlb: () -> Unit = {},
    onClearImportedGlb: () -> Unit = {},
    onUploadPhoto: () -> Unit,
    onCalibrateFace: () -> Unit,
    onRestoreDefaultPortrait: () -> Unit,
    onUpdateExpressiveness: (Float) -> Unit,
    onToggleShowTranscript: (Boolean) -> Unit,
    currentVersion: String = BuildConfig.VERSION_NAME,
    updateState: AppUpdateState = AppUpdateState.Idle,
    onToggleAutoCheckUpdates: (Boolean) -> Unit = {},
    onCheckForUpdatesNow: () -> Unit = {},
    onOpenUpdateUrl: (String) -> Unit = {},
    onOpenReleaseHistory: () -> Unit = {},
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val colors = LocalAmmaColors.current
    val strings = LocalAppStrings.current
    val tamilTypography = LocalAmmaTamilTypography.current

    var petNameDraft by remember(settings.petName) { mutableStateOf(settings.petName) }
    var avatarNameDraft by remember(settings.prebuiltAvatarName) {
        mutableStateOf(settings.prebuiltAvatarName)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        colors.sheetBackdrop,
                        colors.surface.copy(alpha = 0.96f),
                        colors.background.copy(alpha = 0.98f)
                    )
                )
            )
            .testTag("settings_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .align(Alignment.TopCenter)
                .widthIn(max = 640.dp)
        ) {
            // Sticky Premium Top Navigation Bar with Back Button
            Surface(
                color = colors.glassElevated,
                border = BorderStroke(1.dp, colors.border),
                shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("settings_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = strings.backButtonLabel,
                                tint = colors.accentGlow
                            )
                        }
                        Text(
                            text = strings.settingsTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            color = colors.accentGlow
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = strings.backButtonLabel,
                            tint = colors.primaryText
                        )
                    }
                }
            }

            // Scrollable Settings Body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // V6 A. Hide All Buttons — Immersive Mode
                ImmersiveModeSettingsCard(
                    hideAllButtons = settings.hideAllButtons,
                    onToggleHideAllButtons = onToggleHideAllButtons
                )

                // V6 B. Font Size Settings (5 options + Live Preview + Apply)
                FontSizeSettingsCard(
                    currentFontSize = settings.fontSize,
                    onApplyFontSize = onApplyFontSize
                )

                // V6 C. App Language Settings (6 languages, auto-save)
                AppLanguageSettingsCard(
                    currentLanguage = settings.appUiLanguage,
                    onSelectAppLanguage = onSelectAppUiLanguage
                )

                // V6 D. Font Colour (8 options + Custom Picker) & 5 Application Themes
                FontColorAndThemeSettingsCard(
                    currentTheme = settings.themePreset,
                    currentFontColorPreset = settings.fontColorPreset,
                    currentCustomColorArgb = settings.customFontColorArgb,
                    onApplyThemeAndColor = onApplyThemeAndFontColor
                )

                HorizontalDivider(color = colors.border)

                // 1. Conversation Language Selection (Tamil / Bilingual / English)
                SectionHeader(
                    icon = Icons.Default.Translate,
                    title = strings.conversationLanguageSection
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AmmaLanguage.entries.forEach { lang ->
                        SelectionOptionCard(
                            title = lang.displayName,
                            badge = lang.nativeLabel,
                            subtitle = lang.subtitle,
                            selected = settings.language == lang,
                            testTag = "language_option_${lang.id}",
                            onClick = { onSelectLanguage(lang) }
                        )
                    }
                }

                HorizontalDivider(color = colors.border)

                // 2. Voice Engine (₹0 Free Tier vs Free Local Piper / Android Tamil TTS)
                SectionHeader(
                    icon = Icons.Default.GraphicEq,
                    title = stringResource(R.string.free_mode_voice_engine_title)
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AmmaVoiceEngine.entries.forEach { vEngine ->
                        SelectionOptionCard(
                            title = vEngine.displayName,
                            badge = vEngine.badge,
                            subtitle = vEngine.subtitle,
                            selected = settings.voiceEngine == vEngine,
                            testTag = "voice_engine_option_${vEngine.id}",
                            onClick = { onSelectVoiceEngine(vEngine) }
                        )
                    }
                    Text(
                        text = stringResource(R.string.free_mode_piper_tip),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                HorizontalDivider(color = colors.border)

                // 2b. Gemini Live Voice Selection
                SectionHeader(
                    icon = Icons.Default.GraphicEq,
                    title = strings.voiceSection
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AmmaVoice.entries.forEach { voice ->
                        SelectionOptionCard(
                            title = voice.displayName,
                            badge = null,
                            subtitle = voice.toneDescription,
                            selected = settings.voice == voice,
                            testTag = "voice_option_${voice.voiceName.lowercase()}",
                            onClick = { onSelectVoice(voice) }
                        )
                    }
                }

                HorizontalDivider(color = colors.border)

                // 3. Affectionate Name
                Text(
                    text = strings.petNameSection,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.accentGlow
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SuggestedPetNames.forEach { suggestion ->
                        val active = settings.petName == suggestion
                        Surface(
                            onClick = {
                                petNameDraft = suggestion
                                onUpdatePetName(suggestion)
                            },
                            shape = CircleShape,
                            color = if (active) colors.accent.copy(alpha = 0.25f) else colors.cardSurface,
                            border = BorderStroke(
                                1.dp,
                                if (active) colors.accent else colors.border
                            )
                        ) {
                            Text(
                                text = suggestion,
                                style = tamilTypography.caption,
                                color = if (active) colors.accentGlow else colors.primaryText,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = petNameDraft,
                        onValueChange = { petNameDraft = it },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pet_name_input"),
                        label = { Text(stringResource(R.string.settings_pet_name_hint)) },
                        textStyle = tamilTypography.transcript.copy(color = colors.primaryText),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.border
                        )
                    )
                    Button(
                        onClick = { onUpdatePetName(petNameDraft) },
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("save_pet_name_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.onAccent
                        )
                    ) {
                        Text(strings.saveLabel, style = MaterialTheme.typography.labelLarge)
                    }
                }

                HorizontalDivider(color = colors.border)

                // 3b. Avatar Video Engine
                SectionHeader(
                    icon = Icons.Default.Videocam,
                    title = strings.avatarEngineSection
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AmmaAvatarEngine.entries.forEach { engine ->
                        val badge = when (engine) {
                            AmmaAvatarEngine.AVATAR_3D_GLB ->
                                if (glbModelSource is GlbModelSource.Missing) "Needs amma.glb" else "GLB Ready"
                            AmmaAvatarEngine.VERTEX_LIVE_VIDEO ->
                                if (isVertexConfigured) "Configured" else "Needs Secrets"
                            AmmaAvatarEngine.FIREBASE_MESH -> "Ready"
                        }
                        SelectionOptionCard(
                            title = engine.displayName,
                            badge = badge,
                            subtitle = engine.subtitle,
                            selected = settings.avatarEngine == engine,
                            testTag = "engine_option_${engine.id}",
                            onClick = { onSelectAvatarEngine(engine) }
                        )
                    }
                }

                if (settings.avatarEngine == AmmaAvatarEngine.AVATAR_3D_GLB) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = colors.cardSurface,
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "3D GLB Avatar Model (SceneView + Filament)",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.accentGlow
                            )
                            val glbStatus = when (glbModelSource) {
                                is GlbModelSource.BundledAsset -> "Loaded from assets/${glbModelSource.assetPath}"
                                is GlbModelSource.LocalFile -> "Loaded imported amma.glb from device storage"
                                is GlbModelSource.Missing -> "Place your rigged amma.glb in app/src/main/assets/avatars/amma.glb or import below."
                            }
                            Text(
                                text = glbStatus,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = {
                                        onDismiss()
                                        onImportGlb()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("settings_import_glb_button"),
                                    shape = RoundedCornerShape(24.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.accent,
                                        contentColor = colors.onAccent
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FileUpload,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.avatar_3d_import_button),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                                if (settings.customGlbPath != null) {
                                    OutlinedButton(
                                        onClick = onClearImportedGlb,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("settings_clear_glb_button"),
                                        shape = RoundedCornerShape(24.dp),
                                        border = BorderStroke(1.dp, colors.border)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.avatar_3d_remove_imported),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.primaryText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (settings.avatarEngine == AmmaAvatarEngine.VERTEX_LIVE_VIDEO) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = colors.cardSurface,
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Vertex AI Avatar Source (gemini-3.8-live)",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.accentGlow
                            )
                            VertexAvatarSource.entries.forEach { src ->
                                SelectionOptionCard(
                                    title = src.displayName,
                                    badge = null,
                                    subtitle = if (src == VertexAvatarSource.CUSTOM_MOTHER_PHOTO) {
                                        "Sends your uploaded mother's photo PNG via avatar_config.customized_avatar"
                                    } else {
                                        "Uses avatar_config.avatar_name (e.g., THILAGAVATHI or Ben)"
                                    },
                                    selected = settings.vertexAvatarSource == src,
                                    testTag = "vertex_source_${src.id}",
                                    onClick = { onSelectVertexAvatarSource(src) }
                                )
                            }
                            if (settings.vertexAvatarSource == VertexAvatarSource.PREBUILT_AVATAR) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SuggestedPrebuiltAvatars.forEach { avatarName ->
                                        val active = settings.prebuiltAvatarName == avatarName
                                        Surface(
                                            onClick = {
                                                avatarNameDraft = avatarName
                                                onUpdatePrebuiltAvatarName(avatarName)
                                            },
                                            modifier = Modifier.testTag("avatar_name_chip_${avatarName.lowercase()}"),
                                            shape = CircleShape,
                                            color = if (active) colors.accent.copy(alpha = 0.25f) else colors.surface,
                                            border = BorderStroke(
                                                1.dp,
                                                if (active) colors.accent else colors.border
                                            )
                                        ) {
                                            Text(
                                                text = avatarName,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (active) colors.accentGlow else colors.primaryText,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                            )
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedTextField(
                                        value = avatarNameDraft,
                                        onValueChange = { avatarNameDraft = it },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("avatar_name_input"),
                                        label = { Text("avatar_name (e.g., THILAGAVATHI)") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = colors.accent,
                                            unfocusedBorderColor = colors.border
                                        )
                                    )
                                    Button(
                                        onClick = { onUpdatePrebuiltAvatarName(avatarNameDraft) },
                                        modifier = Modifier
                                            .height(50.dp)
                                            .testTag("save_avatar_name_button"),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colors.accent,
                                            contentColor = colors.onAccent
                                        )
                                    ) {
                                        Text("Set", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                            Text(
                                text = if (isVertexConfigured) {
                                    "Vertex AI Secrets detected. Ready to stream 24 FPS live video over LlmBidiService."
                                } else {
                                    "Set VERTEX_PROJECT_ID, VERTEX_LOCATION, and VERTEX_ACCESS_TOKEN in the AI Studio Secrets panel to connect to Vertex AI LlmBidiService."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText
                            )
                        }
                    }
                }

                HorizontalDivider(color = colors.border)

                // 4. Mother's Portrait & Animation Controls
                SectionHeader(
                    icon = Icons.Default.FaceRetouchingNatural,
                    title = strings.portraitAndAnimationSection
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            onDismiss()
                            onUploadPhoto()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_upload_photo_button"),
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.onAccent
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddAPhoto,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.uploadPhoto, style = MaterialTheme.typography.labelLarge)
                    }

                    OutlinedButton(
                        onClick = onCalibrateFace,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_calibrate_face_button"),
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        Text(
                            text = "Align Eyes & Lips",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.primaryText
                        )
                    }
                }

                if (settings.customPortraitPath != null) {
                    OutlinedButton(
                        onClick = onRestoreDefaultPortrait,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("restore_default_portrait_button"),
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Restore,
                            contentDescription = null,
                            tint = colors.mutedText,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.settings_reset_portrait),
                            color = colors.primaryText
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.settings_expressiveness),
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.primaryText
                        )
                        Text(
                            text = "${(settings.animationExpressiveness * 100).toInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.accentGlow
                        )
                    }
                    Slider(
                        value = settings.animationExpressiveness,
                        onValueChange = onUpdateExpressiveness,
                        valueRange = 0.4f..1.25f,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.accent,
                            activeTrackColor = colors.accent
                        ),
                        modifier = Modifier.testTag("expressiveness_slider")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.showTranscriptLabel,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.primaryText,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = settings.showTranscript,
                        onCheckedChange = onToggleShowTranscript,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.onAccent,
                            checkedTrackColor = colors.accent
                        ),
                        modifier = Modifier.testTag("show_transcript_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.showLipSyncDebugLabel,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.primaryText,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = isLipSyncDebugVisible,
                        onCheckedChange = onToggleLipSyncDebug,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.onAccent,
                            checkedTrackColor = colors.accent
                        ),
                        modifier = Modifier.testTag("show_lipsync_debug_switch")
                    )
                }

                HorizontalDivider(color = colors.border)

                // 4b. Automatic GitHub App Updates
                AppUpdatesSettingsCard(
                    currentVersion = currentVersion,
                    autoCheckUpdates = settings.autoCheckUpdates,
                    updateState = updateState,
                    onToggleAutoCheckUpdates = onToggleAutoCheckUpdates,
                    onCheckForUpdatesNow = onCheckForUpdatesNow,
                    onOpenGitHubUrl = onOpenUpdateUrl,
                    lastCheckedEpochMs = settings.lastUpdateCheckedEpochMs,
                    onOpenReleaseHistory = onOpenReleaseHistory
                )

                HorizontalDivider(color = colors.border)

                // 5. ₹0 Free Development Mode & Honest Limitations Disclosure
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("free_tier_disclosure_card"),
                    shape = RoundedCornerShape(20.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = colors.accentGlow,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.free_mode_section_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.accentGlow
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = colors.accent.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = stringResource(R.string.free_mode_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.accentGlow,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        FreeTierModelRegistry.FREE_TIER_LIMITATIONS.forEach { disclosure ->
                            Text(
                                text = "• $disclosure",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                        Text(
                            text = stringResource(R.string.free_mode_3d_workflow_tip),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedText
                        )
                    }
                }

                // 6. Transparent Architecture & Companion Notice
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(1.dp, colors.border)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = colors.accentGlow,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.settings_architecture_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.accentGlow
                            )
                        }
                        Text(
                            text = stringResource(R.string.settings_architecture_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText
                        )
                        Text(
                            text = stringResource(R.string.settings_companion_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedText
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SectionHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String
) {
    val colors = LocalAmmaColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.accentGlow
        )
    }
}

@Composable
private fun SelectionOptionCard(
    title: String,
    badge: String?,
    subtitle: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val colors = LocalAmmaColors.current
    val tamilTypography = LocalAmmaTamilTypography.current

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) colors.accent.copy(alpha = 0.16f) else colors.cardSurface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) colors.accent else colors.border
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (selected) colors.accentGlow else colors.primaryText
                    )
                    if (badge != null) {
                        Text(
                            text = badge,
                            style = tamilTypography.caption,
                            color = colors.accent
                        )
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Selected",
                    tint = colors.accent,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
