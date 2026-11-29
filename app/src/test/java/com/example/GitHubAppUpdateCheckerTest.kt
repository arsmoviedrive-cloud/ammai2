package com.example

import com.example.update.GitHubAppUpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GitHubAppUpdateCheckerTest {

    @Test
    fun `semantic version comparator detects newer, equal, older, and pre-release tags accurately`() {
        assertTrue(GitHubAppUpdateChecker.isRemoteVersionNewer("v1.1", "1.0"))
        assertTrue(GitHubAppUpdateChecker.isRemoteVersionNewer("v1.0.1", "1.0"))
        assertTrue(GitHubAppUpdateChecker.isRemoteVersionNewer("1.10.0", "1.2.9"))
        assertTrue(GitHubAppUpdateChecker.isRemoteVersionNewer("2.0", "v1.9.9"))
        assertTrue(GitHubAppUpdateChecker.isRemoteVersionNewer("1.2.0", "1.2.0-beta"))

        assertFalse(GitHubAppUpdateChecker.isRemoteVersionNewer("v1.0.0", "1.0"))
        assertFalse(GitHubAppUpdateChecker.isRemoteVersionNewer("1.0", "1.0"))
        assertFalse(GitHubAppUpdateChecker.isRemoteVersionNewer("0.9.5", "1.0"))
        assertFalse(GitHubAppUpdateChecker.isRemoteVersionNewer("1.0-rc1", "1.0"))
    }

    @Test
    fun `parseLatestReleaseJson extracts tag, version, title, notes, verified URLs, apk and zip assets with size and digest`() {
        val json = """
            {
              "tag_name": "v1.2.0",
              "name": "Amma AI v1.2 — Talking Tom Update",
              "body": "Added interactive reactions and improved Tamil lip-sync.",
              "draft": false,
              "prerelease": false,
              "html_url": "https://github.com/arsmoviedrive-cloud/ammai2/releases/tag/v1.2.0",
              "published_at": "2026-11-28T10:00:00Z",
              "assets": [
                {
                  "name": "checksums.txt",
                  "browser_download_url": "https://github.com/arsmoviedrive-cloud/ammai2/releases/download/v1.2.0/checksums.txt",
                  "size": 128,
                  "digest": null
                },
                {
                  "name": "amma-ai-v1.2.0.apk",
                  "browser_download_url": "https://github.com/arsmoviedrive-cloud/ammai2/releases/download/v1.2.0/amma-ai-v1.2.0.apk",
                  "size": 57720680,
                  "digest": "sha256:fd1f362d3710328c"
                },
                {
                  "name": "amma-source-v1.2.0.zip",
                  "browser_download_url": "https://github.com/arsmoviedrive-cloud/ammai2/releases/download/v1.2.0/amma-source-v1.2.0.zip",
                  "size": 2097152
                }
              ]
            }
        """.trimIndent()

        val info = GitHubAppUpdateChecker.parseLatestReleaseJson(json)
        assertNotNull(info)
        requireNotNull(info)
        assertEquals("v1.2.0", info.versionTag)
        assertEquals("1.2.0", info.version)
        assertEquals("Amma AI v1.2 — Talking Tom Update", info.releaseTitle)
        assertTrue(info.releaseNotes.contains("Tamil lip-sync"))
        assertEquals(
            "https://github.com/arsmoviedrive-cloud/ammai2/releases/tag/v1.2.0",
            info.releasePageUrl
        )
        assertEquals("amma-ai-v1.2.0.apk", info.apkAssetName)
        assertEquals(3, info.assets.size)
        assertNotNull(info.apkAsset)
        assertEquals(57720680L, info.apkAsset?.sizeBytes)
        assertEquals("sha256:fd1f362d3710328c", info.apkAsset?.digest)
        assertTrue(info.apkAsset?.formattedSize?.contains("MB") == true)
        assertEquals("amma-source-v1.2.0.zip", info.sourceZipAsset?.name)
    }

    @Test
    fun `parseLatestReleaseJson ignores draft and prerelease releases and sanitizes untrusted URLs`() {
        val draftJson = """
            {
              "tag_name": "v2.0.0",
              "draft": true,
              "html_url": "https://github.com/arsmoviedrive-cloud/ammai2/releases/tag/v2.0.0"
            }
        """.trimIndent()
        assertNull(GitHubAppUpdateChecker.parseLatestReleaseJson(draftJson))

        val prereleaseJson = """
            {
              "tag_name": "v2.0.0-beta.1",
              "draft": false,
              "prerelease": true,
              "html_url": "https://github.com/arsmoviedrive-cloud/ammai2/releases/tag/v2.0.0-beta.1"
            }
        """.trimIndent()
        assertNull(GitHubAppUpdateChecker.parseLatestReleaseJson(prereleaseJson))

        val spoofedUrlJson = """
            {
              "tag_name": "v1.3.0",
              "name": "v1.3.0",
              "draft": false,
              "prerelease": false,
              "html_url": "https://evil.example.com/arsmoviedrive-cloud/ammai2/releases"
            }
        """.trimIndent()
        val parsed = GitHubAppUpdateChecker.parseLatestReleaseJson(spoofedUrlJson)
        assertNotNull(parsed)
        assertEquals(GitHubAppUpdateChecker.REPO_RELEASES_URL, parsed?.releasePageUrl)
    }

    @Test
    fun `parseHighestVersionTagJson picks the newest semantic tag`() {
        val tagsJson = """
            [
              { "name": "v1.0.1" },
              { "name": "v1.10.0" },
              { "name": "v1.2.0" },
              { "name": "non-version-tag" }
            ]
        """.trimIndent()

        val info = GitHubAppUpdateChecker.parseHighestVersionTagJson(tagsJson)
        assertNotNull(info)
        requireNotNull(info)
        assertEquals("v1.10.0", info.versionTag)
        assertEquals(
            "https://github.com/arsmoviedrive-cloud/ammai2/releases/tag/v1.10.0",
            info.releasePageUrl
        )
    }

    @Test
    fun `sanitizeGitHubRepoUrl enforces strict HTTPS and exact repository path`() {
        val valid = "https://github.com/arsmoviedrive-cloud/ammai2/releases/tag/v1.5"
        assertEquals(valid, GitHubAppUpdateChecker.sanitizeGitHubRepoUrl(valid))

        val invalidCandidates = listOf(
            "http://github.com/arsmoviedrive-cloud/ammai2/releases",
            "javascript:alert(1)",
            "file:///sdcard/update.apk",
            "https://evil.com/arsmoviedrive-cloud/ammai2/releases",
            "https://github.com/other-owner/ammai2/releases",
            "https://github.com/arsmoviedrive-cloud/ammai2/../../other/repo",
            "https://github.com@evil.com/arsmoviedrive-cloud/ammai2/releases"
        )
        invalidCandidates.forEach { badUrl ->
            assertEquals(
                "Expected unsafe URL to fall back to canonical releases URL: $badUrl",
                GitHubAppUpdateChecker.REPO_RELEASES_URL,
                GitHubAppUpdateChecker.sanitizeGitHubRepoUrl(badUrl)
            )
        }
    }

    @Test
    fun `SHA-256 digest validation rejects missing or malformed digests and verifies matching bytes`() {
        val sampleBytes = "amma-ai-verified-release-payload".toByteArray(Charsets.UTF_8)
        val computedHex = GitHubAppUpdateChecker.computeSha256Hex(sampleBytes)
        val validDigest = "sha256:$computedHex"

        assertEquals(computedHex, GitHubAppUpdateChecker.extractValidSha256Hex(validDigest))
        assertEquals(computedHex, GitHubAppUpdateChecker.extractValidSha256Hex("SHA256:${computedHex.uppercase()}"))
        assertTrue(GitHubAppUpdateChecker.verifyBytesMatchSha256(sampleBytes, validDigest))

        // Tampered bytes must fail verification
        val tamperedBytes = "amma-ai-tampered-payload".toByteArray(Charsets.UTF_8)
        assertFalse(GitHubAppUpdateChecker.verifyBytesMatchSha256(tamperedBytes, validDigest))

        // Missing or malformed digest formats must fail
        assertNull(GitHubAppUpdateChecker.extractValidSha256Hex(null))
        assertNull(GitHubAppUpdateChecker.extractValidSha256Hex(""))
        assertNull(GitHubAppUpdateChecker.extractValidSha256Hex("md5:$computedHex"))
        assertNull(GitHubAppUpdateChecker.extractValidSha256Hex("sha256:short"))
        assertFalse(GitHubAppUpdateChecker.verifyBytesMatchSha256(sampleBytes, "sha256:1234"))
    }

    @Test
    fun `parseReleaseListJson returns stable releases and skips drafts and prereleases`() {
        val listJson = """
            [
              {
                "tag_name": "v1.0.2-rc1",
                "name": "RC",
                "draft": false,
                "prerelease": true,
                "html_url": "https://github.com/arsmoviedrive-cloud/ammai2/releases/tag/v1.0.2-rc1"
              },
              {
                "tag_name": "v1.0.1",
                "name": "Amma AI V1.0.1",
                "body": "Dual update release",
                "draft": false,
                "prerelease": false,
                "published_at": "2026-11-29T10:00:00Z",
                "html_url": "https://github.com/arsmoviedrive-cloud/ammai2/releases/tag/v1.0.1",
                "assets": [
                  { "name": "AmmaAI-v1.0.1.apk", "size": 57033976 },
                  { "name": "AmmaAI-source-v1.0.1.zip", "size": 24359744 }
                ]
              },
              {
                "tag_name": "v1.0.0",
                "name": "Amma AI V1.0.0",
                "draft": false,
                "prerelease": false,
                "html_url": "https://github.com/arsmoviedrive-cloud/ammai2/releases/tag/v1.0.0"
              }
            ]
        """.trimIndent()

        val releases = GitHubAppUpdateChecker.parseReleaseListJson(listJson)
        assertEquals(2, releases.size)
        assertEquals("v1.0.1", releases[0].versionTag)
        assertEquals("AmmaAI-v1.0.1.apk", releases[0].apkAsset?.name)
        assertEquals("AmmaAI-source-v1.0.1.zip", releases[0].sourceZipAsset?.name)
        assertEquals("v1.0.0", releases[1].versionTag)
    }
}
