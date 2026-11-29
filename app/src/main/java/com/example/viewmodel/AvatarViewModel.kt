package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.avatar.AudioFrameMetrics
import com.example.avatar.Avatar3DPose
import com.example.avatar.AvatarAnimationController
import com.example.avatar.GlbAssetLocator
import com.example.avatar.GlbAvatarRig
import com.example.avatar.GlbModelSource
import com.example.avatar.LipSyncController
import com.example.avatar.LipSyncFrame
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Snapshot of discovered morph-target blendshapes and skeletal joints on a loaded `amma.glb` model.
 */
@Immutable
data class AvatarRigCapabilities(
    val blendshapeEntityCount: Int = 0,
    val totalMappedChannels: Int = 0,
    val hasJawBlendshape: Boolean = false,
    val hasVisemeBlendshapes: Boolean = false,
    val hasBlinkBlendshapes: Boolean = false,
    val hasSmileBlendshapes: Boolean = false,
    val hasEyebrowBlendshapes: Boolean = false,
    val hasHeadBone: Boolean = false,
    val hasNeckBone: Boolean = false,
    val hasJawBone: Boolean = false,
    val hasSpineBone: Boolean = false
) {
    companion object {
        fun fromRig(rig: GlbAvatarRig): AvatarRigCapabilities = AvatarRigCapabilities(
            blendshapeEntityCount = rig.morphBindings.size,
            totalMappedChannels = rig.morphBindings.sumOf { it.indexToChannel.size },
            hasJawBlendshape = rig.hasJawBlendshape,
            hasVisemeBlendshapes = rig.hasVisemeBlendshapes,
            hasBlinkBlendshapes = rig.hasBlinkBlendshapes,
            hasSmileBlendshapes = rig.hasSmileBlendshapes,
            hasEyebrowBlendshapes = rig.hasEyebrowBlendshapes,
            hasHeadBone = rig.headEntity != null,
            hasNeckBone = rig.neckEntity != null,
            hasJawBone = rig.jawEntity != null,
            hasSpineBone = rig.spineEntity != null
        )
    }
}

/**
 * Immutable UI state managed by [AvatarViewModel] for the SceneView + Filament 3D mother avatar.
 */
@Immutable
data class AvatarUiState(
    val modelSource: GlbModelSource = GlbModelSource.Missing(
        GlbAssetLocator.DEFAULT_ASSET_PATHS.map { "app/src/main/assets/$it" }
    ),
    val isLoadingModel: Boolean = false,
    val isModelReady: Boolean = false,
    val isLifecyclePaused: Boolean = false,
    val loadError: String? = null,
    val rigCapabilities: AvatarRigCapabilities = AvatarRigCapabilities(),
    val currentPose: Avatar3DPose = Avatar3DPose(),
    val lipSyncFrame: LipSyncFrame = LipSyncFrame(),
    val smileControlOffset: Float = 0f,
    val eyebrowControlOffset: Float = 0f,
    val expressiveness: Float = 0.85f
)

/**
 * Dedicated MVVM ViewModel managing the custom rigged 3D mother character (`amma.glb`):
 *  - Resolves `app/src/main/assets/avatars/amma.glb` (primary), legacy fallbacks, or user-imported `.glb`.
 *  - Tracks SceneView + Google Filament rig readiness, blendshape/bone capabilities, and load errors.
 *  - Coordinates [AvatarAnimationController] and [LipSyncController] connected to Gemini Live audio.
 *  - Exposes smile & eyebrow expression controls and safe Android lifecycle pause/resume/cleanup.
 */
