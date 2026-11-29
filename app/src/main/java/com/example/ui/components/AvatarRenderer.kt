package com.example.ui.components

import android.app.ActivityManager
import android.content.Context
import android.util.Log
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.avatar.AvatarAnimationController
import com.example.avatar.GlbAssetLocator
import com.example.avatar.GlbAvatarRig
import com.example.avatar.GlbModelSource
import com.example.avatar.LipSyncFrame
import com.example.data.CallConnectionState
import com.example.ui.theme.DeepSandalwood
import com.example.ui.theme.HairlineOutline
import com.example.ui.theme.JasmineCream
import com.example.ui.theme.MarigoldGold
import com.example.ui.theme.RoastedTeak
import com.example.ui.theme.SoftAmberGlow
import com.example.ui.theme.SoftIvory
import com.example.ui.theme.WarmEspresso
import com.example.ui.theme.WarmGlassElevated
import com.example.ui.theme.WarmTaupe
import com.google.android.filament.Engine
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.Skybox
import com.google.android.filament.View
import io.github.sceneview.Scene
import io.github.sceneview.environment.Environment
import io.github.sceneview.math.Position
import io.github.sceneview.math.Rotation
import io.github.sceneview.node.LightNode
import io.github.sceneview.node.ModelNode
import io.github.sceneview.rememberCameraNode
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberEnvironmentLoader
import io.github.sceneview.rememberMainLightNode
import io.github.sceneview.rememberModelLoader
import io.github.sceneview.rememberNodes
import io.github.sceneview.rememberView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import kotlin.math.cos
import kotlin.math.sin

private const val TAG = "AvatarRenderer"

/**
 * Full-screen 3D mother avatar renderer backed by **SceneView + Google Filament**.
 *
 * - Loads `amma.glb` from Android assets (`app/src/main/assets/avatars/amma.glb`, with legacy
 *   fallbacks) or a user-imported GLB file without ever fabricating a fake face.
 * - Configures portrait camera framing and realistic 3-point warm studio lighting + IBL.
 * - Synchronizes per-frame [AvatarAnimationController] poses (breathing, natural blinking,
 *   gentle head motion, smiling, eyebrows, audio-amplitude jaw opening, neutral mouth on silence,
 *   and viseme blendshapes) directly to Filament renderables and skeletal joints.
 * - Handles Android lifecycle pause/resume and cleans up Filament model nodes on dispose.
 * - Gracefully renders [MissingGlbAvatarPlaceholder] with clear replacement instructions when
 *   `amma.glb` is missing or cannot be loaded.
 */
@Composable
fun AvatarRenderer(
    modelSource: GlbModelSource,
    animationController: AvatarAnimationController,
    audioAmplitude: Float,
    isAiSpeechPlaying: Boolean,
    isUserListening: Boolean,
    userMicLevel: Float,
    expressiveness: Float,
    connectionState: CallConnectionState,
    onImportGlbClick: () -> Unit,
    onSwitchToPhotoMesh: () -> Unit,
    isUserSpeaking: Boolean = isUserListening && userMicLevel > 0.08f,
    onLipSyncFrameUpdated: (LipSyncFrame) -> Unit = {},
    onRigLoaded: (GlbAvatarRig) -> Unit = {},
    onLoadFailure: (String) -> Unit = {},
    onLifecyclePausedChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val avatarDescription = stringResource(R.string.avatar_3d_content_description)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF281912),
                        DeepSandalwood,
                        Color(0xFF140B08)
                    )
                )
            )
            .semantics { contentDescription = avatarDescription }
            .testTag("mother_avatar_canvas")
    ) {
        when (modelSource) {
            is GlbModelSource.Missing -> {
                MissingGlbAvatarPlaceholder(
                    searchedLocations = modelSource.searchedLocations,
                    loadError = null,
                    onImportGlbClick = onImportGlbClick,
                    onSwitchToPhotoMesh = onSwitchToPhotoMesh
                )
            }
            is GlbModelSource.BundledAsset,
            is GlbModelSource.LocalFile -> {
                Filament3DAvatarViewport(
                    modelSource = modelSource,
                    animationController = animationController,
                    audioAmplitude = audioAmplitude,
                    isAiSpeechPlaying = isAiSpeechPlaying,
                    isUserListening = isUserListening,
                    isUserSpeaking = isUserSpeaking,
                    userMicLevel = userMicLevel,
                    expressiveness = expressiveness,
                    connectionState = connectionState,
                    onLipSyncFrameUpdated = onLipSyncFrameUpdated,
                    onRigLoaded = onRigLoaded,
                    onLoadFailure = onLoadFailure,
                    onLifecyclePausedChanged = onLifecyclePausedChanged,
                    onImportGlbClick = onImportGlbClick,
                    onSwitchToPhotoMesh = onSwitchToPhotoMesh
                )
            }
        }
    }
}

