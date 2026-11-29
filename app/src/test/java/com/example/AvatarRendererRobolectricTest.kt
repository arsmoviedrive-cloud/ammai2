package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.avatar.AvatarAnimationController
import com.example.avatar.GlbModelSource
import com.example.data.CallConnectionState
import com.example.ui.components.AvatarRenderer
import com.example.ui.theme.AmmaAiTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AvatarRendererRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `AvatarRenderer shows attractive placeholder with import guide when amma_glb is missing`() {
        var importClicked = false
        var switchClicked = false

        composeTestRule.setContent {
            AmmaAiTheme {
                AvatarRenderer(
                    modelSource = GlbModelSource.Missing(
                        searchedLocations = listOf(
                            "app/src/main/assets/avatars/amma.glb",
                            "app/src/main/assets/amma.glb",
                            "app/src/main/assets/models/amma.glb"
                        )
                    ),
                    animationController = AvatarAnimationController(),
                    audioAmplitude = 0f,
                    isAiSpeechPlaying = false,
                    isUserListening = false,
                    userMicLevel = 0f,
                    expressiveness = 0.85f,
                    connectionState = CallConnectionState.IDLE,
                    onImportGlbClick = { importClicked = true },
                    onSwitchToPhotoMesh = { switchClicked = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("mother_avatar_canvas").assertIsDisplayed()
        composeTestRule.onNodeWithTag("avatar_3d_missing_placeholder").assertIsDisplayed()
        composeTestRule.onNodeWithText("amma.glb not found").assertIsDisplayed()
        composeTestRule.onNodeWithText("3D Mother Avatar Ready").assertIsDisplayed()
        composeTestRule.onNodeWithText(
            "1. Drop-in asset: copy your rigged mother GLB to app/src/main/assets/avatars/amma.glb",
            substring = true
        )
            .performScrollTo()
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag("import_glb_button").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("switch_to_photo_mesh_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertTrue("Expected Import amma.glb button to trigger picker", importClicked)
        assertTrue("Expected Switch to 2D Photo Mesh button to trigger engine switch", switchClicked)
    }
}