class AvatarViewModel(
    val animationController: AvatarAnimationController = AvatarAnimationController(),
    private val appContext: Context? = null
) : ViewModel() {

    val lipSyncController: LipSyncController
        get() = animationController.lipSyncController

    private val _uiState = MutableStateFlow(
        AvatarUiState(
            currentPose = animationController.currentPose,
            lipSyncFrame = lipSyncController.latestFrame
        )
    )
    val uiState: StateFlow<AvatarUiState> = _uiState.asStateFlow()

    /**
     * Synchronizes the active [GlbModelSource] (e.g. from [AmmaViewModel] settings or asset scan).
     */
    fun syncModelSource(source: GlbModelSource) {
        _uiState.update { state ->
            if (state.modelSource == source) {
                state
            } else {
                state.copy(
                    modelSource = source,
                    isLoadingModel = source !is GlbModelSource.Missing,
                    isModelReady = false,
                    loadError = null,
                    rigCapabilities = if (source is GlbModelSource.Missing) {
                        AvatarRigCapabilities()
                    } else {
                        state.rigCapabilities
                    }
                )
            }
        }
    }

    /**
     * Scans `app/src/main/assets/avatars/amma.glb` (and fallbacks) or [customGlbPath] on an IO thread.
     */
    fun resolveModel(context: Context? = appContext, customGlbPath: String? = null) {
        val ctx = context ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingModel = true, loadError = null) }
            val resolved = withContext(Dispatchers.IO) {
                GlbAssetLocator.resolve(ctx, customGlbPath)
            }
            syncModelSource(resolved)
        }
    }

    /**
     * Imports a user-selected `.glb` model via Android's zero-permission Document Picker,
     * validates its glTF 2.0 binary header, and updates [AvatarUiState].
     */
    fun importGlbFromUri(
        uri: Uri,
        context: Context? = appContext,
        onImported: (String) -> Unit = {}
    ) {
        val ctx = context ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingModel = true, loadError = null) }
            val result = withContext(Dispatchers.IO) {
                GlbAssetLocator.importGlbFromUri(ctx, uri)
            }
            result.onSuccess { savedFile ->
                syncModelSource(GlbModelSource.LocalFile(savedFile.absolutePath))
                onImported(savedFile.absolutePath)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingModel = false,
                        isModelReady = false,
                        loadError = err.localizedMessage
                            ?: "Selected file is not a valid binary .glb (glTF 2.0) model."
                    )
                }
            }
        }
    }

    /**
     * Called by `AvatarRenderer` once Filament parses `amma.glb` and inspects its rig.
     */
    fun onModelRigLoaded(rig: GlbAvatarRig) {
        _uiState.update {
            it.copy(
                isLoadingModel = false,
                isModelReady = true,
                loadError = null,
                rigCapabilities = AvatarRigCapabilities.fromRig(rig)
            )
        }
    }

    /**
     * Called by `AvatarRenderer` if reading or parsing `amma.glb` fails.
     */
    fun onModelLoadFailed(reason: String) {
        _uiState.update {
            it.copy(
                isLoadingModel = false,
                isModelReady = false,
                loadError = reason
            )
        }
    }

    /**
     * Connects live Gemini Live conversation audio frames to [LipSyncController].
     */
    fun onAudioPlaybackState(
        isPlaying: Boolean,
        metrics: AudioFrameMetrics,
        playbackDurationAdvanceMs: Long = 0L
    ) {
        lipSyncController.updateAudioPlaybackState(
            isPlaying = isPlaying,
            metrics = metrics,
            playbackDurationAdvanceMs = playbackDurationAdvanceMs
        )
    }

    /**
     * Enqueues live Tamil/English transcript deltas for viseme heuristic shaping.
     */
    fun enqueueSpokenTranscript(deltaText: String) {
        animationController.enqueueSpokenTranscript(deltaText)
    }

    /**
     * Advances a single animation frame (used in unit tests or headless controllers).
     */
    fun stepAnimationFrame(
        deltaSec: Float,
        audioAmplitude: Float,
        isAiSpeechPlaying: Boolean,
        isUserListening: Boolean = false,
        userMicLevel: Float = 0f,
        isUserSpeaking: Boolean = false
    ): Avatar3DPose {
        if (_uiState.value.isLifecyclePaused) {
            return _uiState.value.currentPose
        }
        val pose = animationController.step(
            deltaSec = deltaSec,
            audioAmplitude = audioAmplitude,
            isAiSpeechPlaying = isAiSpeechPlaying,
            isUserListening = isUserListening,
            userMicLevel = userMicLevel,
            expressiveness = _uiState.value.expressiveness,
            isUserSpeaking = isUserSpeaking
        )
        onRenderFrameSynced(lipSyncController.latestFrame, pose)
        return pose
    }

    /**
     * Receives synchronized per-frame animation & lip-sync telemetry from `AvatarRenderer`.
     */
    fun onRenderFrameSynced(
        frame: LipSyncFrame,
        pose: Avatar3DPose = animationController.currentPose
    ) {
        _uiState.update {
            it.copy(
                lipSyncFrame = frame,
                currentPose = pose
            )
        }
    }

    /**
     * Updates warm smile intensity bias (`-0.30f..0.40f`) on [AvatarAnimationController].
     */
    fun updateSmileControl(offset: Float) {
        val clamped = offset.coerceIn(-0.30f, 0.40f)
        animationController.setExpressionControls(smileOffset = clamped)
        _uiState.update { it.copy(smileControlOffset = clamped) }
    }

    /**
     * Updates eyebrow lift/expressiveness bias (`-0.30f..0.40f`) on [AvatarAnimationController].
     */
    fun updateEyebrowControl(offset: Float) {
        val clamped = offset.coerceIn(-0.30f, 0.40f)
        animationController.setExpressionControls(eyebrowOffset = clamped)
        _uiState.update { it.copy(eyebrowControlOffset = clamped) }
    }

    fun updateExpressiveness(value: Float) {
        _uiState.update { it.copy(expressiveness = value.coerceIn(0.35f, 1.30f)) }
    }

    /**
     * Pauses 3D animation stepping cleanly when the host Android lifecycle enters background.
     */
    fun onLifecyclePaused() {
        lipSyncController.onPlaybackStoppedOrInterrupted()
        _uiState.update { it.copy(isLifecyclePaused = true) }
    }

    /**
     * Resumes 3D animation stepping cleanly when the host Android lifecycle returns to foreground.
     */
    fun onLifecycleResumed() {
        _uiState.update { it.copy(isLifecyclePaused = false) }
    }

    override fun onCleared() {
        super.onCleared()
        animationController.reset()
    }

    companion object {
        fun provideFactory(
            animationController: AvatarAnimationController,
            application: Application? = null
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return AvatarViewModel(
                    animationController = animationController,
                    appContext = application
                ) as T
            }
        }
    }
}
