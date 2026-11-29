package com.example.avatar

import androidx.compose.runtime.Immutable
import com.example.data.AvatarEmotion
import com.google.android.filament.Engine
import com.google.android.filament.gltfio.FilamentAsset
import io.github.sceneview.math.Position
import io.github.sceneview.math.Rotation
import io.github.sceneview.node.ModelNode
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Standardized facial blendshape / viseme channels automatically mapped onto
 * ARKit, ReadyPlayerMe, Oculus LipSync, VRM, or Blender morph targets present in `amma.glb`.
 */
enum class AvatarBlendshapeChannel {
    BLINK_LEFT,
    BLINK_RIGHT,
    SMILE_LEFT,
    SMILE_RIGHT,
    CHEEK_SQUINT_LEFT,
    CHEEK_SQUINT_RIGHT,
    BROW_INNER_UP,
    BROW_OUTER_UP_LEFT,
    BROW_OUTER_UP_RIGHT,
    BROW_DOWN_LEFT,
    BROW_DOWN_RIGHT,
    JAW_OPEN,
    MOUTH_FUNNEL,
    MOUTH_PUCKER,
    MOUTH_CLOSE,
    MOUTH_PRESS,
    VISEME_AA,
    VISEME_EE,
    VISEME_II,
    VISEME_OO,
    VISEME_UU,
    VISEME_PP,
    VISEME_FF,
    VISEME_TH,
    VISEME_SS,
    VISEME_SIL
}

/**
 * Complete single-frame 3D procedural animation pose produced by [AvatarAnimationController].
 */
@Immutable
data class Avatar3DPose(
    val breathingOffsetY: Float = 0f,
    val breathingChestPitchDeg: Float = 0f,
    val headPitchDeg: Float = 0f,
    val headYawDeg: Float = 0f,
    val headRollDeg: Float = 0f,
    val blinkLeft: Float = 0f,
    val blinkRight: Float = 0f,
    val smileWeight: Float = 0.24f,
    val cheekSquintWeight: Float = 0.14f,
    val browLiftWeight: Float = 0f,
    val browOuterUpLeft: Float = 0f,
    val browOuterUpRight: Float = 0f,
    val browDownWeight: Float = 0f,
    val jawOpenWeight: Float = 0f,
    val jawBonePitchDeg: Float = 0f,
    val mouthFunnelWeight: Float = 0f,
    val mouthPuckerWeight: Float = 0f,
    val mouthCloseWeight: Float = 0f,
    val visemeWeights: Map<AvatarBlendshapeChannel, Float> = emptyMap(),
    val emotion: AvatarEmotion = AvatarEmotion.WARM_IDLE,
    val isSpeechActive: Boolean = false
) {
    fun weightFor(channel: AvatarBlendshapeChannel): Float = when (channel) {
        AvatarBlendshapeChannel.BLINK_LEFT -> blinkLeft
        AvatarBlendshapeChannel.BLINK_RIGHT -> blinkRight
        AvatarBlendshapeChannel.SMILE_LEFT,
        AvatarBlendshapeChannel.SMILE_RIGHT -> smileWeight
        AvatarBlendshapeChannel.CHEEK_SQUINT_LEFT,
        AvatarBlendshapeChannel.CHEEK_SQUINT_RIGHT -> cheekSquintWeight
        AvatarBlendshapeChannel.BROW_INNER_UP -> browLiftWeight
        AvatarBlendshapeChannel.BROW_OUTER_UP_LEFT -> browOuterUpLeft
        AvatarBlendshapeChannel.BROW_OUTER_UP_RIGHT -> browOuterUpRight
        AvatarBlendshapeChannel.BROW_DOWN_LEFT,
        AvatarBlendshapeChannel.BROW_DOWN_RIGHT -> browDownWeight
        AvatarBlendshapeChannel.JAW_OPEN -> jawOpenWeight
        AvatarBlendshapeChannel.MOUTH_FUNNEL -> mouthFunnelWeight
        AvatarBlendshapeChannel.MOUTH_PUCKER -> mouthPuckerWeight
        AvatarBlendshapeChannel.MOUTH_CLOSE,
        AvatarBlendshapeChannel.MOUTH_PRESS -> mouthCloseWeight
        else -> visemeWeights[channel] ?: 0f
    }.coerceIn(0f, 1f)
}

