package com.example.avatar

import android.content.Context
import android.content.res.AssetManager
import android.net.Uri
import androidx.compose.runtime.Immutable
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Resolved source for the 3D mother avatar GLB model (`amma.glb`).
 */
@Immutable
sealed class GlbModelSource {
    /** Found in Android assets (e.g. `app/src/main/assets/avatars/amma.glb`). */
    data class BundledAsset(val assetPath: String) : GlbModelSource()

    /** Imported by the user into app-private storage via the Android Document Picker. */
    data class LocalFile(val filePath: String) : GlbModelSource()

    /** No valid `amma.glb` was found in Android assets or app storage. */
    data class Missing(val searchedLocations: List<String>) : GlbModelSource()
}

/**
 * Locates, validates, and loads binary glTF 2.0 (`.glb`) avatar models from Android assets
 * (`avatars/amma.glb` primary, with `amma.glb` / `models/amma.glb` fallbacks) or user-imported app storage.
 */
object GlbAssetLocator {
    const val PRIMARY_ASSET_PATH: String = "avatars/amma.glb"
    val DEFAULT_ASSET_PATHS: List<String> = listOf(
        PRIMARY_ASSET_PATH,
        "avatars/Amma-ai-optimized.glb",
        "amma.glb",
        "models/amma.glb"
    )
    private const val IMPORTED_GLB_FILENAME = "amma_imported.glb"

    // Binary glTF 2.0 header magic bytes: ASCII "glTF" (0x67, 0x6C, 0x54, 0x46)
    private const val GLB_MAGIC_0: Byte = 0x67 // 'g'
    private const val GLB_MAGIC_1: Byte = 0x6C // 'l'
    private const val GLB_MAGIC_2: Byte = 0x54 // 'T'
    private const val GLB_MAGIC_3: Byte = 0x46 // 'F'
    private const val GLB_MIN_HEADER_BYTES = 12

    /**
     * Resolves the highest-priority valid `.glb` model source:
     * 1. User-imported `.glb` file in internal app storage (if present and valid).
     * 2. Bundled Android asset `avatars/amma.glb` (primary), `avatars/Amma-ai-optimized.glb`,
     *    any other valid `.glb` in `avatars/`, or legacy root/models fallbacks.
     * 3. [GlbModelSource.Missing] with the searched paths so the UI shows clear import guidance.
     */
    fun resolve(
        context: Context,
        customGlbPath: String? = null
    ): GlbModelSource {
        if (!customGlbPath.isNullOrBlank()) {
            val importedFile = File(customGlbPath)
            if (isValidGlbFile(importedFile)) {
                return GlbModelSource.LocalFile(importedFile.absolutePath)
            }
        }
        return resolveFromAssets(context.assets)
    }

    fun resolveFromAssets(assetManager: AssetManager): GlbModelSource {
        for (assetPath in DEFAULT_ASSET_PATHS) {
            if (isValidGlbAsset(assetManager, assetPath)) {
                return GlbModelSource.BundledAsset(assetPath)
            }
        }
        // Automatically detect any other valid .glb placed in app/src/main/assets/avatars/
        val discoveredAvatars = runCatching {
            assetManager.list("avatars")?.sorted().orEmpty()
        }.getOrDefault(emptyList())
        for (fileName in discoveredAvatars) {
            if (fileName.endsWith(".glb", ignoreCase = true)) {
                val candidate = "avatars/$fileName"
                if (candidate !in DEFAULT_ASSET_PATHS && isValidGlbAsset(assetManager, candidate)) {
                    return GlbModelSource.BundledAsset(candidate)
                }
            }
        }
        return GlbModelSource.Missing(
            searchedLocations = DEFAULT_ASSET_PATHS.map { "app/src/main/assets/$it" }
        )
    }

    private const val GLB_JSON_CHUNK_TYPE = 0x4E4F534A // ASCII "JSON" (little-endian)
    private const val MAX_MOBILE_INDICES = 1_200_000   // ~400K triangles safety cap for mobile GPUs
    private const val MAX_MOBILE_VERTICES = 450_000
    private val UNSUPPORTED_FILAMENT_EXTENSIONS = setOf(
        "EXT_texture_webp",
        "KHR_mesh_quantization"
    )

    /**
     * Lightweight pre-flight check result from inspecting only the GLB JSON header (a few KB)
     * before passing a model to native Google Filament `gltfio`.
     */
    sealed class GlbCompatibilityResult {
        data object Compatible : GlbCompatibilityResult()
        data class Incompatible(val reason: String) : GlbCompatibilityResult()
    }

