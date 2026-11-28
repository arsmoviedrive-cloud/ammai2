package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.data.VertexAvatarSource
import com.example.update.AppUpdateState
import com.example.ui.theme.DeepSandalwood
import com.example.ui.theme.HairlineOutline
import com.example.ui.theme.JasmineCream
import com.example.ui.theme.MarigoldGold
import com.example.ui.theme.RoastedTeak
import com.example.ui.theme.SoftAmberGlow
import com.example.ui.theme.SoftIvory
import com.example.ui.theme.TamilCaptionTextStyle
import com.example.ui.theme.TamilTranscriptTextStyle
import com.example.ui.theme.WarmEspresso
import com.example.ui.theme.WarmTaupe

private val SuggestedPetNames = listOf("கண்ணா", "தங்கம்", "செல்லம்", "பாப்பா", "Kanna")
private val SuggestedPrebuiltAvatars = listOf("THILAGAVATHI", "Ben", "Kore", "Aoede")

/**
 * Settings modal sheet for choosing Chennai Tamil / Bilingual / English language,
 * warm female Gemini Live voice, affectionate name, avatar engine (Firebase AI Logic Mesh or
 * Vertex AI gemini-3.8-live Video), mother photograph calibration, and transparency details.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    settings: AmmaSettings,
    isVertexConfigured: Boolean = false,
    glbModelSource: GlbModelSource = GlbModelSource.Missing(emptyList()),
    isLipSyncDebugVisible: Boolean = true,
    onToggleLipSyncDebug: (Boolean) -> Unit = {},
    onSelectLanguage: (AmmaLanguage) -> Unit,
    onSelectVoice: (AmmaVoice) -> Unit,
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
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var petNameDraft by remember(settings.petName) { mutableStateOf(settings.petName) }
    var avatarNameDraft by remember(settings.prebuiltAvatarName) {
        mutableStateOf(settings.prebuiltAvatarName)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = WarmEspresso,
        contentColor = JasmineCream,
        modifier = Modifier.testTag("settings_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = SoftAmberGlow
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("close_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close settings",
                        tint = SoftIvory
                    )
                }
            }

            // 1. Language Selection
            SectionHeader(
                icon = Icons.Default.Translate,
                title = stringResource(R.string.settings_language_section)
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AmmaLanguage.entries.forEach { lang ->
                    val selected = settings.language == lang
                    SelectionOptionCard(
                        title = lang.displayName,
                        badge = lang.nativeLabel,
                        subtitle = lang.subtitle,
                        selected = selected,
                        testTag = "language_option_${lang.id}",
                        onClick = { onSelectLanguage(lang) }
                    )
                }
            }

            HorizontalDivider(color = HairlineOutline)

            // 2. Voice Selection
            SectionHeader(
                icon = Icons.Default.GraphicEq,
                title = stringResource(R.string.settings_voice_section)
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AmmaVoice.entries.forEach { voice ->
                    val selected = settings.voice == voice
                    SelectionOptionCard(
                        title = voice.displayName,
                        badge = null,
                        subtitle = voice.toneDescription,
                        selected = selected,
                        testTag = "voice_option_${voice.voiceName.lowercase()}",
                        onClick = { onSelectVoice(voice) }
                    )
                }
            }

            HorizontalDivider(color = HairlineOutline)

            // 3. Affectionate Name
            Text(
                text = stringResource(R.string.settings_pet_name_section),
                style = MaterialTheme.typography.titleMedium,
                color = SoftAmberGlow
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SuggestedPetNames.forEach { suggestion ->
                    val active = settings.petName == suggestion
                    Surface(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                petNameDraft = suggestion
                                onUpdatePetName(suggestion)
                            }
                            .minimumInteractiveComponentSize(),
                        shape = CircleShape,
                        color = if (active) MarigoldGold.copy(alpha = 0.25f) else RoastedTeak,
                        border = BorderStroke(
                            1.dp,
                            if (active) MarigoldGold else HairlineOutline
                        )
                    ) {
                        Text(
                            text = suggestion,
                            style = TamilCaptionTextStyle,
                            color = if (active) SoftAmberGlow else SoftIvory,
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
                    textStyle = TamilTranscriptTextStyle.copy(color = JasmineCream),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MarigoldGold,
                        unfocusedBorderColor = HairlineOutline
                    )
                )
                Button(
                    onClick = { onUpdatePetName(petNameDraft) },
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("save_pet_name_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MarigoldGold,
                        contentColor = DeepSandalwood
                    )
                ) {
                    Text("Save", style = MaterialTheme.typography.labelLarge)
                }
            }

            HorizontalDivider(color = HairlineOutline)

            // 3b. Avatar Video Engine (Firebase AI Logic Mesh vs Vertex AI gemini-3.8-live Video)
            SectionHeader(
                icon = Icons.Default.Videocam,
                title = "Live Avatar Engine"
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
                    color = RoastedTeak,
                    border = BorderStroke(1.dp, HairlineOutline)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "3D GLB Avatar Model (SceneView + Filament)",
                            style = MaterialTheme.typography.titleSmall,
                            color = SoftAmberGlow
                        )
                        val glbStatus = when (glbModelSource) {
                            is GlbModelSource.BundledAsset -> "Loaded from assets/${glbModelSource.assetPath}"
                            is GlbModelSource.LocalFile -> "Loaded imported amma.glb from device storage"
                            is GlbModelSource.Missing -> "Place amma.glb in app/src/main/assets/amma.glb or import below."
                        }
                        Text(
                            text = glbStatus,
                            style = MaterialTheme.typography.bodySmall,
                            color = WarmTaupe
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
                                    containerColor = MarigoldGold,
                                    contentColor = DeepSandalwood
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
                                    border = BorderStroke(1.dp, HairlineOutline)
                                ) {
                                    Text(
                                        text = stringResource(R.string.avatar_3d_remove_imported),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SoftIvory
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
                    color = RoastedTeak,
                    border = BorderStroke(1.dp, HairlineOutline)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Vertex AI Avatar Source (gemini-3.8-live)",
                            style = MaterialTheme.typography.titleSmall,
                            color = SoftAmberGlow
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
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable {
                                                avatarNameDraft = avatarName
                                                onUpdatePrebuiltAvatarName(avatarName)
                                            }
                                            .minimumInteractiveComponentSize()
                                            .testTag("avatar_name_chip_${avatarName.lowercase()}"),
                                        shape = CircleShape,
                                        color = if (active) MarigoldGold.copy(alpha = 0.25f) else WarmEspresso,
                                        border = BorderStroke(
                                            1.dp,
                                            if (active) MarigoldGold else HairlineOutline
                                        )
                                    ) {
                                        Text(
                                            text = avatarName,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (active) SoftAmberGlow else SoftIvory,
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
                                        focusedBorderColor = MarigoldGold,
                                        unfocusedBorderColor = HairlineOutline
                                    )
                                )
                                Button(
                                    onClick = { onUpdatePrebuiltAvatarName(avatarNameDraft) },
                                    modifier = Modifier
                                        .height(50.dp)
                                        .testTag("save_avatar_name_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MarigoldGold,
                                        contentColor = DeepSandalwood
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
                            color = WarmTaupe
                        )
                    }
                }
            }

            HorizontalDivider(color = HairlineOutline)

            // 4. Mother's Portrait & Animation Controls
            SectionHeader(
                icon = Icons.Default.FaceRetouchingNatural,
                title = stringResource(R.string.settings_avatar_section)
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
                        containerColor = MarigoldGold,
                        contentColor = DeepSandalwood
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.AddAPhoto,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Upload Photo", style = MaterialTheme.typography.labelLarge)
                }

                OutlinedButton(
                    onClick = onCalibrateFace,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("settings_calibrate_face_button"),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, HairlineOutline)
                ) {
                    Text(
                        text = "Align Eyes & Lips",
                        style = MaterialTheme.typography.labelLarge,
                        color = SoftIvory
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
                    border = BorderStroke(1.dp, HairlineOutline)
                ) {
                    Icon(
                        imageVector = Icons.Default.Restore,
                        contentDescription = null,
                        tint = WarmTaupe,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.settings_reset_portrait),
                        color = SoftIvory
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
                        color = JasmineCream
                    )
                    Text(
                        text = "${(settings.animationExpressiveness * 100).toInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = SoftAmberGlow
                    )
                }
                Slider(
                    value = settings.animationExpressiveness,
                    onValueChange = onUpdateExpressiveness,
                    valueRange = 0.4f..1.25f,
                    colors = SliderDefaults.colors(
                        thumbColor = MarigoldGold,
                        activeTrackColor = MarigoldGold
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
                    text = stringResource(R.string.settings_show_transcript),
                    style = MaterialTheme.typography.bodyLarge,
                    color = JasmineCream
                )
                Switch(
                    checked = settings.showTranscript,
                    onCheckedChange = onToggleShowTranscript,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = DeepSandalwood,
                        checkedTrackColor = MarigoldGold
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
                    text = stringResource(R.string.settings_show_lipsync_debug),
                    style = MaterialTheme.typography.bodyLarge,
                    color = JasmineCream
                )
                Switch(
                    checked = isLipSyncDebugVisible,
                    onCheckedChange = onToggleLipSyncDebug,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = DeepSandalwood,
                        checkedTrackColor = MarigoldGold
                    ),
                    modifier = Modifier.testTag("show_lipsync_debug_switch")
                )
            }

            HorizontalDivider(color = HairlineOutline)

            // 4b. Automatic GitHub App Updates
            AppUpdatesSettingsCard(
                currentVersion = currentVersion,
                autoCheckUpdates = settings.autoCheckUpdates,
                updateState = updateState,
                onToggleAutoCheckUpdates = onToggleAutoCheckUpdates,
                onCheckForUpdatesNow = onCheckForUpdatesNow,
                onOpenGitHubUrl = onOpenUpdateUrl
            )

            HorizontalDivider(color = HairlineOutline)

            // 5. Transparent Architecture & Companion Notice
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = RoastedTeak,
                border = BorderStroke(1.dp, HairlineOutline)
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
                            tint = SoftAmberGlow,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.settings_architecture_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = SoftAmberGlow
                        )
                    }
                    Text(
                        text = stringResource(R.string.settings_architecture_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftIvory
                    )
                    Text(
                        text = stringResource(R.string.settings_companion_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = WarmTaupe
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SectionHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MarigoldGold,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = SoftAmberGlow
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
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) MarigoldGold.copy(alpha = 0.16f) else RoastedTeak,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MarigoldGold else HairlineOutline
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
                        color = if (selected) SoftAmberGlow else JasmineCream
                    )
                    if (badge != null) {
                        Text(
                            text = badge,
                            style = TamilCaptionTextStyle,
                            color = MarigoldGold
                        )
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = WarmTaupe
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Selected",
                    tint = MarigoldGold,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