/**
 * Binding between a single Filament renderable entity and its discovered morph-target indices.
 */
data class EntityMorphBinding(
    val entity: Int,
    val totalMorphTargets: Int,
    val indexToChannel: Map<Int, AvatarBlendshapeChannel>
)

/**
 * Discovered morph-target bindings and optional skeletal joints inside a loaded `amma.glb` asset.
 */
data class GlbAvatarRig(
    val morphBindings: List<EntityMorphBinding> = emptyList(),
    val headEntity: Int? = null,
    val neckEntity: Int? = null,
    val jawEntity: Int? = null,
    val spineEntity: Int? = null,
    val baseTransforms: Map<Int, FloatArray> = emptyMap()
) {
    val hasBlendshapes: Boolean get() = morphBindings.isNotEmpty()
    val hasVisemeBlendshapes: Boolean
        get() = morphBindings.any { binding ->
            binding.indexToChannel.values.any { ch ->
                ch.name.startsWith("VISEME_")
            }
        }
    val hasJawBlendshape: Boolean
        get() = morphBindings.any { binding ->
            binding.indexToChannel.values.any { ch ->
                ch == AvatarBlendshapeChannel.JAW_OPEN || ch == AvatarBlendshapeChannel.VISEME_AA
            }
        }
    val hasBlinkBlendshapes: Boolean
        get() = morphBindings.any { binding ->
            binding.indexToChannel.values.any { ch ->
                ch == AvatarBlendshapeChannel.BLINK_LEFT || ch == AvatarBlendshapeChannel.BLINK_RIGHT
            }
        }
    val hasSmileBlendshapes: Boolean
        get() = morphBindings.any { binding ->
            binding.indexToChannel.values.any { ch ->
                ch == AvatarBlendshapeChannel.SMILE_LEFT || ch == AvatarBlendshapeChannel.SMILE_RIGHT
            }
        }
    val hasEyebrowBlendshapes: Boolean
        get() = morphBindings.any { binding ->
            binding.indexToChannel.values.any { ch ->
                ch == AvatarBlendshapeChannel.BROW_INNER_UP ||
                    ch == AvatarBlendshapeChannel.BROW_OUTER_UP_LEFT ||
                    ch == AvatarBlendshapeChannel.BROW_OUTER_UP_RIGHT ||
                    ch == AvatarBlendshapeChannel.BROW_DOWN_LEFT ||
                    ch == AvatarBlendshapeChannel.BROW_DOWN_RIGHT
            }
        }
}

/**
 * Dedicated 60 FPS procedural 3D character animation controller for `amma.glb` (SceneView + Filament).
 *
 * Drives:
 *  - Calm maternal idle breathing (vertical rise + subtle chest pitch)
 *  - Natural asymmetric blinking with realistic close/hold/open timing and periodic double-blinks
 *  - Gentle organic head movements (idle drift, attentive listening tilt, conversational nods)
 *  - Warm loving smiling expression & Duchenne cheek squint
 *  - Real-time jaw opening strictly synchronized to incoming AI speech audio amplitude
 *  - Strictly neutral mouth (`jawOpen == 0`, all speech visemes `0`) when no AI speech is playing
 *  - Automatic Tamil/English viseme + ARKit/Oculus blendshape weight distribution
 */