    /**
     * Inspects only the glTF 2.0 JSON header chunk of [source] to detect unsupported required
     * extensions (such as `EXT_texture_webp` or `KHR_mesh_quantization` not supported by
     * Filament 1.56.0) or desktop-scale multi-million-triangle meshes that would crash mobile RAM/GPU.
     */
    fun checkFilamentCompatibility(context: Context, source: GlbModelSource): GlbCompatibilityResult {
        val jsonText = when (source) {
            is GlbModelSource.BundledAsset -> runCatching {
                context.assets.open(source.assetPath).use { readGlbJsonChunk(it) }
            }.getOrNull()
            is GlbModelSource.LocalFile -> runCatching {
                FileInputStream(File(source.filePath)).use { readGlbJsonChunk(it) }
            }.getOrNull()
            is GlbModelSource.Missing -> return GlbCompatibilityResult.Incompatible(
                "No 3D .glb avatar file found."
            )
        } ?: return GlbCompatibilityResult.Incompatible(
            "Unable to read a valid glTF 2.0 binary (.glb) JSON header."
        )

        return inspectGlbJsonForMobileFilament(jsonText)
    }

    internal fun inspectGlbJsonForMobileFilament(jsonText: String): GlbCompatibilityResult {
        return runCatching {
            val root = org.json.JSONObject(jsonText)
            val unsupportedFound = mutableListOf<String>()
            val required = root.optJSONArray("extensionsRequired")
            if (required != null) {
                for (i in 0 until required.length()) {
                    val ext = required.optString(i)
                    if (ext in UNSUPPORTED_FILAMENT_EXTENSIONS) {
                        unsupportedFound.add(ext)
                    }
                }
            }

            var maxScalarCount = 0
            var maxVertexCount = 0
            val accessors = root.optJSONArray("accessors")
            if (accessors != null) {
                for (i in 0 until accessors.length()) {
                    val acc = accessors.optJSONObject(i) ?: continue
                    val count = acc.optInt("count", 0)
                    when (acc.optString("type")) {
                        "SCALAR" -> if (count > maxScalarCount) maxScalarCount = count
                        "VEC3" -> if (count > maxVertexCount) maxVertexCount = count
                    }
                }
            }

            val tooHeavy = maxScalarCount > MAX_MOBILE_INDICES || maxVertexCount > MAX_MOBILE_VERTICES
            if (unsupportedFound.isNotEmpty() || tooHeavy) {
                val reasons = mutableListOf<String>()
                if (unsupportedFound.isNotEmpty()) {
                    reasons.add("requires unsupported mobile glTF extensions (${unsupportedFound.joinToString(", ")})")
                }
                if (tooHeavy) {
                    val approxTris = (maxScalarCount / 3).coerceAtLeast(maxVertexCount)
                    reasons.add("has ~${approxTris / 1000}K triangles / ${maxVertexCount / 1000}K vertices (exceeds mobile GPU limit)")
                }
                GlbCompatibilityResult.Incompatible(
                    "This 3D GLB ${reasons.joinToString(" and ")}. " +
                        "Export a mobile-ready amma.glb from Blender (under 100K triangles, standard PNG/JPEG textures, no WebP or mesh quantization), or use the 2.5D Photo Mesh."
                )
            } else {
                GlbCompatibilityResult.Compatible
            }
        }.getOrElse {
            GlbCompatibilityResult.Incompatible("GLB header JSON could not be parsed safely.")
        }
    }

    private fun readGlbJsonChunk(stream: InputStream): String? {
        val header = ByteArray(20)
        if (!readExact(stream, header)) return null
        if (!hasGlbMagicHeader(header)) return null
        val chunkLength = ByteBuffer.wrap(header, 12, 4).order(ByteOrder.LITTLE_ENDIAN).int
        val chunkType = ByteBuffer.wrap(header, 16, 4).order(ByteOrder.LITTLE_ENDIAN).int
        if (chunkType != GLB_JSON_CHUNK_TYPE || chunkLength <= 0 || chunkLength > 4 * 1024 * 1024) {
            return null
        }
        val jsonBytes = ByteArray(chunkLength)
        if (!readExact(stream, jsonBytes)) return null
        return String(jsonBytes, Charsets.UTF_8)
    }

    private fun readExact(stream: InputStream, dest: ByteArray): Boolean {
        var offset = 0
        while (offset < dest.size) {
            val read = stream.read(dest, offset, dest.size - offset)
            if (read <= 0) return false
            offset += read
        }
        return true
    }

    /**
     * Reads a [GlbModelSource] into a direct [ByteBuffer] suitable for Filament / SceneView
     * `ModelLoader.createModelInstance(ByteBuffer)`.
     *
     * Optimized for Android phones: streams uncompressed `.glb` assets and local files directly
     * into native memory via [java.nio.channels.FileChannel] positioned at `afd.startOffset`
     * to avoid doubling Java heap usage with an intermediate 20+ MB `ByteArray` copy.
     */
    fun readDirectByteBuffer(context: Context, source: GlbModelSource): ByteBuffer? {
        return when (source) {
            is GlbModelSource.BundledAsset -> readAssetDirectBuffer(context, source.assetPath)
            is GlbModelSource.LocalFile -> readFileDirectBuffer(File(source.filePath))
            is GlbModelSource.Missing -> null
        }
    }

