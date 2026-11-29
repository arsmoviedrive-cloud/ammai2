package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.AvatarAnimationState
import com.example.ui.AmmaConversationContent
import com.example.ui.components.AppUpdatesSettingsCard
import com.example.ui.theme.AmmaAiTheme
import com.example.update.AppUpdateInfo
import com.example.update.AppUpdateState
import com.example.viewmodel.AmmaUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppUpdateUiRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `UpdateAvailable state displays GitHub update dialog and opens verified release URL`() {
        val updateInfo = AppUpdateInfo(
            versionTag = "v1.2.0",
            releaseTitle = "Amma AI v1.2.0",
            releaseNotes = "Smoother Talking Tom pitch effects and faster Tamil lip-sync.",
            releasePageUrl = "https://github.com/arsmoviedrive-cloud/ammai2/releases/tag/v1.2.0",
            apkAssetName = "amma-ai-1.2.0.apk"
        )
        var openedUrl: String? = null
        var dismissed = false
        var uiState by mutableStateOf(
            AmmaUiState(
                currentVersionName = "1.0",
                updateState = AppUpdateState.UpdateAvailable(
                    currentVersion = "1.0",
                    info = updateInfo,
                    isDismissed = false
                )
            )
        )

        composeTestRule.setContent {
            AmmaAiTheme {
                AmmaConversationContent(
                    uiState = uiState,
                    animState = AvatarAnimationState(),
                    onOpenUpdateUrl = { openedUrl = it },
                    onDismissUpdateDialog = {
                        dismissed = true
                        val current = uiState.updateState as AppUpdateState.UpdateAvailable
                        uiState = uiState.copy(updateState = current.copy(isDismissed = true))
                    },
                    onStartConversation = {},
                    onEndConversation = {},
                    onToggleMute = {},
                    onInterruptAmma = {},
                    onToggleKeyboard = {},
                    onSendText = {},
                    onToggleTranscriptExpand = {},
                    onUploadPhoto = {},
                    onToggleCalibration = {},
                    onUpdateLandmarks = {},
                    onAutoDetectLandmarks = {},
                    onOpenSettings = {},
                    onCloseSettings = {},
                    onSelectLanguage = {},
                    onSelectVoice = {},
                    onUpdatePetName = {},
                    onRestoreDefaultPortrait = {},
                    onUpdateExpressiveness = {},
                    onToggleShowTranscript = {},
                    onDismissError = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("app_update_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("update_version_badge")
            .assertTextContains("v1.2.0", substring = true)
        composeTestRule.onNodeWithTag("update_open_github_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(updateInfo.releasePageUrl, openedUrl)
        assertTrue(dismissed)
    }

    @Test
    fun `AppUpdatesSettingsCard lets user toggle auto-check and trigger manual update check`() {
        var autoCheck by mutableStateOf(true)
        var checkTriggered = false
        var openedUrl: String? = null

        composeTestRule.setContent {
            AmmaAiTheme {
                AppUpdatesSettingsCard(
                    currentVersion = "1.0",
                    autoCheckUpdates = autoCheck,
                    updateState = AppUpdateState.UpToDate("1.0"),
                    onToggleAutoCheckUpdates = { autoCheck = it },
                    onCheckForUpdatesNow = { checkTriggered = true },
                    onOpenGitHubUrl = { openedUrl = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_app_updates_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_update_status_text")
            .assertTextContains("up to date", substring = true)

        composeTestRule.onNodeWithTag("check_updates_now_button").performClick()
        composeTestRule.onNodeWithTag("open_github_releases_button").performClick()
        composeTestRule.onNodeWithTag("auto_check_updates_switch").performClick()
        composeTestRule.waitForIdle()

        assertTrue(checkTriggered)
        assertEquals("https://github.com/arsmoviedrive-cloud/ammai2/releases", openedUrl)
        assertEquals(false, autoCheck)
    }

    @Test
    fun `AppUpdatesSettingsCard displays inline release notes, SHA-256 badge, APK and Source ZIP actions`() {
        val sampleDigest = "sha256:2beecd004b4f8897c1219204f03656fd21372f8ad09318389b2d6f513cc92cee"
        val apkAsset = com.example.update.ReleaseAsset(
            name = "app-debug.apk",
            downloadUrl = "https://github.com/arsmoviedrive-cloud/ammai2/releases/download/v1.3.0/app-debug.apk",
            sizeBytes = 57720680L,
            digest = sampleDigest
        )
        val zipAsset = com.example.update.ReleaseAsset(
            name = "amma-ai-source.zip",
            downloadUrl = "https://github.com/arsmoviedrive-cloud/ammai2/releases/download/v1.3.0/amma-ai-source.zip",
            sizeBytes = 1048576L
        )
        val info = AppUpdateInfo(
            versionTag = "v1.3.0",
            releaseTitle = "Amma AI v1.3.0",
            releaseNotes = "Added V6 customization settings and verified releases.",
            releasePageUrl = "https://github.com/arsmoviedrive-cloud/ammai2/releases/tag/v1.3.0",
            apkAssetName = apkAsset.name,
            assets = listOf(apkAsset, zipAsset),
            apkAsset = apkAsset,
            sourceZipAsset = zipAsset
        )
        var openedUrl: String? = null

        composeTestRule.setContent {
            AmmaAiTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    AppUpdatesSettingsCard(
                        currentVersion = "1.0",
                        autoCheckUpdates = true,
                        updateState = AppUpdateState.UpdateAvailable("1.0", info),
                        onToggleAutoCheckUpdates = {},
                        onCheckForUpdatesNow = {},
                        onOpenGitHubUrl = { openedUrl = it }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("manual_update_release_panel").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("manual_update_sha256_badge").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("manual_update_apk_button").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals(info.releasePageUrl, openedUrl)

        openedUrl = null
        composeTestRule.onNodeWithTag("manual_update_zip_button").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals(info.releasePageUrl, openedUrl)

        composeTestRule.onNodeWithTag("last_checked_text").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("view_release_history_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `ReleaseHistoryDialog renders published releases and opens verified GitHub links`() {
        val v101 = AppUpdateInfo(
            versionTag = "v1.0.1",
            releaseTitle = "Amma AI V1.0.1",
            releaseNotes = "Dual update support and SHA-256 verification.",
            releasePageUrl = "https://github.com/arsmoviedrive-cloud/ammai2/releases/tag/v1.0.1",
            publishedAtIso = "2026-11-29T10:00:00Z"
        )
        var openedUrl: String? = null
        var closed = false

        composeTestRule.setContent {
            AmmaAiTheme {
                com.example.ui.components.ReleaseHistoryDialog(
                    isLoading = false,
                    releases = listOf(v101),
                    errorMessage = null,
                    onOpenGitHubUrl = { openedUrl = it },
                    onDismiss = { closed = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("release_history_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("release_history_open_0").performClick()
        composeTestRule.waitForIdle()
        assertEquals(v101.releasePageUrl, openedUrl)

        composeTestRule.onNodeWithTag("release_history_close_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(closed)
    }
}