class AvatarAnimationController(
    val lipSyncController: LipSyncController = LipSyncController(),
    private val random: Random = Random.Default
) {
    private var elapsedSec = 0f
    private var blinkCooldownSec = 2.6f
    private var blinkProgressSec = -1f
    private var pendingDoubleBlink = false

    private var smoothBrow = 0f
    private var smoothBrowDown = 0f
    private var smoothHeadPitch = 0f
    private var smoothHeadYaw = 0f
    private var smoothHeadRoll = 0f

    @Volatile
    private var smileControlOffset = 0f

    @Volatile
    private var eyebrowControlOffset = 0f

    // Reusable per-entity scratch arrays and 4x4 matrices to prevent per-frame GC allocations at 60 FPS
    private val visemeSnapshot = LinkedHashMap<AvatarBlendshapeChannel, Float>(10)
    private val morphWeightScratch = HashMap<Int, FloatArray>(8)
    private val rotMatrixScratch = FloatArray(16)
    private val resultMatrixScratch = FloatArray(16)

    var currentPose: Avatar3DPose = Avatar3DPose()
        private set

    /**
     * Adjusts manual smile and eyebrow expressiveness offsets (driven by [com.example.viewmodel.AvatarViewModel]).
     */
    fun setExpressionControls(
        smileOffset: Float = smileControlOffset,
        eyebrowOffset: Float = eyebrowControlOffset
    ) {
        smileControlOffset = smileOffset.coerceIn(-0.30f, 0.40f)
        eyebrowControlOffset = eyebrowOffset.coerceIn(-0.30f, 0.40f)
    }

    fun enqueueSpokenTranscript(deltaText: String) {
        lipSyncController.enqueueTamilTranscriptDelta(deltaText)
    }

    fun clearSpokenTranscript() {
        lipSyncController.onPlaybackStoppedOrInterrupted()
    }

    fun reset() {
        elapsedSec = 0f
        blinkCooldownSec = 2.6f
        blinkProgressSec = -1f
        pendingDoubleBlink = false
        smoothBrow = 0f
        smoothBrowDown = 0f
        smoothHeadPitch = 0f
        smoothHeadYaw = 0f
        smoothHeadRoll = 0f
        visemeSnapshot.clear()
        morphWeightScratch.clear()
        lipSyncController.resetToNeutral()
        currentPose = Avatar3DPose()
    }

    /**
     * Advances the 3D avatar animation state by [deltaSec] seconds, synchronized with live AI
     * speech audio amplitude ([audioAmplitude] in 0f..1f), playback state ([isAiSpeechPlaying]),
     * and user-speech lock ([isUserSpeaking]).
     */
    fun step(
        deltaSec: Float,
        audioAmplitude: Float,
        isAiSpeechPlaying: Boolean,
        isUserListening: Boolean = false,
        userMicLevel: Float = 0f,
        expressiveness: Float = 0.85f,
        isUserSpeaking: Boolean = false
    ): Avatar3DPose {
        val dt = deltaSec.coerceIn(0.004f, 0.05f)
        val expr = expressiveness.coerceIn(0.35f, 1.3f)
        elapsedSec += dt

        // Delegate mouth opening/closing, jaw smoothing, viseme blendshapes, smiling,
        // and user-speech mouth lock to LipSyncController
        val lipFrame = lipSyncController.step(
            deltaSec = dt,
            expressiveness = expr,
            overrideAmplitude = audioAmplitude,
            overrideAiPlaybackActive = isAiSpeechPlaying,
            overrideUserSpeaking = isUserSpeaking
        )
        val speechActive = lipFrame.speakingStatus == LipSyncSpeakingStatus.AI_SPEAKING &&
            lipFrame.isAiPlaybackActive &&
            lipFrame.audioLevel > 0.015f
        val activeEnergy = lipFrame.audioLevel

        // 1. Idle Breathing (calm ~4.5s maternal inhale/exhale cycle)
        val breathSin = sin(elapsedSec * 1.38f)
        val breathOffsetY = breathSin * 0.0065f * expr
        val breathChestPitchDeg = breathSin * 1.25f * expr

        // 2. Natural Blinking (65ms close, 22ms hold, 115ms open + occasional double-blink)
        val blink = advanceBlink(dt, speechActive)
        val blinkLeft = blink.coerceIn(0f, 1f)
        val blinkRight = (blink * 0.985f).coerceIn(0f, 1f)

        // 3. Gentle Organic Head Movements (compound low-frequency sinusoids + listening/speaking cues)
        val targetYaw = (sin(elapsedSec * 0.42f + 0.6f) * 3.4f + sin(elapsedSec * 0.87f) * 1.1f) * expr
        val targetPitchBase = (sin(elapsedSec * 0.58f) * 1.8f + breathSin * 0.55f) * expr
        val speechNod = if (speechActive) {
            sin(elapsedSec * 4.2f) * activeEnergy * 3.2f * expr
        } else {
            0f
        }
        val targetPitch = targetPitchBase + speechNod
        val targetRollBase = (sin(elapsedSec * 0.49f + 1.4f) * 1.6f + cos(elapsedSec * 0.91f) * 0.5f) * expr
        val listenTilt = if (isUserListening) {
            (2.0f + userMicLevel.coerceIn(0f, 1f) * 2.2f) * expr
        } else {
            0f
        }
        val targetRoll = targetRollBase + listenTilt

        val headLerp = (dt * 6.5f).coerceIn(0.05f, 0.35f)
        smoothHeadPitch += (targetPitch - smoothHeadPitch) * headLerp
        smoothHeadYaw += (targetYaw - smoothHeadYaw) * headLerp
        smoothHeadRoll += (targetRoll - smoothHeadRoll) * headLerp

        // 4. Loving Maternal Emotion & Eyebrow Micro-Expression
        val emotion = when {
            speechActive && activeEnergy > 0.38f -> AvatarEmotion.SPEAKING_JOYFUL
            speechActive -> AvatarEmotion.SPEAKING_CARING
            isUserListening -> AvatarEmotion.ATTENTIVE_LISTENING
            else -> AvatarEmotion.WARM_IDLE
        }

        val browBias = eyebrowControlOffset
        val targetBrow = when {
            speechActive -> (0.12f + activeEnergy * 0.38f) * expr + browBias
            isUserListening && userMicLevel > 0.16f -> (0.14f + userMicLevel * 0.24f) * expr + browBias
            else -> 0.04f * (0.5f + 0.5f * sin(elapsedSec * 0.5f)) + browBias.coerceAtLeast(0f)
        }.coerceIn(0f, 0.85f)
        smoothBrow += (targetBrow - smoothBrow) * (dt * 5.5f).coerceIn(0.05f, 0.30f)

        val targetBrowDown = if (browBias < -0.02f) (-browBias * 1.15f).coerceIn(0f, 0.55f) else 0f
        smoothBrowDown += (targetBrowDown - smoothBrowDown) * (dt * 5.5f).coerceIn(0.05f, 0.30f)

        val adjustedSmile = (lipFrame.mouthSmile + smileControlOffset).coerceIn(0f, 1f)
        val adjustedCheekSquint = (lipFrame.cheekSquint + smileControlOffset * 0.55f).coerceIn(0f, 0.85f)
        val outerBrowUp = (smoothBrow * 0.78f).coerceIn(0f, 0.85f)

        // 5. Copy zero-allocation viseme blendshape weights from LipSyncController
        lipSyncController.copyVisemeWeightsTo(visemeSnapshot)

        val pose = Avatar3DPose(
            breathingOffsetY = breathOffsetY,
            breathingChestPitchDeg = breathChestPitchDeg,
            headPitchDeg = smoothHeadPitch,
            headYawDeg = smoothHeadYaw,
            headRollDeg = smoothHeadRoll,
            blinkLeft = blinkLeft,
            blinkRight = blinkRight,
            smileWeight = adjustedSmile,
            cheekSquintWeight = adjustedCheekSquint,
            browLiftWeight = smoothBrow.coerceIn(0f, 1f),
            browOuterUpLeft = outerBrowUp,
            browOuterUpRight = (outerBrowUp * 0.96f).coerceIn(0f, 0.85f),
            browDownWeight = smoothBrowDown.coerceIn(0f, 1f),
            jawOpenWeight = lipFrame.jawOpen,
            jawBonePitchDeg = (lipFrame.jawOpen * 15.5f).coerceIn(0f, 16f),
            mouthFunnelWeight = lipFrame.mouthFunnel,
            mouthPuckerWeight = lipFrame.mouthPucker,
            mouthCloseWeight = lipFrame.mouthClose,
            visemeWeights = visemeSnapshot,
            emotion = emotion,
            isSpeechActive = speechActive
        )
        currentPose = pose
        return pose
    }

    private fun advanceBlink(dt: Float, isSpeaking: Boolean): Float {
        if (blinkProgressSec >= 0f) {
            blinkProgressSec += dt
            val closeDur = 0.065f
            val holdDur = 0.022f
            val openDur = 0.115f
            val total = closeDur + holdDur + openDur
            return when {
                blinkProgressSec < closeDur -> (blinkProgressSec / closeDur).coerceIn(0f, 1f)
                blinkProgressSec < closeDur + holdDur -> 1f
                blinkProgressSec < total -> {
                    val t = (blinkProgressSec - closeDur - holdDur) / openDur
                    (1f - t * t).coerceIn(0f, 1f)
                }
                else -> {
                    blinkProgressSec = -1f
                    blinkCooldownSec = if (pendingDoubleBlink) {
                        pendingDoubleBlink = false
                        0.17f
                    } else {
                        val base = if (isSpeaking) 2.3f else 3.2f
                        base + random.nextFloat() * 2.2f
                    }
                    0f
                }
            }
        } else {
            blinkCooldownSec -= dt
            if (blinkCooldownSec <= 0f) {
                blinkProgressSec = 0f
                pendingDoubleBlink = random.nextFloat() < 0.16f
            }
            return 0f
        }
    }

    /**
     * Applies [pose] to a live SceneView [ModelNode] and its underlying Google Filament
     * [FilamentAsset] (morph-target blendshapes + skeletal joints + root breathing/head sway).
     * Reuses cached [FloatArray] buffers to avoid per-frame allocations on Android.
     */
    fun applyToFilamentModel(
        engine: Engine,
        modelNode: ModelNode,
        rig: GlbAvatarRig,
        pose: Avatar3DPose,
        baseNodePosition: Position,
        baseNodeRotation: Rotation
    ) {
        // 1. Apply facial blendshapes / viseme morph weights to all matching Filament renderables
        val renderableManager = engine.renderableManager
        for (i in rig.morphBindings.indices) {
            val binding = rig.morphBindings[i]
            val instance = renderableManager.getInstance(binding.entity)
            if (instance == 0) continue
            val weights = morphWeightScratch.getOrPut(binding.entity) {
                FloatArray(binding.totalMorphTargets)
            }
            fillMorphWeightsForEntity(binding, pose, weights)
            renderableManager.setMorphWeights(instance, weights, 0)
        }

        // 2. Apply skeletal bone rotations if present (Head, Neck, Jaw, Spine)
        val transformManager = engine.transformManager
        rig.spineEntity?.let { spine ->
            rig.baseTransforms[spine]?.let { base ->
                applyBoneEulerOffset(
                    transformManager = transformManager,
                    entity = spine,
                    baseMatrix = base,
                    pitchDeg = pose.breathingChestPitchDeg,
                    yawDeg = 0f,
                    rollDeg = 0f,
                    rotMatrix = rotMatrixScratch,
                    result = resultMatrixScratch
                )
            }
        }
        rig.headEntity?.let { head ->
            rig.baseTransforms[head]?.let { base ->
                applyBoneEulerOffset(
                    transformManager = transformManager,
                    entity = head,
                    baseMatrix = base,
                    pitchDeg = pose.headPitchDeg * 0.72f,
                    yawDeg = pose.headYawDeg * 0.72f,
                    rollDeg = pose.headRollDeg * 0.72f,
                    rotMatrix = rotMatrixScratch,
                    result = resultMatrixScratch
                )
            }
        }
        rig.neckEntity?.let { neck ->
            rig.baseTransforms[neck]?.let { base ->
                applyBoneEulerOffset(
                    transformManager = transformManager,
                    entity = neck,
                    baseMatrix = base,
                    pitchDeg = pose.headPitchDeg * 0.28f,
                    yawDeg = pose.headYawDeg * 0.28f,
                    rollDeg = pose.headRollDeg * 0.28f,
                    rotMatrix = rotMatrixScratch,
                    result = resultMatrixScratch
                )
            }
        }
        // Skeletal jaw fallback when the GLB has a Jaw bone without jawOpen/viseme morph targets
        if (!rig.hasJawBlendshape) {
            rig.jawEntity?.let { jaw ->
                rig.baseTransforms[jaw]?.let { base ->
                    applyBoneEulerOffset(
                        transformManager = transformManager,
                        entity = jaw,
                        baseMatrix = base,
                        pitchDeg = pose.jawBonePitchDeg,
                        yawDeg = 0f,
                        rollDeg = 0f,
                        rotMatrix = rotMatrixScratch,
                        result = resultMatrixScratch
                    )
                }
            }
        }

        // 3. Apply subtle root breathing rise and gentle whole-portrait head/torso motion
        // (Attenuated when dedicated Head/Spine bones are already driven so motion stays natural;
        // adds gentle speech-cadence nod & forward warmth when rendering a static unrigged GLB mesh)
        val rootHeadFactor = if (rig.headEntity != null) 0.22f else 0.85f
        val isStaticSpeechMesh = !rig.hasJawBlendshape && rig.jawEntity == null
        val staticSpeechPitchBoost = if (isStaticSpeechMesh) pose.jawOpenWeight * 2.4f else 0f
        val staticSpeechLeanZ = if (isStaticSpeechMesh) pose.jawOpenWeight * 0.014f else 0f
        modelNode.position = Position(
            x = baseNodePosition.x,
            y = baseNodePosition.y + pose.breathingOffsetY,
            z = baseNodePosition.z + staticSpeechLeanZ
        )
        modelNode.rotation = Rotation(
            x = baseNodeRotation.x + pose.headPitchDeg * rootHeadFactor + staticSpeechPitchBoost,
            y = baseNodeRotation.y + pose.headYawDeg * rootHeadFactor,
            z = baseNodeRotation.z + pose.headRollDeg * rootHeadFactor
        )
    }

    companion object {
        /**
         * Inspects a loaded Google Filament [FilamentAsset] to discover all facial blendshapes
         * (ARKit, ReadyPlayerMe, Oculus visemes, VRM) and skeletal Head/Neck/Jaw/Spine joints.
         */
        fun inspectFilamentAsset(engine: Engine, asset: FilamentAsset): GlbAvatarRig {
            val renderableManager = engine.renderableManager
            val transformManager = engine.transformManager
            val bindings = mutableListOf<EntityMorphBinding>()
            var headEntity: Int? = null
            var neckEntity: Int? = null
            var jawEntity: Int? = null
            var spineEntity: Int? = null
            val baseTransforms = mutableMapOf<Int, FloatArray>()

            for (entity in asset.entities) {
                val morphNames = runCatching { asset.getMorphTargetNames(entity) }.getOrNull()
                if (morphNames != null && morphNames.isNotEmpty()) {
                    val renderable = renderableManager.getInstance(entity)
                    if (renderable != 0) {
                        val channelMap = mapMorphTargetNames(morphNames.toList())
                        if (channelMap.isNotEmpty()) {
                            bindings.add(
                                EntityMorphBinding(
                                    entity = entity,
                                    totalMorphTargets = morphNames.size,
                                    indexToChannel = channelMap
                                )
                            )
                        }
                    }
                }

                val name = runCatching { asset.getName(entity) }.getOrNull()?.lowercase().orEmpty()
                if (name.isNotEmpty()) {
                    val isHead = headEntity == null &&
                        (name == "head" || name.endsWith("head") || name.contains("mixamorig:head")) &&
                        !name.contains("headtop") && !name.contains("end")
                    val isNeck = neckEntity == null &&
                        (name == "neck" || name.endsWith("neck"))
                    val isJaw = jawEntity == null &&
                        (name == "jaw" || name.endsWith("jaw") || name.contains("jaw_bone"))
                    val isSpine = spineEntity == null &&
                        (name.contains("upperchest") || name.contains("spine2") || name == "chest")

                    if (isHead || isNeck || isJaw || isSpine) {
                        val tInstance = transformManager.getInstance(entity)
                        if (tInstance != 0) {
                            val mat = FloatArray(16)
                            transformManager.getTransform(tInstance, mat)
                            baseTransforms[entity] = mat
                            when {
                                isHead -> headEntity = entity
                                isNeck -> neckEntity = entity
                                isJaw -> jawEntity = entity
                                isSpine -> spineEntity = entity
                            }
                        }
                    }
                }
            }

            return GlbAvatarRig(
                morphBindings = bindings,
                headEntity = headEntity,
                neckEntity = neckEntity,
                jawEntity = jawEntity,
                spineEntity = spineEntity,
                baseTransforms = baseTransforms
            )
        }

        /**
         * Maps raw glTF morph target names onto standardized [AvatarBlendshapeChannel] channels.
         */
        fun mapMorphTargetNames(morphNames: List<String>): Map<Int, AvatarBlendshapeChannel> {
            val mapped = LinkedHashMap<Int, AvatarBlendshapeChannel>()
            morphNames.forEachIndexed { index, rawName ->
                val channel = resolveChannelForMorphName(rawName)
                if (channel != null) {
                    mapped[index] = channel
                }
            }
            return mapped
        }

        /**
         * Resolves a morph target name from ARKit, ReadyPlayerMe, Oculus LipSync, VRM, or Blender
         * naming conventions into an [AvatarBlendshapeChannel].
         */
        fun resolveChannelForMorphName(rawName: String): AvatarBlendshapeChannel? {
            val n = rawName.trim().lowercase().replace("-", "_")
            return when {
                // Blinking
                n == "eyeblinkleft" || n == "eye_blink_left" || n == "blink_l" ||
                    n == "blinkleft" || n == "eyesclosed_l" -> AvatarBlendshapeChannel.BLINK_LEFT
                n == "eyeblinkright" || n == "eye_blink_right" || n == "blink_r" ||
                    n == "blinkright" || n == "eyesclosed_r" -> AvatarBlendshapeChannel.BLINK_RIGHT
                n == "eyesclosed" || n == "blink" -> AvatarBlendshapeChannel.BLINK_LEFT

                // Smiling & Duchenne cheeks
                n == "mouthsmileleft" || n == "mouth_smile_left" || n == "smile_l" ->
                    AvatarBlendshapeChannel.SMILE_LEFT
                n == "mouthsmileright" || n == "mouth_smile_right" || n == "smile_r" ||
                    n == "mouthsmile" || n == "smile" || n == "joy" || n == "happy" ->
                    AvatarBlendshapeChannel.SMILE_RIGHT
                n == "cheeksquintleft" || n == "cheek_squint_left" ->
                    AvatarBlendshapeChannel.CHEEK_SQUINT_LEFT
                n == "cheeksquintright" || n == "cheek_squint_right" ->
                    AvatarBlendshapeChannel.CHEEK_SQUINT_RIGHT

                // Expressive brows (ARKit / ReadyPlayerMe / Blender)
                n == "browinnerup" || n == "brow_inner_up" || n == "browsup" ->
                    AvatarBlendshapeChannel.BROW_INNER_UP
                n == "browouterupleft" || n == "brow_outer_up_left" || n == "browup_l" ->
                    AvatarBlendshapeChannel.BROW_OUTER_UP_LEFT
                n == "browouterupright" || n == "brow_outer_up_right" || n == "browup_r" ->
                    AvatarBlendshapeChannel.BROW_OUTER_UP_RIGHT
                n == "browdownleft" || n == "brow_down_left" || n == "browdown_l" ->
                    AvatarBlendshapeChannel.BROW_DOWN_LEFT
                n == "browdownright" || n == "brow_down_right" || n == "browdown_r" ->
                    AvatarBlendshapeChannel.BROW_DOWN_RIGHT

                // Primary jaw & lip articulation
                n == "jawopen" || n == "jaw_open" || n == "mouthopen" || n == "mouth_open" ->
                    AvatarBlendshapeChannel.JAW_OPEN
                n == "mouthfunnel" || n == "mouth_funnel" -> AvatarBlendshapeChannel.MOUTH_FUNNEL
                n == "mouthpucker" || n == "mouth_pucker" -> AvatarBlendshapeChannel.MOUTH_PUCKER
                n == "mouthclose" || n == "mouth_close" -> AvatarBlendshapeChannel.MOUTH_CLOSE
                n == "mouthpressleft" || n == "mouthpressright" || n == "mouth_press" ->
                    AvatarBlendshapeChannel.MOUTH_PRESS

                // Oculus / ReadyPlayerMe / VRM Visemes
                n == "viseme_aa" || n == "viseme_a" || n == "vrc.v_aa" || n == "aa" ->
                    AvatarBlendshapeChannel.VISEME_AA
                n == "viseme_e" || n == "vrc.v_e" || n == "ee" ->
                    AvatarBlendshapeChannel.VISEME_EE
                n == "viseme_i" || n == "vrc.v_ih" || n == "ih" ->
                    AvatarBlendshapeChannel.VISEME_II
                n == "viseme_o" || n == "vrc.v_oh" || n == "oh" ->
                    AvatarBlendshapeChannel.VISEME_OO
                n == "viseme_u" || n == "vrc.v_ou" || n == "ou" ->
                    AvatarBlendshapeChannel.VISEME_UU
                n == "viseme_pp" || n == "vrc.v_pp" -> AvatarBlendshapeChannel.VISEME_PP
                n == "viseme_ff" || n == "vrc.v_ff" -> AvatarBlendshapeChannel.VISEME_FF
                n == "viseme_th" || n == "vrc.v_th" -> AvatarBlendshapeChannel.VISEME_TH
                n == "viseme_ss" || n == "vrc.v_ss" -> AvatarBlendshapeChannel.VISEME_SS
                n == "viseme_sil" || n == "vrc.v_sil" -> AvatarBlendshapeChannel.VISEME_SIL
                else -> null
            }
        }

        /**
         * Builds a new [FloatArray] morph weight vector for [binding] from [pose].
         */
        fun computeMorphWeightsForEntity(
            binding: EntityMorphBinding,
            pose: Avatar3DPose
        ): FloatArray {
            val weights = FloatArray(binding.totalMorphTargets)
            fillMorphWeightsForEntity(binding, pose, weights)
            return weights
        }

        /**
         * Fills a pre-allocated [destination] morph weight array in place (zero per-frame GC).
         */
        fun fillMorphWeightsForEntity(
            binding: EntityMorphBinding,
            pose: Avatar3DPose,
            destination: FloatArray
        ) {
            destination.fill(0f)
            for ((index, channel) in binding.indexToChannel) {
                if (index in destination.indices) {
                    destination[index] = pose.weightFor(channel)
                }
            }
        }

        private fun applyBoneEulerOffset(
            transformManager: com.google.android.filament.TransformManager,
            entity: Int,
            baseMatrix: FloatArray,
            pitchDeg: Float,
            yawDeg: Float,
            rollDeg: Float,
            rotMatrix: FloatArray,
            result: FloatArray
        ) {
            val instance = transformManager.getInstance(entity)
            if (instance == 0) return

            android.opengl.Matrix.setIdentityM(rotMatrix, 0)
            android.opengl.Matrix.rotateM(rotMatrix, 0, yawDeg, 0f, 1f, 0f)
            android.opengl.Matrix.rotateM(rotMatrix, 0, pitchDeg, 1f, 0f, 0f)
            android.opengl.Matrix.rotateM(rotMatrix, 0, rollDeg, 0f, 0f, 1f)

            android.opengl.Matrix.multiplyMM(result, 0, baseMatrix, 0, rotMatrix, 0)
            transformManager.setTransform(instance, result)
        }
    }
}
