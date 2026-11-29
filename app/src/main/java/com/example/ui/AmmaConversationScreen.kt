package com.example.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.avatar.AvatarAnimationController
import com.example.avatar.GlbAvatarRig
import com.example.avatar.LipSyncFrame
import com.example.avatar.TalkingMode
import com.example.avatar.TouchReactionType
import com.example.data.AmmaAvatarEngine
import com.example.data.AppFontColorPreset
import com.example.data.AppFontSize
import com.example.data.AppThemePreset
import com.example.data.AppUiLanguage
import com.example.data.AvatarAnimationState
import com.example.data.CallConnectionState
import com.example.data.VertexAvatarSource
import com.example.ui.components.AnimatedMotherAvatar
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.AvatarRenderer
import com.example.ui.components.CallControlDock
import com.example.ui.components.FaceCalibrationOverlay
import com.example.ui.components.LipSyncDebugPanel
import com.example.ui.components.LiveVideoAvatarPlayer
import com.example.ui.components.ReleaseHistoryDialog
import com.example.ui.components.SettingsSheet
import com.example.ui.components.TalkingTomModeSwitcher
import com.example.ui.components.TalkingTomReactionEffectsLayer
import com.example.ui.components.TalkingTomSideActionRail
import com.example.ui.components.TranscriptOverlay
import com.example.update.AppUpdateState
import com.example.update.GitHubAppUpdateChecker
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.ConnectingAmber
import com.example.ui.theme.DeepSandalwood
import com.example.ui.theme.EndCallCrimson
import com.example.ui.theme.HairlineOutline
import com.example.ui.theme.JasmineCream
import com.example.ui.theme.ListeningEmerald
import com.example.ui.theme.LocalAmmaColors
import com.example.ui.theme.LocalAmmaTamilTypography
import com.example.ui.theme.MarigoldGold
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.SoftAmberGlow
import com.example.ui.theme.SoftIvory
import com.example.ui.theme.TamilCaptionTextStyle
import com.example.ui.theme.WarmEspresso
import com.example.ui.theme.WarmGlassElevated
import com.example.ui.theme.WarmGlassSurface
import com.example.ui.theme.WarmTaupe
import com.example.viewmodel.AmmaUiState
import com.example.viewmodel.AmmaViewModel
import com.example.viewmodel.AvatarViewModel

/**
 * Primary Amma AI screen hosting the full-screen photorealistic talking mother avatar,
 * live status indicator, zero-permission Photo Picker upload, runtime microphone permissions,
 * Tamil/English live transcript, face landmark calibration, and settings sheet.
 */