@Composable
private fun Filament3DAvatarViewport(
    modelSource: GlbModelSource,
    animationController: AvatarAnimationController,
    audioAmplitude: Float,
    isAiSpeechPlaying: Boolean,
    isUserListening: Boolean,
    isUserSpeaking: Boolean,
    userMicLevel: Float,
    expressiveness: Float,
    connectionState: CallConnectionState,
    onLipSyncFrameUpdated: (LipSyncFrame) -> Unit,
    onRigLoaded: (GlbAvatarRig) -> Unit,
    onLoadFailure: (String) -> Unit,
    onLifecyclePausedChanged: (Boolean) -> Unit,
    onImportGlbClick: () -> Unit,
    onSwitchToPhotoMesh: () -> Unit
) {
    val context = LocalContext.current
    val supportsGlEs3 = remember(context) { deviceSupportsOpenGlEs3(context) }
    var glbBuffer by remember(modelSource) { mutableStateOf<ByteBuffer?>(null) }
    var loadError by remember(modelSource) {
        mutableStateOf(
            if (supportsGlEs3) null
            else "This Android device does not support OpenGL ES 3.0 required for 3D Filament rendering. Switch to the 2.5D Photo Mesh fallback."
        )
    }
    var isReadingBuffer by remember(modelSource) { mutableStateOf(supportsGlEs3) }

    LaunchedEffect(modelSource, supportsGlEs3) {
        if (!supportsGlEs3) {
            onLoadFailure(loadError.orEmpty())
            return@LaunchedEffect
        }
        isReadingBuffer = true
        loadError = null
        val compatibility = withContext(Dispatchers.IO) {
            GlbAssetLocator.checkFilamentCompatibility(context, modelSource)
        }
        if (compatibility is GlbAssetLocator.GlbCompatibilityResult.Incompatible) {
            loadError = compatibility.reason
            onLoadFailure(compatibility.reason)
            isReadingBuffer = false
            return@LaunchedEffect
        }
        val loaded = withContext(Dispatchers.IO) {
            GlbAssetLocator.readDirectByteBuffer(context, modelSource)
        }
        if (loaded == null) {
            val reason = "Unable to read a valid glTF 2.0 binary (.glb) header from $modelSource."
            loadError = reason
            onLoadFailure(reason)
        } else {
            glbBuffer = loaded
        }
        isReadingBuffer = false
    }

    if (loadError != null) {
        MissingGlbAvatarPlaceholder(
            searchedLocations = GlbAssetLocator.DEFAULT_ASSET_PATHS.map { "app/src/main/assets/$it" },
            loadError = loadError,
            onImportGlbClick = onImportGlbClick,
            onSwitchToPhotoMesh = onSwitchToPhotoMesh
        )
        return
    }

    if (isReadingBuffer || glbBuffer == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("avatar_3d_loading"),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(color = MarigoldGold, strokeWidth = 3.dp)
                Text(
                    text = stringResource(R.string.avatar_3d_loading),
                    style = MaterialTheme.typography.labelLarge,
                    color = SoftAmberGlow
                )
            }
        }
        return
    }

    FilamentSceneSurface(
        glbBuffer = glbBuffer!!,
        sourceKey = modelSource,
        animationController = animationController,
        audioAmplitude = audioAmplitude,
        isAiSpeechPlaying = isAiSpeechPlaying,
        isUserListening = isUserListening,
        isUserSpeaking = isUserSpeaking,
        userMicLevel = userMicLevel,
        expressiveness = expressiveness,
        connectionState = connectionState,
        onLipSyncFrameUpdated = onLipSyncFrameUpdated,
        onRigLoaded = onRigLoaded,
        onLifecyclePausedChanged = onLifecyclePausedChanged,
        onLoadFailure = { reason ->
            loadError = reason
            onLoadFailure(reason)
        }
    )
}