    private fun readAssetDirectBuffer(context: Context, assetPath: String): ByteBuffer? {
        // Fast path: uncompressed APK asset (noCompress += "glb") read directly into native ByteBuffer
        val fastBuffer = runCatching {
            context.assets.openFd(assetPath).use { afd ->
                val length = afd.length
                if (length < GLB_MIN_HEADER_BYTES || length > Int.MAX_VALUE) return@use null
                val direct = ByteBuffer.allocateDirect(length.toInt()).order(ByteOrder.nativeOrder())
                FileInputStream(afd.fileDescriptor).use { stream ->
                    val channel = stream.channel
                    channel.position(afd.startOffset)
                    while (direct.hasRemaining()) {
                        val read = channel.read(direct)
                        if (read <= 0) break
                    }
                }
                direct.flip()
                if (hasGlbMagicHeader(direct)) direct else null
            }
        }.getOrNull()
        if (fastBuffer != null) return fastBuffer

        // Fallback path for compressed assets
        val bytes = runCatching {
            context.assets.open(assetPath).use { it.readBytes() }
        }.getOrNull() ?: return null
        if (!hasGlbMagicHeader(bytes)) return null
        return ByteBuffer.allocateDirect(bytes.size)
            .order(ByteOrder.nativeOrder())
            .apply {
                put(bytes)
                rewind()
            }
    }

    private fun readFileDirectBuffer(file: File): ByteBuffer? {
        if (!file.exists() || !file.isFile) return null
        val length = file.length()
        if (length < GLB_MIN_HEADER_BYTES || length > Int.MAX_VALUE) return null
        return runCatching {
            val direct = ByteBuffer.allocateDirect(length.toInt()).order(ByteOrder.nativeOrder())
            FileInputStream(file).use { stream ->
                val channel = stream.channel
                while (direct.hasRemaining()) {
                    if (channel.read(direct) <= 0) break
                }
            }
            direct.flip()
            if (hasGlbMagicHeader(direct)) direct else null
        }.getOrNull()
    }

    private fun hasGlbMagicHeader(buffer: ByteBuffer): Boolean {
        if (buffer.remaining() < GLB_MIN_HEADER_BYTES) return false
        val pos = buffer.position()
        return buffer.get(pos) == GLB_MAGIC_0 &&
            buffer.get(pos + 1) == GLB_MAGIC_1 &&
            buffer.get(pos + 2) == GLB_MAGIC_2 &&
            buffer.get(pos + 3) == GLB_MAGIC_3
    }

    /**
     * Copies a user-selected `.glb` URI (from Android's zero-permission OpenDocument picker)
     * into internal app storage after validating its glTF 2.0 binary magic header.
     */
    fun importGlbFromUri(context: Context, uri: Uri): Result<File> {
        return runCatching {
            val tempFile = File(context.cacheDir, "import_candidate.glb")
            val inputStream = context.contentResolver.openInputStream(uri)
                ?: throw IllegalArgumentException("Could not open selected GLB file.")

            inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output, bufferSize = 32 * 1024)
                }
            }

            if (!isValidGlbFile(tempFile)) {
                tempFile.delete()
                throw IllegalArgumentException(
                    "Selected file is not a valid binary .glb (glTF 2.0) model."
                )
            }

            val destFile = File(context.filesDir, IMPORTED_GLB_FILENAME)
            tempFile.copyTo(destFile, overwrite = true)
            tempFile.delete()
            destFile
        }
    }

    fun isValidGlbFile(file: File): Boolean {
        if (!file.exists() || !file.isFile || file.length() < GLB_MIN_HEADER_BYTES) return false
        return runCatching {
            FileInputStream(file).use { hasGlbMagicHeader(it) }
        }.getOrDefault(false)
    }

    fun isValidGlbAsset(assetManager: AssetManager, assetPath: String): Boolean {
        return runCatching {
            assetManager.open(assetPath).use { hasGlbMagicHeader(it) }
        }.getOrDefault(false)
    }

    fun hasGlbMagicHeader(bytes: ByteArray): Boolean {
        if (bytes.size < GLB_MIN_HEADER_BYTES) return false
        return bytes[0] == GLB_MAGIC_0 &&
            bytes[1] == GLB_MAGIC_1 &&
            bytes[2] == GLB_MAGIC_2 &&
            bytes[3] == GLB_MAGIC_3
    }

    private fun hasGlbMagicHeader(stream: InputStream): Boolean {
        val header = ByteArray(GLB_MIN_HEADER_BYTES)
        var readTotal = 0
        while (readTotal < header.size) {
            val count = stream.read(header, readTotal, header.size - readTotal)
            if (count <= 0) break
            readTotal += count
        }
        return readTotal >= GLB_MIN_HEADER_BYTES && hasGlbMagicHeader(header)
    }
}
