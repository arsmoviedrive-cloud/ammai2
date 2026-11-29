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
    val DEFAULT_ASSET_PATHS: List<String> = listOf(PRIMARY_ASSET_PATH, "amma.glb", "models/amma.glb")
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
     * 2. Bundled Android asset `avatars/amma.glb` (primary), `amma.glb`, or `models/amma.glb` (if present and valid).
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
        return GlbModelSource.Missing(
            searchedLocations = DEFAULT_ASSET_PATHS.map { "app/src/main/assets/$it" }
        )
    }

    /**
     * Reads a [GlbModelSource] into a direct [ByteBuffer] suitable for Filament / SceneView
     * `ModelLoader.createModelInstance(ByteBuffer)`.
     */
    fun readDirectByteBuffer(context: Context, source: GlbModelSource): ByteBuffer? {
        val bytes = when (source) {
            is GlbModelSource.BundledAsset -> runCatching {
                context.assets.open(source.assetPath).use { it.readBytes() }
            }.getOrNull()
            is GlbModelSource.LocalFile -> runCatching {
                File(source.filePath).readBytes()
            }.getOrNull()
            is GlbModelSource.Missing -> null
        } ?: return null

        if (!hasGlbMagicHeader(bytes)) return null

        return ByteBuffer.allocateDirect(bytes.size)
            .order(ByteOrder.nativeOrder())
            .apply {
                put(bytes)
                rewind()
            }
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