@Composable
fun AmmaConversationRoute(
    viewModel: AmmaViewModel,
    avatarViewModel: AvatarViewModel? = null,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val animState by viewModel.avatarAnimState.collectAsStateWithLifecycle()
    val lipSyncFrame by viewModel.lipSyncFrame.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Speak Amma's loving welcome message aloud every time the app starts/opens
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.onAppStarted()
                Lifecycle.Event.ON_STOP -> viewModel.onAppStopped()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(uiState.glbModelSource, avatarViewModel) {
        avatarViewModel?.syncModelSource(uiState.glbModelSource)
    }

    LaunchedEffect(uiState.settings.animationExpressiveness, avatarViewModel) {
        avatarViewModel?.updateExpressiveness(uiState.settings.animationExpressiveness)
    }

    var showMicRationaleDialog by remember { mutableStateOf(false) }

    // Zero-permission Android Photo Picker (Google Play policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.importMotherPhoto(uri)
        }
    }

    // Runtime RECORD_AUDIO permission request
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startActiveMode()
        } else {
            showMicRationaleDialog = true
        }
    }

    val requestStartCall: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.startActiveMode()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Zero-permission Android Document Picker for importing amma.glb directly
    val glbPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importGlbModel(uri)
        }
    }

    val launchGlbImportPicker: () -> Unit = {
        glbPickerLauncher.launch(arrayOf("model/gltf-binary", "application/octet-stream", "*/*"))
    }

    val launchMotherPhotoPicker: () -> Unit = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val openVerifiedGitHubUpdateUrl: (String) -> Unit = { rawUrl ->
        val safeUrl = GitHubAppUpdateChecker.sanitizeGitHubRepoUrl(rawUrl)
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    AmmaConversationContent(
        uiState = uiState,
        animState = animState,
        lipSyncFrame = lipSyncFrame,
        avatar3DAnimationController = avatarViewModel?.animationController ?: viewModel.avatar3DAnimationController,
        on3DLipSyncFrame = { frame ->
            viewModel.on3DLipSyncFrame(frame)
            avatarViewModel?.onRenderFrameSynced(frame)
        },
        on3DRigLoaded = { rig -> avatarViewModel?.onModelRigLoaded(rig) },
        on3DLoadFailure = { err -> avatarViewModel?.onModelLoadFailed(err) },
        on3DLifecyclePausedChanged = { paused ->
            if (paused) avatarViewModel?.onLifecyclePaused() else avatarViewModel?.onLifecycleResumed()
        },
        onToggleLipSyncDebug = { viewModel.toggleLipSyncDebug() },
        onAvatarTap = viewModel::onAvatarTap,
        onTriggerReaction = { type -> viewModel.triggerReaction(type) },
        onSelectTalkingMode = viewModel::selectTalkingMode,
        onCycleVoicePitch = viewModel::cycleVoicePitch,
        videoChunkFlow = viewModel.videoChunkFlow,
        onVideoPlaybackStateChanged = viewModel::onVideoPlaybackStateChanged,
        onStartConversation = requestStartCall,
        onEndConversation = viewModel::endConversation,
        onToggleMute = viewModel::toggleMute,
        onInterruptAmma = viewModel::interruptAmma,
        onToggleKeyboard = viewModel::toggleTextComposer,
        onSendText = viewModel::sendTextMessage,
        onToggleTranscriptExpand = viewModel::toggleTranscriptExpanded,
        onUploadPhoto = launchMotherPhotoPicker,
        onImportGlb = launchGlbImportPicker,
        onClearImportedGlb = viewModel::clearImportedGlb,
        onToggleCalibration = viewModel::toggleCalibrationMode,
        onUpdateLandmarks = viewModel::updateLandmarks,
        onAutoDetectLandmarks = viewModel::autoDetectLandmarksOnCurrentPortrait,
        onOpenSettings = { viewModel.toggleSettings(true) },
        onCloseSettings = { viewModel.toggleSettings(false) },
        onSelectLanguage = viewModel::updateLanguage,
        onSelectVoice = viewModel::updateVoice,
        onSelectVoiceEngine = viewModel::updateVoiceEngine,
        onSwitchToFreeLocalVoice = viewModel::switchToFreeLocalVoiceAndRetry,
        onUpdatePetName = viewModel::updatePetName,
        onSelectAvatarEngine = viewModel::updateAvatarEngine,
        onSelectVertexAvatarSource = viewModel::updateVertexAvatarSource,
        onUpdatePrebuiltAvatarName = viewModel::updatePrebuiltAvatarName,
        onRestoreDefaultPortrait = viewModel::restoreDefaultPortrait,
        onUpdateExpressiveness = viewModel::updateExpressiveness,
        onToggleShowTranscript = viewModel::updateShowTranscript,
        onToggleAutoCheckUpdates = viewModel::updateAutoCheckUpdates,
        onCheckForUpdatesNow = { viewModel.checkForAppUpdates(userInitiated = true) },
        onDismissUpdateDialog = viewModel::dismissUpdatePrompt,
        onOpenUpdateUrl = openVerifiedGitHubUpdateUrl,
        onOpenReleaseHistory = viewModel::openReleaseHistory,
        onCloseReleaseHistory = viewModel::closeReleaseHistory,
        onToggleHideAllButtons = viewModel::updateHideAllButtons,
        onApplyFontSize = viewModel::updateFontSize,
        onSelectAppUiLanguage = viewModel::updateAppUiLanguage,
        onApplyThemeAndFontColor = viewModel::updateThemeAndFontColor,
        onDismissError = viewModel::dismissError,
        modifier = modifier
    )

    if (showMicRationaleDialog) {
        AlertDialog(
            onDismissRequest = { showMicRationaleDialog = false },
            containerColor = WarmEspresso,
            titleContentColor = SoftAmberGlow,
            textContentColor = SoftIvory,
            title = { Text(stringResource(R.string.mic_permission_title)) },
            text = { Text(stringResource(R.string.mic_permission_rationale)) },
            confirmButton = {
                Button(
                    onClick = {
                        showMicRationaleDialog = false
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MarigoldGold,
                        contentColor = DeepSandalwood
                    )
                ) {
                    Text(stringResource(R.string.mic_permission_grant))
                }
            },
            dismissButton = {
                TextButton(onClick = { showMicRationaleDialog = false }) {
                    Text(stringResource(R.string.action_dismiss_error), color = WarmTaupe)
                }
            }
        )
    }
}