@Composable
private fun FilamentSceneSurface(
    glbBuffer: ByteBuffer,
    sourceKey: GlbModelSource,
    animationController: AvatarAnimationController,
    audioAmplitude: Float,
    isAiSpeechPlaying: Boolean,
    isUserListening: Boolean,
    isUserSpeaking: Boolean,
    userMicLevel: Float,
    expressiveness: Float,
    connectionState: CallConnectionState,
    onLipSyncFrameUpdated: (LipSyncFrame) -> Unit,
    onRigLoaded: (GlbAvatarRig) -> Unit,
    onLifecyclePausedChanged: (Boolean) -> Unit,
    onLoadFailure: (String) -> Unit
) {
    val latestAmplitude by rememberUpdatedState(audioAmplitude)
    val latestSpeaking by rememberUpdatedState(isAiSpeechPlaying)
    val latestListening by rememberUpdatedState(isUserListening)
    val latestUserSpeaking by rememberUpdatedState(isUserSpeaking)
    val latestMic by rememberUpdatedState(userMicLevel)
    val latestExpressiveness by rememberUpdatedState(expressiveness)
    val latestOnLipSyncFrame by rememberUpdatedState(onLipSyncFrameUpdated)

    val engine = rememberEngine()
    val modelLoader = rememberModelLoader(engine)
    val environmentLoader = rememberEnvironmentLoader(engine)

    // Android phone GPU optimization: configure Filament View ONCE (never inside 60 FPS recomposition)
    // with FXAA, dynamic resolution scaling (0.75x..1.0x), and shadows/SSAO disabled.
    val mobileOptimizedView = rememberView(engine)
    LaunchedEffect(mobileOptimizedView) {
        runCatching {
            mobileOptimizedView.setShadowingEnabled(false)
            mobileOptimizedView.antiAliasing = View.AntiAliasing.FXAA
            mobileOptimizedView.ambientOcclusionOptions = View.AmbientOcclusionOptions().apply {
                enabled = false
            }
            mobileOptimizedView.dynamicResolutionOptions = View.DynamicResolutionOptions().apply {
                enabled = true
                minScale = 0.75f
                maxScale = 1.0f
                quality = View.QualityLevel.MEDIUM
            }
        }
    }

    // Portrait studio 3-point lighting:
    // 1. Warm soft key light (front-left elevated 30 degrees, aimed at portrait face; no shadow map cost)
    val keyLightNode = rememberMainLightNode(engine) {
        intensity = 95_000f
        position = Position(x = -1.2f, y = 1.6f, z = 2.0f)
        lookAt(Position(x = 0f, y = 0.24f, z = 0f))
        isShadowCaster = false
    }

    // 2. Procedural warm studio IBL + deep sandalwood studio skybox (no external HDR required)
    val studioEnvironment = remember(engine) {
        createWarmPortraitEnvironment(engine)
    }

    // Portrait framing camera node (updated automatically once model bounds are inspected)
    val cameraNode = rememberCameraNode(engine) {
        position = Position(x = 0f, y = 0.32f, z = 1.35f)
        lookAt(Position(x = 0f, y = 0.24f, z = 0f))
    }

    val childNodes = rememberNodes {
        // 2b. Soft cool-neutral fill directional light (front-right)
        add(
            LightNode(
                engine = engine,
                type = LightManager.Type.DIRECTIONAL
            ) {
                color(0.84f, 0.90f, 1.0f)
                intensity(38_000f)
                direction(-0.55f, -0.15f, -0.82f)
                castShadows(false)
            }
        )
        // 2c. Warm golden rim/hair light (back-right) for silk & hair separation
        add(
            LightNode(
                engine = engine,
                type = LightManager.Type.DIRECTIONAL
            ) {
                color(1.0f, 0.80f, 0.52f)
                intensity(52_000f)
                direction(-0.35f, -0.25f, 0.90f)
                castShadows(false)
            }
        )
    }

    var activeModelNode by remember(sourceKey) { mutableStateOf<ModelNode?>(null) }
    var activeRig by remember(sourceKey) { mutableStateOf<GlbAvatarRig?>(null) }
    var basePosition by remember(sourceKey) { mutableStateOf(Position(0f, 0f, 0f)) }
    var baseRotation by remember(sourceKey) { mutableStateOf(Rotation(0f, 0f, 0f)) }
    var lastFrameNanos by remember(sourceKey) { mutableStateOf(0L) }
    var isLifecyclePaused by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnLifecyclePausedChanged by rememberUpdatedState(onLifecyclePausedChanged)
    val latestOnRigLoaded by rememberUpdatedState(onRigLoaded)

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    isLifecyclePaused = true
                    lastFrameNanos = 0L
                    latestOnLifecyclePausedChanged(true)
                }
                Lifecycle.Event.ON_RESUME -> {
                    lastFrameNanos = 0L
                    isLifecyclePaused = false
                    latestOnLifecyclePausedChanged(false)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            activeModelNode?.let { old ->
                childNodes.remove(old)
                runCatching { old.destroy() }
            }
            activeModelNode = null
            activeRig = null
        }
    }

    LaunchedEffect(sourceKey, glbBuffer) {
        val loadedResult = runCatching {
            val duplicate = glbBuffer.duplicate().apply { rewind() }
            val modelInstance = modelLoader.createModelInstance(duplicate)
            val node = ModelNode(
                modelInstance = modelInstance,
                scaleToUnits = 1.65f,
                centerOrigin = Position(0f, 0f, 0f)
            )
            val rig = AvatarAnimationController.inspectFilamentAsset(engine, modelInstance.asset)
            Triple(node, rig, modelInstance.asset.boundingBox)
        }

        loadedResult.onSuccess { (node, rig, bbox) ->
            // Remove any prior avatar model node while retaining fill/rim lights
            activeModelNode?.let { old ->
                childNodes.remove(old)
                runCatching { old.destroy() }
            }
            childNodes.add(node)
            activeModelNode = node
            activeRig = rig
            basePosition = node.position
            baseRotation = node.rotation

            // Adaptive portrait camera framing (works for full-body GLBs and head-and-shoulders busts)
            val halfExtent = bbox.halfExtent
            val width = (halfExtent[0] * 2f).coerceAtLeast(0.01f)
            val height = (halfExtent[1] * 2f).coerceAtLeast(0.01f)
            val isFullBody = (height / width) > 1.85f
            val targetY = if (isFullBody) 0.52f else 0.16f
            val camZ = if (isFullBody) 1.18f else 1.32f
            cameraNode.position = Position(x = 0f, y = targetY + 0.05f, z = camZ)
            cameraNode.lookAt(Position(x = 0f, y = targetY, z = 0f))
            latestOnRigLoaded(rig)

            Log.d(
                TAG,
                "Loaded 3D amma.glb: blendshapeEntities=${rig.morphBindings.size}, " +
                    "hasVisemes=${rig.hasVisemeBlendshapes}, hasEyebrows=${rig.hasEyebrowBlendshapes}, " +
                    "headBone=${rig.headEntity != null}, jawBone=${rig.jawEntity != null}"
            )
        }.onFailure { err ->
            Log.e(TAG, "Failed to load 3D GLB model into Filament", err)
            onLoadFailure(err.localizedMessage ?: "Failed to parse 3D GLB model.")
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("avatar_3d_scene_viewport")
    ) {
        Scene(
            modifier = Modifier.fillMaxSize(),
            engine = engine,
            view = mobileOptimizedView,
            modelLoader = modelLoader,
            environmentLoader = environmentLoader,
            environment = studioEnvironment,
            mainLightNode = keyLightNode,
            cameraNode = cameraNode,
            childNodes = childNodes,
            isOpaque = true,
            onFrame = { frameTimeNanos ->
                if (isLifecyclePaused) return@Scene
                val node = activeModelNode ?: return@Scene
                val rig = activeRig ?: return@Scene
                val dt = if (lastFrameNanos == 0L) {
                    1f / 60f
                } else {
                    ((frameTimeNanos - lastFrameNanos) / 1_000_000_000.0).toFloat()
                        .coerceIn(0.004f, 0.05f)
                }
                lastFrameNanos = frameTimeNanos

                val pose = animationController.step(
                    deltaSec = dt,
                    audioAmplitude = latestAmplitude,
                    isAiSpeechPlaying = latestSpeaking,
                    isUserListening = latestListening,
                    userMicLevel = latestMic,
                    expressiveness = latestExpressiveness,
                    isUserSpeaking = latestUserSpeaking
                )
                latestOnLipSyncFrame(animationController.lipSyncController.latestFrame)
                animationController.applyToFilamentModel(
                    engine = engine,
                    modelNode = node,
                    rig = rig,
                    pose = pose,
                    baseNodePosition = basePosition,
                    baseNodeRotation = baseRotation
                )
            }
        )

        // Warm cinematic top/bottom vignettes so HUD controls & Tamil transcript remain legible
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to DeepSandalwood.copy(alpha = 0.62f),
                        0.20f to Color.Transparent,
                        0.62f to Color.Transparent,
                        0.85f to DeepSandalwood.copy(alpha = 0.72f),
                        1.0f to DeepSandalwood.copy(alpha = 0.94f)
                    )
                )
        )

        // Subtle warm golden speaking rim glow around screen edges when Amma speaks
        if (connectionState == CallConnectionState.SPEAKING && audioAmplitude > 0.05f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color.Transparent,
                                MarigoldGold.copy(alpha = (audioAmplitude * 0.14f).coerceIn(0.02f, 0.14f))
                            )
                        )
                    )
            )
        }
    }
}

