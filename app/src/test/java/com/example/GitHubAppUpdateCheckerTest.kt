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
    fun `parseLatestReleaseJson extracts tag, title, notes, verified URL, and apk asset name`() {
        val json = """
            {
              "tag_name": "v1.2.0",
              "name": "Amma AI v1.2 — Talking Tom Update",
              "body": "Added interactive reactions and improved Tamil lip-sync.",
              "draft": false,
              "html_url": "https://github.com/arsmoviedrive-cloud/ammai2/releases/tag/v1.2.0",
              "published_at": "2026-11-28T10:00:00Z",
              "assets": [
                { "name": "checksums.txt" },
                { "name": "amma-ai-v1.2.0.apk" }
              ]
            }
        """.trimIndent()

        val info = GitHubAppUpdateChecker.parseLatestReleaseJson(json)
        assertNotNull(info)
        requireNotNull(info)
        assertEquals("v1.2.0", info.versionTag)
        assertEquals("Amma AI v1.2 — Talking Tom Update", info.releaseTitle)
        assertTrue(info.releaseNotes.contains("Tamil lip-sync"))
        assertEquals(
            "https://github.com/arsmoviedrive-cloud/ammai2/releases/tag/v1.2.0",
            info.releasePageUrl
        )
        assertEquals("amma-ai-v1.2.0.apk", info.apkAssetName)
    }

    @Test
    fun `parseLatestReleaseJson ignores draft releases and sanitizes untrusted URLs`() {
        val draftJson = """
            {
              "tag_name": "v2.0.0",
              "draft": true,
              "html_url": "https://github.com/arsmoviedrive-cloud/ammai2/releases/tag/v2.0.0"
            }
        """.trimIndent()
        assertNull(GitHubAppUpdateChecker.parseLatestReleaseJson(draftJson))

        val spoofedUrlJson = """
            {
              "tag_name": "v1.3.0",
              "name": "v1.3.0",
              "draft": false,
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
}
