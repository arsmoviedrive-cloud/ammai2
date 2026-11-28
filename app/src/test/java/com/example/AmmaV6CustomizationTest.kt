package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.AmmaSettings
import com.example.data.AppFontColorPreset
import com.example.data.AppFontSize
import com.example.data.AppThemePreset
import com.example.data.AppUiLanguage
import com.example.data.AvatarAnimationState
import com.example.data.CallConnectionState
import com.example.data.TranscriptEntry
import com.example.data.TranscriptSpeaker
import com.example.ui.AmmaConversationContent
import com.example.ui.i18n.localizedStringsFor
import com.example.ui.theme.AmmaAiTheme
import com.example.ui.theme.resolveAmmaThemeTokens
import com.example.ui.theme.scaledAmmaTypography
import com.example.ui.theme.scaledTamilTypography
import com.example.viewmodel.AmmaUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AmmaV6CustomizationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `all 6 app UI languages provide distinct non-blank translations`() {
        val allStrings = AppUiLanguage.entries.map { lang ->
            lang to localizedStringsFor(lang)
        }
        assertEquals(6, allStrings.size)

        allStrings.forEach { (_, s) ->
            assertTrue(s.settingsTitle.isNotBlank())
            assertTrue(s.hideAllButtonsTitle.isNotBlank())
            assertTrue(s.fontSizeSection.isNotBlank())
            assertTrue(s.appLanguageSection.isNotBlank())
            assertTrue(s.appearanceSection.isNotBlank())
            assertTrue(s.applyThemeButton.isNotBlank())
            assertTrue(s.startConversation.isNotBlank())
            assertTrue(s.exitImmersiveMode.isNotBlank())
        }

        // All 6 languages should have distinct localized settings titles
        val uniqueSettingsTitles = allStrings.map { it.second.settingsTitle }.toSet()
        assertEquals(6, uniqueSettingsTitles.size)
        assertEquals("அம்மா அமைப்புகள்", localizedStringsFor(AppUiLanguage.TAMIL).settingsTitle)
        assertEquals("Amma Settings", localizedStringsFor(AppUiLanguage.ENGLISH).settingsTitle)
    }

    @Test
    fun `all 5 font sizes monotonically scale Material and Tamil typography`() {
        val sizes = AppFontSize.entries
        assertEquals(5, sizes.size)

        val bodySizes = sizes.map { scaledAmmaTypography(it.scaleFactor).bodyLarge.fontSize.value }
        val tamilSizes = sizes.map { scaledTamilTypography(it.scaleFactor).transcript.fontSize.value }

        for (i in 1 until sizes.size) {
            assertTrue("bodyLarge should increase at index $i", bodySizes[i] > bodySizes[i - 1])
            assertTrue("tamil transcript should increase at index $i", tamilSizes[i] > tamilSizes[i - 1])
        }
    }

    @Test
    fun `all 5 themes and 8 font colour presets including custom resolve cleanly`() {
        assertEquals(5, AppThemePreset.entries.size)
        assertEquals(8, AppFontColorPreset.entries.size)

        val customCyan = 0xFF00E5FF.toInt()
        AppThemePreset.entries.forEach { theme ->
            val defaultTokens = resolveAmmaThemeTokens(theme, AppFontColorPreset.WHITE, customCyan)
            val customTokens = resolveAmmaThemeTokens(theme, AppFontColorPreset.CUSTOM, customCyan)
            assertEquals(Color(customCyan), customTokens.primaryText)
            assertNotEquals(Color.Transparent, defaultTokens.background)
            assertNotEquals(Color.Transparent, defaultTokens.accent)
        }

        val lightThemeTokens = resolveAmmaThemeTokens(
            AppThemePreset.LIGHT,
            AppFontColorPreset.BLACK,
            customCyan
        )
        assertTrue(lightThemeTokens.isLight)
        assertEquals(Color(AppFontColorPreset.BLACK.colorArgb), lightThemeTokens.primaryText)
    }

    @Test
    fun `hide all buttons immersive mode hides controls, reveals on tap, auto-hides after 5s, and exits cleanly`() {
        var uiState by mutableStateOf(
            AmmaUiState(
                connectionState = CallConnectionState.SPEAKING,
                isAmmaSpeaking = true,
                transcripts = listOf(
                    TranscriptEntry(
                        id = 1L,
                        speaker = TranscriptSpeaker.AMMA,
                        text = "வணக்கம் கண்ணா! அம்மா உன்னோட பேசிட்டிருக்கேன்."
                    )
                ),
                settings = AmmaSettings(hideAllButtons = true)
            )
        )

        composeTestRule.setContent {
            AmmaAiTheme(
                themePreset = uiState.settings.themePreset,
                fontColorPreset = uiState.settings.fontColorPreset,
                customFontColorArgb = uiState.settings.customFontColorArgb,
                fontSize = uiState.settings.fontSize,
                appUiLanguage = uiState.settings.appUiLanguage
            ) {
                AmmaConversationContent(
                    uiState = uiState,
                    animState = AvatarAnimationState(mouthOpenness = 0.4f, speakingEnergy = 0.5f),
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
                    onToggleHideAllButtons = { enabled ->
                        uiState = uiState.copy(
                            settings = uiState.settings.copy(hideAllButtons = enabled)
                        )
                    },
                    onDismissError = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // 1. Controls hidden; only full-screen avatar, gesture layer, and subtitles are shown
        composeTestRule.onNodeWithTag("immersive_gesture_surface").assertIsDisplayed()
        composeTestRule.onNodeWithTag("immersive_subtitles_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("end_conversation_button").assertDoesNotExist()

        // 2. Single-tap temporarily reveals controls and Exit Immersive pill
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.onNodeWithTag("immersive_gesture_surface").performClick()
        composeTestRule.mainClock.advanceTimeBy(450L)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("exit_immersive_mode_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_button").assertIsDisplayed()

        // 3. Auto-hides controls again after 5 seconds
        composeTestRule.mainClock.advanceTimeBy(5_200L)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("immersive_subtitles_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_button").assertDoesNotExist()

        // 4. Reveal again and exit immersive mode -> restores full interface
        composeTestRule.onNodeWithTag("immersive_gesture_surface").performClick()
        composeTestRule.mainClock.advanceTimeBy(450L)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("exit_immersive_mode_button").performClick()
        composeTestRule.mainClock.advanceTimeBy(200L)
        composeTestRule.mainClock.autoAdvance = true
        composeTestRule.waitForIdle()

        assertFalse(uiState.settings.hideAllButtons)
        composeTestRule.onNodeWithTag("settings_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("end_conversation_button").assertIsDisplayed()
    }

    @Test
    fun `V6 settings screen updates hide buttons, font size, Tamil app language, custom colour, and theme`() {
        var uiState by mutableStateOf(AmmaUiState(isSettingsOpen = true))

        composeTestRule.setContent {
            AmmaAiTheme(
                themePreset = uiState.settings.themePreset,
                fontColorPreset = uiState.settings.fontColorPreset,
                customFontColorArgb = uiState.settings.customFontColorArgb,
                fontSize = uiState.settings.fontSize,
                appUiLanguage = uiState.settings.appUiLanguage
            ) {
                AmmaConversationContent(
                    uiState = uiState,
                    animState = AvatarAnimationState(),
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
                    onCloseSettings = { uiState = uiState.copy(isSettingsOpen = false) },
                    onSelectLanguage = {},
                    onSelectVoice = {},
                    onUpdatePetName = {},
                    onRestoreDefaultPortrait = {},
                    onUpdateExpressiveness = {},
                    onToggleShowTranscript = {},
                    onToggleHideAllButtons = { enabled ->
                        uiState = uiState.copy(
                            settings = uiState.settings.copy(hideAllButtons = enabled)
                        )
                    },
                    onApplyFontSize = { size ->
                        uiState = uiState.copy(
                            settings = uiState.settings.copy(fontSize = size)
                        )
                    },
                    onSelectAppUiLanguage = { lang ->
                        uiState = uiState.copy(
                            settings = uiState.settings.copy(appUiLanguage = lang)
                        )
                    },
                    onApplyThemeAndFontColor = { theme, colorPreset, customArgb ->
                        uiState = uiState.copy(
                            settings = uiState.settings.copy(
                                themePreset = theme,
                                fontColorPreset = colorPreset,
                                customFontColorArgb = customArgb
                            )
                        )
                    },
                    onDismissError = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // A. Toggle Hide All Buttons ON
        composeTestRule.onNodeWithTag("hide_all_buttons_switch").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue(uiState.settings.hideAllButtons)

        // B. Choose Extra Large Font Size and Apply
        composeTestRule.onNodeWithTag("font_size_xl").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("apply_font_size_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(AppFontSize.EXTRA_LARGE, uiState.settings.fontSize)

        // C. Switch App Language to Tamil and verify live translation of Settings header
        composeTestRule.onNodeWithTag("app_lang_ta").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(AppUiLanguage.TAMIL, uiState.settings.appUiLanguage)
        composeTestRule.onNodeWithText("அம்மா அமைப்புகள்").assertIsDisplayed()

        // D. Pick Custom Colour (reveals HSV picker) + Traditional Tamil Theme + Apply Theme
        composeTestRule.onNodeWithTag("font_color_custom").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("custom_color_picker").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("theme_option_traditional_tamil").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("apply_theme_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals(AppFontColorPreset.CUSTOM, uiState.settings.fontColorPreset)
        assertEquals(AppThemePreset.TRADITIONAL_TAMIL, uiState.settings.themePreset)
    }
}