/**
 * Builds a warm studio portrait spherical-harmonics [IndirectLight] and [Skybox] directly in
 * Filament so PBR skin, silk saree, and gold jewelry render realistically with zero external IBL files.
 */
private fun createWarmPortraitEnvironment(engine: Engine): Environment {
    val shBands = floatArrayOf(
        // L0 (ambient warm candlelight/daylight balance)
        0.58f, 0.50f, 0.43f,
        // L1 (soft overhead & front studio fill)
        0.18f, 0.15f, 0.12f,
        0.14f, 0.12f, 0.10f,
        0.22f, 0.19f, 0.16f,
        // L2 (gentle warm rim radiance)
        0.04f, 0.03f, 0.02f,
        0.05f, 0.04f, 0.03f,
        0.06f, 0.05f, 0.04f,
        0.04f, 0.03f, 0.02f,
        0.05f, 0.04f, 0.03f
    )
    val indirectLight = IndirectLight.Builder()
        .irradiance(3, shBands)
        .intensity(26_000f)
        .build(engine)

    val skybox = Skybox.Builder()
        .color(0.11f, 0.067f, 0.051f, 1.0f) // Deep Sandalwood studio backdrop (#1C110D)
        .build(engine)

    return Environment(
        indirectLight = indirectLight,
        skybox = skybox
    )
}

