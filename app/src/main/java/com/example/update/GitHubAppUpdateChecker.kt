package com.example.update

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URI
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Verified downloadable asset attached to a GitHub Release (e.g. APK or source ZIP).
 */
@Immutable
data class ReleaseAsset(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long = 0L,
    val digest: String? = null
) {
    val formattedSize: String
        get() = when {
            sizeBytes >= 1024L * 1024L -> String.format("%.1f MB", sizeBytes / (1024.0 * 1024.0))
            sizeBytes >= 1024L -> String.format("%.0f KB", sizeBytes / 1024.0)
            sizeBytes > 0L -> "$sizeBytes B"
            else -> ""
        }

    /**
     * Extracts a strictly valid 64-character hex SHA-256 digest when GitHub provides `sha256:<hex>`.
     */
    val expectedSha256Hex: String?
        get() = GitHubAppUpdateChecker.extractValidSha256Hex(digest)

    val hasValidSha256Digest: Boolean
        get() = expectedSha256Hex != null
}

/**
 * Verified metadata for a newer stable release published on GitHub.
 */
@Immutable
data class AppUpdateInfo(
    val versionTag: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val releasePageUrl: String,
    val apkAssetName: String? = null,
    val publishedAtIso: String? = null,
    val version: String = versionTag.removePrefix("v").removePrefix("V"),
    val assets: List<ReleaseAsset> = emptyList(),
    val apkAsset: ReleaseAsset? = null,
    val sourceZipAsset: ReleaseAsset? = null
)

/**
 * UI-ready lifecycle state for automatic and manual GitHub update checks.
 */
sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data object Checking : AppUpdateState
    data class UpToDate(
        val currentVersion: String,
        val latestInfo: AppUpdateInfo? = null
    ) : AppUpdateState
    data class UpdateAvailable(
        val currentVersion: String,
        val info: AppUpdateInfo,
        val isDismissed: Boolean = false
    ) : AppUpdateState

    data class NoReleasesPublished(
        val currentVersion: String,
        val releasesUrl: String = GitHubAppUpdateChecker.REPO_RELEASES_URL
    ) : AppUpdateState

    data class Error(val message: String) : AppUpdateState
}

/**
 * Internal result returned by [AppUpdateChecker].
 */
sealed interface AppUpdateCheckResult {
    data class UpdateAvailable(val info: AppUpdateInfo) : AppUpdateCheckResult
    data class UpToDate(val latestInfo: AppUpdateInfo? = null) : AppUpdateCheckResult
    data object NoReleasesPublished : AppUpdateCheckResult
    data class Failure(val reason: String) : AppUpdateCheckResult
}

sealed interface ReleaseHistoryResult {
    data class Success(val releases: List<AppUpdateInfo>) : ReleaseHistoryResult
    data class Failure(val reason: String) : ReleaseHistoryResult
}

interface AppUpdateChecker {
    suspend fun checkForUpdate(currentVersion: String): AppUpdateCheckResult
    suspend fun fetchReleaseHistory(limit: Int = 10): ReleaseHistoryResult =
        ReleaseHistoryResult.Success(emptyList())
}

/**
 * Automatically checks https://github.com/arsmoviedrive-cloud/ammai2 via GitHub's official HTTPS
 * REST API (latest Release first, falling back to semantic Git tags) and validates all returned
 * release links strictly against the expected repository host and path before exposing them to UI.
 *
 * Compliant with Google Play system integrity policies: never downloads or executes external
 * APK/DEX/JAR binaries at runtime; directs users to the verified GitHub Release page via browser.
 */