@Composable
fun AmmaConversationContent(
    uiState: AmmaUiState,
    animState: AvatarAnimationState,
    lipSyncFrame: LipSyncFrame = LipSyncFrame(),
    avatar3DAnimationController: AvatarAnimationController = remember { AvatarAnimationController() },
    on3DLipSyncFrame: (LipSyncFrame) -> Unit = {},
    on3DRigLoaded: (GlbAvatarRig) -> Unit = {},
    on3DLoadFailure: (String) -> Unit = {},
    on3DLifecyclePausedChanged: (Boolean) -> Unit = {},
    onToggleLipSyncDebug: () -> Unit = {},
    onAvatarTap: (normX: Float, normY: Float) -> Unit = { _, _ -> },
    onTriggerReaction: (TouchReactionType) -> Unit = {},
    onSelectTalkingMode: (TalkingMode) -> Unit = {},
    onCycleVoicePitch: () -> Unit = {},
    videoChunkFlow: Flow<ByteArray> = emptyFlow(),
    onVideoPlaybackStateChanged: (Boolean) -> Unit = {},
    onStartConversation: () -> Unit,
    onEndConversation: () -> Unit,
    onToggleMute: () -> Unit,
    onInterruptAmma: () -> Unit,
    onToggleKeyboard: () -> Unit,
    onSendText: (String) -> Unit,
    onToggleTranscriptExpand: () -> Unit,
    onUploadPhoto: () -> Unit,
    onImportGlb: () -> Unit = {},
    onClearImportedGlb: () -> Unit = {},
    onToggleCalibration: (Boolean) -> Unit,
    onUpdateLandmarks: (com.example.data.FacialLandmarks) -> Unit,
    onAutoDetectLandmarks: () -> Unit,
    onOpenSettings: () -> Unit,
    onCloseSettings: () -> Unit,
    onSelectLanguage: (com.example.data.AmmaLanguage) -> Unit,
    onSelectVoice: (com.example.data.AmmaVoice) -> Unit,
    onSelectVoiceEngine: (com.example.data.AmmaVoiceEngine) -> Unit = {},
    onSwitchToFreeLocalVoice: () -> Unit = {},
    onUpdatePetName: (String) -> Unit,
    onSelectAvatarEngine: (AmmaAvatarEngine) -> Unit = {},
    onSelectVertexAvatarSource: (VertexAvatarSource) -> Unit = {},
    onUpdatePrebuiltAvatarName: (String) -> Unit = {},
    onRestoreDefaultPortrait: () -> Unit,
    onUpdateExpressiveness: (Float) -> Unit,
    onToggleShowTranscript: (Boolean) -> Unit,
    onToggleAutoCheckUpdates: (Boolean) -> Unit = {},
    onCheckForUpdatesNow: () -> Unit = {},
    onDismissUpdateDialog: () -> Unit = {},
    onOpenUpdateUrl: (String) -> Unit = {},
    onOpenReleaseHistory: () -> Unit = {},
    onCloseReleaseHistory: () -> Unit = {},
    onToggleHideAllButtons: (Boolean) -> Unit = {},
    onApplyFontSize: (AppFontSize) -> Unit = {},
    onSelectAppUiLanguage: (AppUiLanguage) -> Unit = {},
    onApplyThemeAndFontColor: (AppThemePreset, AppFontColorPreset, Int) -> Unit = { _, _, _ -> },
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAmmaColors.current
    val strings = LocalAppStrings.current
    val tamilTypography = LocalAmmaTamilTypography.current

    // Hide All Buttons — Immersive Mode temporary reveal state (auto-hides after 5 seconds)
    var immersiveControlsRevealed by remember { mutableStateOf(false) }
    var immersiveRevealToken by remember { mutableIntStateOf(0) }

    LaunchedEffect(uiState.settings.hideAllButtons) {
        if (!uiState.settings.hideAllButtons) {
            immersiveControlsRevealed = false
        }
    }

    LaunchedEffect(uiState.settings.hideAllButtons, immersiveControlsRevealed, immersiveRevealToken) {
        if (uiState.settings.hideAllButtons && immersiveControlsRevealed) {
            delay(5_000L)
            immersiveControlsRevealed = false
        }
    }

    val isImmersiveHidden = uiState.settings.hideAllButtons && !immersiveControlsRevealed

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Full-Screen Mother Avatar Layer (2D Interactive Portrait Mesh, 3D GLB, or Vertex Video)
        if (!uiState.isCalibrationMode &&
            uiState.settings.avatarEngine == AmmaAvatarEngine.AVATAR_3D_GLB
        ) {
            AvatarRenderer(
                modelSource = uiState.glbModelSource,
                animationController = avatar3DAnimationController,
                audioAmplitude = animState.speakingEnergy,
                isAiSpeechPlaying = uiState.isAmmaSpeaking && animState.speakingEnergy > 0.015f,
                isUserListening = uiState.connectionState == CallConnectionState.LISTENING && !uiState.isMicMuted,
                userMicLevel = uiState.micLevel,
                expressiveness = uiState.settings.animationExpressiveness,
                connectionState = uiState.connectionState,
                isUserSpeaking = uiState.isUserSpeaking,
                onLipSyncFrameUpdated = on3DLipSyncFrame,
                onRigLoaded = on3DRigLoaded,
                onLoadFailure = on3DLoadFailure,
                onLifecyclePausedChanged = on3DLifecyclePausedChanged,
                onImportGlbClick = onImportGlb,
                onSwitchToPhotoMesh = { onSelectAvatarEngine(AmmaAvatarEngine.FIREBASE_MESH) }
            )
        } else {
            AnimatedMotherAvatar(
                bitmap = uiState.portraitBitmap,
                landmarks = uiState.settings.landmarks,
                animState = animState,
                connectionState = uiState.connectionState,
                isCalibrationMode = uiState.isCalibrationMode,
                onAvatarTap = onAvatarTap
            )

            // 1b. Native 24 FPS Vertex AI Live Video Avatar Layer (when Vertex engine is active)
            if (!uiState.isCalibrationMode &&
                uiState.settings.avatarEngine == AmmaAvatarEngine.VERTEX_LIVE_VIDEO &&
                uiState.connectionState != CallConnectionState.IDLE
            ) {
                LiveVideoAvatarPlayer(
                    videoChunkFlow = videoChunkFlow,
                    latestVideoFrame = uiState.latestVideoFrame,
                    flushSignal = uiState.videoFlushSignal,
                    onPlaybackStateChanged = onVideoPlaybackStateChanged
                )
            }
        }

        // 1c. Talking Tom Playful Particle Burst & Tamil Speech Bubble Layer
        if (!uiState.isCalibrationMode) {
            TalkingTomReactionEffectsLayer(
                activeReaction = uiState.activeReaction
            )
        }

        if (uiState.isCalibrationMode) {
            FaceCalibrationOverlay(
                bitmap = uiState.portraitBitmap,
                landmarks = uiState.settings.landmarks,
                isDetecting = uiState.isDetectingLandmarks,
                onLandmarksChange = onUpdateLandmarks,
                onAutoDetect = onAutoDetectLandmarks,
                onDone = { onToggleCalibration(false) }
            )
        } else if (isImmersiveHidden) {
            // Immersive Mode ("Hide All Buttons" ON): full-screen avatar + clean subtitles only.
            // Single tap reveals controls for 5s; double-tap or downward swipe exits immersive mode.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        var dragAccumulator = 0f
                        detectVerticalDragGestures(
                            onDragStart = { dragAccumulator = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                dragAccumulator += dragAmount
                                if (dragAccumulator > 140f) {
                                    dragAccumulator = 0f
                                    onToggleHideAllButtons(false)
                                }
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = {
                                immersiveControlsRevealed = true
                                immersiveRevealToken++
                            },
                            onDoubleTap = {
                                onToggleHideAllButtons(false)
                            }
                        )
                    }
                    .semantics {
                        onClick(label = strings.immersiveTapHint) {
                            immersiveControlsRevealed = true
                            immersiveRevealToken++
                            true
                        }
                    }
                    .testTag("immersive_gesture_surface")
            ) {
                ImmersiveSubtitlesOverlay(
                    uiState = uiState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 22.dp)
                        .widthIn(max = 600.dp)
                )
            }
        } else {
            // 2. Top Translucent Status Pill & Quick Actions
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .zIndex(if (!uiState.errorMessage.isNullOrBlank() && !uiState.isSettingsOpen) 3f else 0f)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .widthIn(max = 600.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // When controls are temporarily revealed during Immersive Mode, offer 1-tap Exit + 5s notice
                if (uiState.settings.hideAllButtons && immersiveControlsRevealed) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = { onToggleHideAllButtons(false) },
                            shape = CircleShape,
                            color = colors.accent,
                            modifier = Modifier.testTag("exit_immersive_mode_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Visibility,
                                    contentDescription = null,
                                    tint = colors.onAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = strings.exitImmersiveMode,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.onAccent
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = colors.glassElevated,
                            border = BorderStroke(1.dp, colors.border)
                        ) {
                            Text(
                                text = strings.immersiveAutoHideBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.accentGlow,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                TopHudBar(
                    connectionState = uiState.connectionState,
                    isLipSyncDebugVisible = uiState.isLipSyncDebugVisible,
                    onToggleLipSyncDebug = onToggleLipSyncDebug,
                    onUploadPhoto = onUploadPhoto,
                    onOpenSettings = onOpenSettings
                )

                // Classic Talking Tom Quick-Reaction Pill Bar (cleanly stacked under TopHudBar)
                TalkingTomSideActionRail(
                    voicePitchPreset = uiState.voicePitchPreset,
                    talkingMode = uiState.talkingMode,
                    onHeartClick = { onTriggerReaction(TouchReactionType.HEART_LOVE) },
                    onCoffeeClick = { onTriggerReaction(TouchReactionType.FILTER_COFFEE) },
                    onLaughClick = { onTriggerReaction(TouchReactionType.LAUGH) },
                    onCyclePitchClick = onCycleVoicePitch
                )

                // Real-time Tamil Lip-Sync Telemetry Debug Panel
                AnimatedVisibility(
                    visible = uiState.isLipSyncDebugVisible,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    LipSyncDebugPanel(
                        frame = lipSyncFrame,
                        onClose = onToggleLipSyncDebug
                    )
                }

                // Landmark auto-detection indicator
                AnimatedVisibility(
                    visible = uiState.isDetectingLandmarks,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Surface(
                        shape = CircleShape,
                        color = colors.glassElevated,
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = colors.accent
                            )
                            Text(
                                text = stringResource(R.string.calibration_detecting),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.accentGlow
                            )
                        }
                    }
                }

                // Transparent Error Banner (surfaces real connection / quota / App Check / mic errors)
                AnimatedVisibility(
                    visible = !uiState.errorMessage.isNullOrBlank(),
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    ErrorBanner(
                        message = uiState.errorMessage.orEmpty(),
                        showLocalVoiceFallback = uiState.isQuotaFallbackSuggested,
                        onSwitchToFreeLocalVoice = onSwitchToFreeLocalVoice,
                        onRetry = onStartConversation,
                        onDismiss = onDismissError
                    )
                }
            }

            // 3. Bottom Transcript Overlay, Talking Tom Mode Switcher & Conversation Control Dock
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .widthIn(max = 600.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TranscriptOverlay(
                    connectionState = uiState.connectionState,
                    language = uiState.settings.language,
                    petName = uiState.settings.petName,
                    transcripts = uiState.transcripts,
                    showTranscript = uiState.settings.showTranscript,
                    isExpanded = uiState.isTranscriptExpanded,
                    isTextComposerOpen = uiState.isTextComposerOpen,
                    onToggleExpand = onToggleTranscriptExpand,
                    onSendText = onSendText
                )

                TalkingTomModeSwitcher(
                    selectedMode = uiState.talkingMode,
                    echoPhase = uiState.echoPhase,
                    voicePitchPreset = uiState.voicePitchPreset,
                    onSelectMode = onSelectTalkingMode
                )

                CallControlDock(
                    connectionState = uiState.connectionState,
                    isMicMuted = uiState.isMicMuted,
                    isAmmaSpeaking = uiState.isAmmaSpeaking,
                    isTextComposerOpen = uiState.isTextComposerOpen,
                    micSpectrum = uiState.micSpectrum,
                    speakingEnergy = animState.speakingEnergy,
                    talkingMode = uiState.talkingMode,
                    echoPhase = uiState.echoPhase,
                    onStartConversation = onStartConversation,
                    onEndConversation = onEndConversation,
                    onToggleMute = onToggleMute,
                    onInterruptAmma = onInterruptAmma,
                    onToggleKeyboard = onToggleKeyboard,
                    onUploadPhoto = onUploadPhoto
                )
            }
        }

        // 4. Settings Bottom Sheet
        if (uiState.isSettingsOpen) {
            SettingsSheet(
                settings = uiState.settings,
                isVertexConfigured = uiState.isVertexConfigured,
                glbModelSource = uiState.glbModelSource,
                isLipSyncDebugVisible = uiState.isLipSyncDebugVisible,
                onToggleLipSyncDebug = { onToggleLipSyncDebug() },
                onToggleHideAllButtons = onToggleHideAllButtons,
                onApplyFontSize = onApplyFontSize,
                onSelectAppUiLanguage = onSelectAppUiLanguage,
                onApplyThemeAndFontColor = onApplyThemeAndFontColor,
                onSelectLanguage = onSelectLanguage,
                onSelectVoice = onSelectVoice,
                onSelectVoiceEngine = onSelectVoiceEngine,
                onUpdatePetName = onUpdatePetName,
                onSelectAvatarEngine = onSelectAvatarEngine,
                onSelectVertexAvatarSource = onSelectVertexAvatarSource,
                onUpdatePrebuiltAvatarName = onUpdatePrebuiltAvatarName,
                onImportGlb = onImportGlb,
                onClearImportedGlb = onClearImportedGlb,
                onUploadPhoto = onUploadPhoto,
                onCalibrateFace = { onToggleCalibration(true) },
                onRestoreDefaultPortrait = onRestoreDefaultPortrait,
                onUpdateExpressiveness = onUpdateExpressiveness,
                onToggleShowTranscript = onToggleShowTranscript,
                currentVersion = uiState.currentVersionName,
                updateState = uiState.updateState,
                onToggleAutoCheckUpdates = onToggleAutoCheckUpdates,
                onCheckForUpdatesNow = onCheckForUpdatesNow,
                onOpenUpdateUrl = onOpenUpdateUrl,
                onOpenReleaseHistory = onOpenReleaseHistory,
                onDismiss = onCloseSettings
            )
        }

        // 5. Automatic GitHub Release Update Prompt (opens verified GitHub Release in browser)
        val availableUpdate = uiState.updateState as? AppUpdateState.UpdateAvailable
        if (availableUpdate != null && !availableUpdate.isDismissed) {
            AppUpdateDialog(
                currentVersion = availableUpdate.currentVersion,
                updateInfo = availableUpdate.info,
                onOpenGitHubUpdate = { safeUrl ->
                    onOpenUpdateUrl(safeUrl)
                    onDismissUpdateDialog()
                },
                onDismiss = onDismissUpdateDialog
            )
        }

        // 6. GitHub Release History Dialog
        if (uiState.isReleaseHistoryOpen) {
            ReleaseHistoryDialog(
                isLoading = uiState.isLoadingReleaseHistory,
                releases = uiState.releaseHistory,
                errorMessage = uiState.releaseHistoryError,
                onOpenGitHubUrl = onOpenUpdateUrl,
                onDismiss = onCloseReleaseHistory
            )
        }
    }
}

