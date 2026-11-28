package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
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
}