class GitHubAppUpdateChecker(
    private val httpClient: OkHttpClient = defaultHttpClient()
) : AppUpdateChecker {

    override suspend fun checkForUpdate(currentVersion: String): AppUpdateCheckResult =
        withContext(Dispatchers.IO) {
            try {
                when (val releaseFetch = fetchJson(LATEST_RELEASE_API_URL)) {
                    is HttpFetchResult.Success -> {
                        val parsed = parseLatestReleaseJson(releaseFetch.body)
                            ?: return@withContext AppUpdateCheckResult.Failure(
                                "GitHub release metadata was incomplete."
                            )
                        if (isRemoteVersionNewer(parsed.versionTag, currentVersion)) {
                            AppUpdateCheckResult.UpdateAvailable(parsed)
                        } else {
                            AppUpdateCheckResult.UpToDate(parsed)
                        }
                    }

                    is HttpFetchResult.NotFound -> {
                        // Repository may have tags without a formal GitHub Release yet
                        checkFallbackTags(currentVersion)
                    }

                    is HttpFetchResult.HttpError -> {
                        val detail = when (releaseFetch.code) {
                            403, 429 -> "GitHub update check rate-limited. Please try again later."
                            else -> "Could not reach GitHub updates (HTTP ${releaseFetch.code})."
                        }
                        AppUpdateCheckResult.Failure(detail)
                    }

                    is HttpFetchResult.NetworkError -> {
                        AppUpdateCheckResult.Failure(
                            "Unable to check GitHub updates right now. Check your internet connection."
                        )
                    }
                }
            } catch (e: Exception) {
                AppUpdateCheckResult.Failure(
                    e.message?.takeIf { it.isNotBlank() }
                        ?: "Unexpected error while checking GitHub updates."
                )
            }
        }

    override suspend fun fetchReleaseHistory(limit: Int): ReleaseHistoryResult =
        withContext(Dispatchers.IO) {
            try {
                val safeLimit = limit.coerceIn(1, 20)
                when (val fetch = fetchJson("$RELEASES_LIST_API_URL?per_page=$safeLimit")) {
                    is HttpFetchResult.Success ->
                        ReleaseHistoryResult.Success(parseReleaseListJson(fetch.body))
                    is HttpFetchResult.NotFound ->
                        ReleaseHistoryResult.Success(emptyList())
                    is HttpFetchResult.HttpError ->
                        ReleaseHistoryResult.Failure("Could not load release history (HTTP ${fetch.code}).")
                    is HttpFetchResult.NetworkError ->
                        ReleaseHistoryResult.Failure("Unable to reach GitHub right now. Check your internet connection.")
                }
            } catch (e: Exception) {
                ReleaseHistoryResult.Failure(
                    e.message?.takeIf { it.isNotBlank() } ?: "Unexpected error loading release history."
                )
            }
        }

    private fun checkFallbackTags(currentVersion: String): AppUpdateCheckResult {
        return when (val tagsFetch = fetchJson(TAGS_API_URL)) {
            is HttpFetchResult.Success -> {
                val latestTag = parseHighestVersionTagJson(tagsFetch.body)
                    ?: return AppUpdateCheckResult.NoReleasesPublished
                if (isRemoteVersionNewer(latestTag.versionTag, currentVersion)) {
                    AppUpdateCheckResult.UpdateAvailable(latestTag)
                } else {
                    AppUpdateCheckResult.UpToDate(latestTag)
                }
            }

            is HttpFetchResult.NotFound -> AppUpdateCheckResult.NoReleasesPublished
            is HttpFetchResult.HttpError -> AppUpdateCheckResult.Failure(
                "Could not check repository tags (HTTP ${tagsFetch.code})."
            )

            is HttpFetchResult.NetworkError -> AppUpdateCheckResult.Failure(
                "Unable to check GitHub updates right now. Check your internet connection."
            )
        }
    }

    private sealed interface HttpFetchResult {
        data class Success(val body: String) : HttpFetchResult
        data object NotFound : HttpFetchResult
        data class HttpError(val code: Int) : HttpFetchResult
        data object NetworkError : HttpFetchResult
    }

    private fun fetchJson(url: String): HttpFetchResult {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "AmmaAI-Android-Updater")
            .get()
            .build()

        return try {
            httpClient.newCall(request).execute().use { response ->
                when (response.code) {
                    200 -> {
                        val source = response.body?.source() ?: return HttpFetchResult.Success("")
                        source.request(MAX_RESPONSE_BYTES)
                        val bytes = source.buffer.clone().readByteArray(
                            minOf(source.buffer.size, MAX_RESPONSE_BYTES)
                        )
                        HttpFetchResult.Success(bytes.toString(Charsets.UTF_8))
                    }

                    404 -> HttpFetchResult.NotFound
                    else -> HttpFetchResult.HttpError(response.code)
                }
            }
        } catch (_: IOException) {
            HttpFetchResult.NetworkError
        }
    }

    companion object {
        const val REPO_OWNER = "arsmoviedrive-cloud"
        const val REPO_NAME = "ammai2"
        const val REPO_GIT_URL = "https://github.com/$REPO_OWNER/$REPO_NAME.git"
        const val REPO_WEB_URL = "https://github.com/$REPO_OWNER/$REPO_NAME"
        const val REPO_RELEASES_URL = "$REPO_WEB_URL/releases"

        private const val LATEST_RELEASE_API_URL =
            "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"
        private const val RELEASES_LIST_API_URL =
            "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases"
        private const val TAGS_API_URL =
            "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/tags?per_page=10"

        private const val MAX_RESPONSE_BYTES = 512L * 1024L
        private const val MAX_NOTES_LENGTH = 600

        private fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .callTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()

        /**
         * Parses a GitHub `/releases/latest` JSON payload into [AppUpdateInfo].
         * Rejects drafts and prereleases so only stable published releases are surfaced.
         */
        fun parseLatestReleaseJson(jsonText: String): AppUpdateInfo? {
            if (jsonText.isBlank()) return null
            val obj = runCatching { JSONObject(jsonText) }.getOrNull() ?: return null
            if (obj.optBoolean("draft", false) || obj.optBoolean("prerelease", false)) return null

            val tagName = obj.optString("tag_name", "").trim()
            if (tagName.isEmpty()) return null

            val normalizedVersion = tagName.removePrefix("v").removePrefix("V")
            val title = obj.optString("name", "").trim().ifEmpty { "Version $tagName" }
            val rawBody = obj.optString("body", "").trim()
            val notes = if (rawBody.length > MAX_NOTES_LENGTH) {
                rawBody.take(MAX_NOTES_LENGTH).trimEnd() + "…"
            } else {
                rawBody
            }

            val htmlUrl = sanitizeGitHubRepoUrl(
                candidate = obj.optString("html_url", ""),
                fallback = REPO_RELEASES_URL
            )
            val publishedAt = obj.optString("published_at", "").trim()
                .takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }

            val parsedAssets = mutableListOf<ReleaseAsset>()
            val assetsArray = obj.optJSONArray("assets")
            if (assetsArray != null) {
                for (i in 0 until assetsArray.length()) {
                    val asset = assetsArray.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "").trim()
                    if (name.isEmpty()) continue
                    val downloadUrl = sanitizeGitHubRepoUrl(
                        candidate = asset.optString("browser_download_url", ""),
                        fallback = htmlUrl
                    )
                    val sizeBytes = asset.optLong("size", 0L).coerceAtLeast(0L)
                    val digest = if (asset.isNull("digest")) {
                        null
                    } else {
                        asset.optString("digest", "").trim()
                            .takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
                    }
                    parsedAssets.add(
                        ReleaseAsset(
                            name = name,
                            downloadUrl = downloadUrl,
                            sizeBytes = sizeBytes,
                            digest = digest
                        )
                    )
                }
            }

            val apkAsset = parsedAssets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
            val sourceZipAsset = parsedAssets.firstOrNull { it.name.endsWith(".zip", ignoreCase = true) }

            return AppUpdateInfo(
                versionTag = tagName,
                releaseTitle = title,
                releaseNotes = notes,
                releasePageUrl = htmlUrl,
                apkAssetName = apkAsset?.name,
                publishedAtIso = publishedAt,
                version = normalizedVersion,
                assets = parsedAssets,
                apkAsset = apkAsset,
                sourceZipAsset = sourceZipAsset
            )
        }

        /**
         * Parses a GitHub `/releases` JSON array into a list of stable, non-draft [AppUpdateInfo] items.
         */
        fun parseReleaseListJson(jsonText: String): List<AppUpdateInfo> {
            if (jsonText.isBlank()) return emptyList()
            val arr = runCatching { JSONArray(jsonText) }.getOrNull() ?: return emptyList()
            val results = mutableListOf<AppUpdateInfo>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val parsed = parseLatestReleaseJson(obj.toString()) ?: continue
                results.add(parsed)
            }
            return results
        }

        /**
         * Parses a GitHub `/tags` JSON array and picks the highest semantic version tag.
         */
        fun parseHighestVersionTagJson(jsonText: String): AppUpdateInfo? {
            if (jsonText.isBlank()) return null
            val arr = runCatching { JSONArray(jsonText) }.getOrNull() ?: return null
            if (arr.length() == 0) return null

            var bestTag: String? = null
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val name = item.optString("name", "").trim()
                if (name.isEmpty()) continue
                if (extractNumericVersionParts(name).isEmpty()) continue
                if (bestTag == null || compareVersions(name, bestTag) > 0) {
                    bestTag = name
                }
            }

            val chosen = bestTag ?: return null
            val safeTagPath = chosen.replace(Regex("[^A-Za-z0-9._-]"), "")
            val tagUrl = sanitizeGitHubRepoUrl(
                candidate = "$REPO_WEB_URL/releases/tag/$safeTagPath",
                fallback = REPO_RELEASES_URL
            )
            return AppUpdateInfo(
                versionTag = chosen,
                releaseTitle = "Release $chosen",
                releaseNotes = "A newer version ($chosen) is published in the GitHub repository.",
                releasePageUrl = tagUrl
            )
        }

        /**
         * Validates that [candidate] is a strict HTTPS URL belonging exclusively to
         * `https://github.com/arsmoviedrive-cloud/ammai2` (blocking `http:`, `javascript:`,
         * foreign domains, and path traversal). Falls back to [fallback] otherwise.
         */
        fun sanitizeGitHubRepoUrl(
            candidate: String?,
            fallback: String = REPO_RELEASES_URL
        ): String {
            val trimmed = candidate?.trim().orEmpty()
            if (trimmed.isEmpty()) return fallback
            val uri = runCatching { URI(trimmed) }.getOrNull() ?: return fallback
            val schemeOk = uri.scheme.equals("https", ignoreCase = true)
            val hostOk = uri.host.equals("github.com", ignoreCase = true)
            val rawPath = uri.rawPath.orEmpty()
            val expectedPrefix = "/$REPO_OWNER/$REPO_NAME"
            val pathOk = (rawPath.equals(expectedPrefix, ignoreCase = true) ||
                rawPath.startsWith("$expectedPrefix/", ignoreCase = true)) &&
                !rawPath.contains("..") &&
                uri.userInfo == null
            return if (schemeOk && hostOk && pathOk) trimmed else fallback
        }

        /**
         * Returns `true` when [remoteVersion] is strictly newer than [currentVersion].
         */
        fun isRemoteVersionNewer(remoteVersion: String, currentVersion: String): Boolean {
            return compareVersions(remoteVersion, currentVersion) > 0
        }

        /**
         * Compares two semantic version strings (e.g. `"v1.2.0"`, `"1.10"`, `"1.0-beta"`).
         * Returns positive if [v1] > [v2], negative if [v1] < [v2], or 0 if equal.
         */
        fun compareVersions(v1: String, v2: String): Int {
            val parts1 = extractNumericVersionParts(v1)
            val parts2 = extractNumericVersionParts(v2)
            if (parts1.isEmpty() && parts2.isEmpty()) {
                return v1.trim().compareTo(v2.trim(), ignoreCase = true)
            }
            val maxLen = maxOf(parts1.size, parts2.size)
            for (i in 0 until maxLen) {
                val p1 = parts1.getOrElse(i) { 0 }
                val p2 = parts2.getOrElse(i) { 0 }
                if (p1 != p2) return p1.compareTo(p2)
            }
            val pre1 = hasPreReleaseSuffix(v1)
            val pre2 = hasPreReleaseSuffix(v2)
            return when {
                pre1 && !pre2 -> -1 // 1.2.0-beta < 1.2.0
                !pre1 && pre2 -> 1
                else -> 0
            }
        }

        private fun extractNumericVersionParts(raw: String): List<Int> {
            val cleaned = raw.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('-')
                .substringBefore('+')
            if (cleaned.isEmpty()) return emptyList()
            return cleaned.split('.')
                .mapNotNull { segment ->
                    val digits = segment.takeWhile { it.isDigit() }
                    digits.toIntOrNull()
                }
        }

        private fun hasPreReleaseSuffix(raw: String): Boolean {
            val trimmed = raw.trim()
            val dashIdx = trimmed.indexOf('-')
            return dashIdx in 1 until trimmed.lastIndex
        }

        private val SHA256_HEX_REGEX = Regex("^[0-9a-fA-F]{64}$")

        /**
         * Parses a GitHub Release asset digest (`sha256:<64-hex>`) and returns the normalized
         * lowercase 64-char SHA-256 hex string, or `null` if missing or malformed.
         */
        fun extractValidSha256Hex(digest: String?): String? {
            val raw = digest?.trim() ?: return null
            if (!raw.startsWith("sha256:", ignoreCase = true)) return null
            val hex = raw.substringAfter(':').trim()
            return if (SHA256_HEX_REGEX.matches(hex)) hex.lowercase() else null
        }

        /**
         * Computes the lowercase hex SHA-256 digest of [bytes].
         */
        fun computeSha256Hex(bytes: ByteArray): String {
            val hash = MessageDigest.getInstance("SHA-256").digest(bytes)
            return hash.joinToString(separator = "") { b -> "%02x".format(b) }
        }

        /**
         * Verifies that [bytes] match the expected GitHub `sha256:<64-hex>` digest using
         * constant-time equality comparison.
         */
        fun verifyBytesMatchSha256(bytes: ByteArray, expectedDigest: String?): Boolean {
            val expectedHex = extractValidSha256Hex(expectedDigest) ?: return false
            val actualHex = computeSha256Hex(bytes)
            return MessageDigest.isEqual(
                actualHex.toByteArray(Charsets.US_ASCII),
                expectedHex.toByteArray(Charsets.US_ASCII)
            )
        }
    }
}