@Composable
private fun ImmersiveSubtitlesOverlay(
    uiState: AmmaUiState,
    modifier: Modifier = Modifier
) {
    val colors = LocalAmmaColors.current
    val strings = LocalAppStrings.current
    val tamilTypography = LocalAmmaTamilTypography.current

    val latestTranscript = uiState.transcripts.lastOrNull()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("immersive_subtitles_overlay"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (latestTranscript != null) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = colors.glassSurface,
                border = BorderStroke(1.dp, colors.border)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = latestTranscript.text,
                        style = tamilTypography.transcript,
                        color = colors.primaryText,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Text(
            text = strings.immersiveTapHint,
            style = MaterialTheme.typography.labelSmall,
            color = colors.mutedText,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun TopHudBar(
    connectionState: CallConnectionState,
    isLipSyncDebugVisible: Boolean,
    onToggleLipSyncDebug: () -> Unit,
    onUploadPhoto: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val colors = LocalAmmaColors.current
    val strings = LocalAppStrings.current
    val tamilTypography = LocalAmmaTamilTypography.current

    val infiniteTransition = rememberInfiniteTransition(label = "status_pulse")
    val dotAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot_alpha"
    )

    val (statusPrimary, statusTa, dotColor) = when (connectionState) {
        CallConnectionState.IDLE -> Triple(
            strings.statusIdle,
            stringResource(R.string.status_idle_tamil),
            colors.accent
        )
        CallConnectionState.CONNECTING -> Triple(
            strings.statusConnecting,
            stringResource(R.string.status_connecting_tamil),
            ConnectingAmber
        )
        CallConnectionState.LISTENING -> Triple(
            strings.statusListening,
            stringResource(R.string.status_listening_tamil),
            ListeningEmerald
        )
        CallConnectionState.SPEAKING -> Triple(
            strings.statusSpeaking,
            stringResource(R.string.status_speaking_tamil),
            colors.accent
        )
        CallConnectionState.MUTED -> Triple(
            strings.statusMuted,
            stringResource(R.string.status_muted_tamil),
            MutedSlate
        )
        CallConnectionState.RECONNECTING -> Triple(
            strings.statusReconnecting,
            stringResource(R.string.status_reconnecting_tamil),
            ConnectingAmber
        )
        CallConnectionState.ERROR -> Triple(
            "Connection issue",
            "மீண்டும் முயற்சிக்கவும்",
            EndCallCrimson
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Live Status Pill
        Surface(
            modifier = Modifier
                .weight(1f, fill = false)
                .testTag("live_status_pill"),
            shape = RoundedCornerShape(24.dp),
            color = colors.glassSurface,
            border = BorderStroke(1.dp, colors.border)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(
                            dotColor.copy(
                                alpha = if (connectionState == CallConnectionState.IDLE) 0.9f else dotAlpha
                            )
                        )
                )
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.accentGlow,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("amma_ai_title")
                        )
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.mutedText
                        )
                        Text(
                            text = statusPrimary,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = statusTa,
                        style = tamilTypography.caption,
                        color = colors.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Top Action Buttons (all >= 48dp accessible touch targets)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TopActionCircleButton(
                icon = Icons.Default.Tune,
                contentDescription = stringResource(R.string.lipsync_debug_toggle),
                testTag = "toggle_lipsync_debug_button",
                isActive = isLipSyncDebugVisible,
                onClick = onToggleLipSyncDebug
            )
            TopActionCircleButton(
                icon = Icons.Default.AddAPhoto,
                contentDescription = stringResource(R.string.action_change_photo),
                testTag = "top_change_photo_button",
                onClick = onUploadPhoto
            )
            TopActionCircleButton(
                icon = Icons.Default.Settings,
                contentDescription = stringResource(R.string.action_open_settings),
                testTag = "settings_button",
                onClick = onOpenSettings
            )
        }
    }
}

@Composable
private fun TopActionCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    testTag: String,
    isActive: Boolean = false,
    onClick: () -> Unit
) {
    val colors = LocalAmmaColors.current
    Surface(
        shape = CircleShape,
        color = if (isActive) colors.accent.copy(alpha = 0.24f) else colors.glassSurface,
        border = BorderStroke(1.dp, if (isActive) colors.accent else colors.border)
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(48.dp)
                .testTag(testTag)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (isActive) colors.accentGlow else colors.secondaryText,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun ErrorBanner(
    message: String,
    showLocalVoiceFallback: Boolean = false,
    onSwitchToFreeLocalVoice: () -> Unit = {},
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("error_banner"),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xE63B1414),
        border = BorderStroke(1.dp, EndCallCrimson.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ErrorOutline,
                    contentDescription = null,
                    tint = Color(0xFFFFB4AB),
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = JasmineCream,
                    modifier = Modifier.weight(1f)
                )
            }
            if (showLocalVoiceFallback) {
                Button(
                    onClick = onSwitchToFreeLocalVoice,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("use_free_local_voice_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MarigoldGold,
                        contentColor = DeepSandalwood
                    )
                ) {
                    Text(
                        text = stringResource(R.string.free_mode_switch_local_voice),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onRetry,
                    modifier = Modifier.testTag("error_retry_button")
                ) {
                    Text(stringResource(R.string.action_retry), color = SoftAmberGlow)
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("error_dismiss_button")
                ) {
                    Text(stringResource(R.string.action_dismiss_error), color = WarmTaupe)
                }
            }
        }
    }
}