/**
 * Checks whether this Android device advertises OpenGL ES 3.0+ required by Google Filament.
 */
private fun deviceSupportsOpenGlEs3(context: Context): Boolean {
    return runCatching {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val version = am?.deviceConfigurationInfo?.reqGlEsVersion ?: 0x30000
        version >= 0x30000
    }.getOrDefault(true)
}

/**
 * Attractive 3D Studio placeholder displayed when `amma.glb` is missing or fails to load.
 * Explicitly avoids faking 3D with a static photograph, and clearly guides the user on
 * importing `amma.glb` via Android assets or the zero-permission device picker.
 */
@Composable
fun MissingGlbAvatarPlaceholder(
    searchedLocations: List<String>,
    loadError: String?,
    onImportGlbClick: () -> Unit,
    onSwitchToPhotoMesh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "wireframe_orbit")
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_angle"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF3A2318),
                        DeepSandalwood,
                        Color(0xFF120A07)
                    )
                )
            )
            .testTag("avatar_3d_missing_placeholder"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 22.dp, end = 22.dp, top = 88.dp, bottom = 210.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Animated 3D Wireframe Studio Emblem (authentic 3D standby visual, never a fake photo)
            Box(
                modifier = Modifier.size(124.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val radius = size.minDimension * 0.42f
                    val rad = Math.toRadians(orbitAngle.toDouble()).toFloat()

                    // Soft radial studio aura
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                MarigoldGold.copy(alpha = 0.24f),
                                Color.Transparent
                            ),
                            center = Offset(cx, cy),
                            radius = radius * 1.35f
                        ),
                        radius = radius * 1.35f,
                        center = Offset(cx, cy)
                    )

                    // Outer meridian ring
                    drawCircle(
                        color = MarigoldGold.copy(alpha = 0.55f),
                        radius = radius,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.dp.toPx())
                    )

                    // 3 rotating longitude ellipses simulating a 3D wireframe sphere
                    for (i in 0 until 3) {
                        val phase = rad + i * (Math.PI.toFloat() / 3f)
                        val rx = (cos(phase) * radius).let { kotlin.math.abs(it).coerceAtLeast(6f) }
                        drawOval(
                            color = SoftAmberGlow.copy(alpha = 0.38f),
                            topLeft = Offset(cx - rx, cy - radius),
                            size = androidx.compose.ui.geometry.Size(rx * 2f, radius * 2f),
                            style = Stroke(width = 1.4.dp.toPx())
                        )
                    }

                    // Equator latitude ellipse
                    val eqRy = radius * 0.34f
                    drawOval(
                        color = MarigoldGold.copy(alpha = 0.48f),
                        topLeft = Offset(cx - radius, cy - eqRy),
                        size = androidx.compose.ui.geometry.Size(radius * 2f, eqRy * 2f),
                        style = Stroke(width = 1.4.dp.toPx())
                    )

                    // Orbiting specular node
                    val nodeX = cx + cos(rad) * radius
                    val nodeY = cy + sin(rad) * eqRy
                    drawCircle(
                        color = SoftAmberGlow,
                        radius = 4.dp.toPx(),
                        center = Offset(nodeX, nodeY)
                    )
                }

                Icon(
                    imageVector = Icons.Default.ViewInAr,
                    contentDescription = null,
                    tint = SoftAmberGlow,
                    modifier = Modifier.size(34.dp)
                )
            }

            // Status Pill Badge
            Surface(
                shape = CircleShape,
                color = MarigoldGold.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, MarigoldGold.copy(alpha = 0.5f))
            ) {
                Text(
                    text = stringResource(R.string.avatar_3d_missing_badge),
                    style = MaterialTheme.typography.labelMedium,
                    color = SoftAmberGlow,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }

            Text(
                text = stringResource(R.string.avatar_3d_missing_title),
                style = MaterialTheme.typography.headlineSmall,
                color = JasmineCream,
                textAlign = TextAlign.Center
            )

            Text(
                text = stringResource(R.string.avatar_3d_missing_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = SoftIvory,
                textAlign = TextAlign.Center
            )

            // Step-by-Step GLB Import Instructions Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = WarmGlassElevated,
                border = BorderStroke(1.dp, HairlineOutline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.avatar_3d_step_assets),
                        style = MaterialTheme.typography.bodySmall,
                        color = JasmineCream
                    )
                    Text(
                        text = stringResource(R.string.avatar_3d_step_device),
                        style = MaterialTheme.typography.bodySmall,
                        color = JasmineCream
                    )
                    Text(
                        text = stringResource(R.string.avatar_3d_step_rig),
                        style = MaterialTheme.typography.bodySmall,
                        color = WarmTaupe
                    )
                    if (!loadError.isNullOrBlank()) {
                        Text(
                            text = loadError,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFFB4AB)
                        )
                    } else if (searchedLocations.isNotEmpty()) {
                        Text(
                            text = "Searched: ${searchedLocations.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmTaupe
                        )
                    }
                }
            }

            // Primary Import GLB CTA + Secondary Switch Action
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onImportGlbClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("import_glb_button"),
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

                OutlinedButton(
                    onClick = onSwitchToPhotoMesh,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("switch_to_photo_mesh_button"),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, HairlineOutline),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = RoastedTeak.copy(alpha = 0.7f),
                        contentColor = SoftIvory
                    )
                ) {
                    Text(
                        text = stringResource(R.string.avatar_3d_switch_mesh_button),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
