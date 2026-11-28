package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppFontColorPreset
import com.example.data.AppFontSize
import com.example.data.AppThemePreset
import com.example.data.AppUiLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.LocalAmmaColors
import com.example.ui.theme.LocalAmmaTamilTypography
import com.example.ui.theme.resolveAmmaThemeTokens
import com.example.ui.theme.scaledAmmaTypography
import com.example.ui.theme.scaledTamilTypography

/**
 * Section A: Hide All Buttons — Immersive Mode toggle card.
 */
@Composable
fun ImmersiveModeSettingsCard(
    hideAllButtons: Boolean,
    onToggleHideAllButtons: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAmmaColors.current
    val strings = LocalAppStrings.current

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_immersive_card"),
        shape = RoundedCornerShape(22.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.2.dp, colors.border)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = colors.accent.copy(alpha = 0.18f),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.VisibilityOff,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Text(
                        text = strings.hideAllButtonsTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.accentGlow
                    )
                }
                Switch(
                    checked = hideAllButtons,
                    onCheckedChange = onToggleHideAllButtons,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.onAccent,
                        checkedTrackColor = colors.accent
                    ),
                    modifier = Modifier.testTag("hide_all_buttons_switch")
                )
            }

            Text(
                text = strings.hideAllButtonsSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText
            )
        }
    }
}

/**
 * Section B: Five Font Size options (Extra Small..Extra Large) with Live Preview & Apply button.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FontSizeSettingsCard(
    currentFontSize: AppFontSize,
    onApplyFontSize: (AppFontSize) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAmmaColors.current
    val strings = LocalAppStrings.current
    var stagedSize by remember(currentFontSize) { mutableStateOf(currentFontSize) }
    val previewTamilType = remember(stagedSize) { scaledTamilTypography(stagedSize.scaleFactor) }
    val previewType = remember(stagedSize) { scaledAmmaTypography(stagedSize.scaleFactor) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_font_size_card"),
        shape = RoundedCornerShape(22.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.2.dp, colors.border)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.FormatSize,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = strings.fontSizeSection,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.accentGlow
                )
            }

            Text(
                text = strings.fontSizeSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedText
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppFontSize.entries.forEach { sizeOption ->
                    val selected = stagedSize == sizeOption
                    Surface(
                        onClick = { stagedSize = sizeOption },
                        shape = CircleShape,
                        color = if (selected) colors.accent else colors.surface,
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) colors.accent else colors.border
                        ),
                        modifier = Modifier.testTag("font_size_${sizeOption.id}")
                    ) {
                        Text(
                            text = strings.fontSizeLabel(sizeOption),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) colors.onAccent else colors.primaryText,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            // Live Font Size Preview Box
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("font_size_live_preview"),
                shape = RoundedCornerShape(16.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.border)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${strings.fontSizePreviewTitle} (${strings.fontSizeLabel(stagedSize)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.accentGlow
                    )
                    Text(
                        text = "வணக்கம் கண்ணா! எப்படி இருக்கே? சாப்பிட்டியா?",
                        style = previewTamilType.transcript,
                        color = colors.primaryText
                    )
                    Text(
                        text = "Hello dear! How are you? Have you eaten?",
                        style = previewType.bodySmall,
                        color = colors.secondaryText
                    )
                }
            }

            Button(
                onClick = { onApplyFontSize(stagedSize) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("apply_font_size_button"),
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.onAccent
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (stagedSize == currentFontSize) {
                        "${strings.applyFontSizeButton} (${strings.appliedBadge})"
                    } else {
                        strings.applyFontSizeButton
                    },
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

/**
 * Section C: Six selectable App UI Languages (Tamil, English, Hindi, Malayalam, Telugu, Kannada).
 * Auto-saves immediately and updates all menus, buttons, and labels while preserving voice AI.
 */
@Composable
fun AppLanguageSettingsCard(
    currentLanguage: AppUiLanguage,
    onSelectAppLanguage: (AppUiLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAmmaColors.current
    val strings = LocalAppStrings.current
    val rows = remember { AppUiLanguage.entries.chunked(2) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_app_language_card"),
        shape = RoundedCornerShape(22.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.2.dp, colors.border)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Language,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = strings.appLanguageSection,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.accentGlow
                )
            }

            Text(
                text = strings.appLanguageSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedText
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { lang ->
                            val selected = currentLanguage == lang
                            Surface(
                                onClick = { onSelectAppLanguage(lang) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("app_lang_${lang.id}"),
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) colors.accent.copy(alpha = 0.20f) else colors.surface,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) colors.accent else colors.border
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = lang.nativeName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (selected) colors.accentGlow else colors.primaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = lang.englishName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.mutedText,
                                            maxLines = 1
                                        )
                                    }
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Selected",
                                            tint = colors.accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Section D: 8 Font Colour choices (with interactive HSV Custom Colour Picker) + 5 App Themes
 * + Live Preview + Apply Theme button.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FontColorAndThemeSettingsCard(
    currentTheme: AppThemePreset,
    currentFontColorPreset: AppFontColorPreset,
    currentCustomColorArgb: Int,
    onApplyThemeAndColor: (AppThemePreset, AppFontColorPreset, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAmmaColors.current
    val strings = LocalAppStrings.current
    val tamilTypography = LocalAmmaTamilTypography.current

    var stagedTheme by remember(currentTheme) { mutableStateOf(currentTheme) }
    var stagedFontColor by remember(currentFontColorPreset) { mutableStateOf(currentFontColorPreset) }

    val initialHsv = remember(currentCustomColorArgb) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(currentCustomColorArgb, it) }
    }
    var customHue by remember(currentCustomColorArgb) { mutableFloatStateOf(initialHsv[0]) }
    var customSat by remember(currentCustomColorArgb) { mutableFloatStateOf(initialHsv[1].coerceAtLeast(0.15f)) }
    var customVal by remember(currentCustomColorArgb) { mutableFloatStateOf(initialHsv[2].coerceAtLeast(0.35f)) }

    val stagedCustomArgb = remember(customHue, customSat, customVal) {
        android.graphics.Color.HSVToColor(floatArrayOf(customHue, customSat, customVal))
    }

    val previewTokens = remember(stagedTheme, stagedFontColor, stagedCustomArgb) {
        resolveAmmaThemeTokens(stagedTheme, stagedFontColor, stagedCustomArgb)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_theme_color_card"),
        shape = RoundedCornerShape(22.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.2.dp, colors.border)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Palette,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = strings.appearanceSection,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.accentGlow
                )
            }

            // 1. Font Colour Choices (7 Presets + Custom Colour Picker)
            Text(
                text = strings.fontColorSection,
                style = MaterialTheme.typography.titleSmall,
                color = colors.primaryText
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppFontColorPreset.entries.forEach { preset ->
                    val selected = stagedFontColor == preset
                    val swatchColor = if (preset == AppFontColorPreset.CUSTOM) {
                        Color(stagedCustomArgb)
                    } else {
                        Color(preset.colorArgb)
                    }
                    Surface(
                        onClick = { stagedFontColor = preset },
                        shape = CircleShape,
                        color = if (selected) colors.accent.copy(alpha = 0.22f) else colors.surface,
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) colors.accent else colors.border
                        ),
                        modifier = Modifier.testTag("font_color_${preset.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (preset == AppFontColorPreset.CUSTOM) {
                                Icon(
                                    imageVector = Icons.Default.ColorLens,
                                    contentDescription = null,
                                    tint = swatchColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .border(1.dp, colors.border, CircleShape)
                                )
                            }
                            Text(
                                text = strings.fontColorLabel(preset),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) colors.accentGlow else colors.primaryText
                            )
                        }
                    }
                }
            }

            // Interactive HSV Custom Colour Picker when Custom Colour is active
            AnimatedVisibility(
                visible = stagedFontColor == AppFontColorPreset.CUSTOM,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_color_picker"),
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.border)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.customColorTitle,
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.accentGlow
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(Color(stagedCustomArgb))
                                        .border(1.dp, colors.border, CircleShape)
                                )
                                Text(
                                    text = String.format("#%06X", 0xFFFFFF and stagedCustomArgb),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.secondaryText
                                )
                            }
                        }

                        // Rainbow hue gradient strip
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color.Red,
                                            Color.Yellow,
                                            Color.Green,
                                            Color.Cyan,
                                            Color.Blue,
                                            Color.Magenta,
                                            Color.Red
                                        )
                                    )
                                )
                        )

                        Text(
                            text = "${strings.hueLabel}: ${customHue.toInt()}°",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedText
                        )
                        Slider(
                            value = customHue,
                            onValueChange = { customHue = it },
                            valueRange = 0f..360f,
                            colors = SliderDefaults.colors(
                                thumbColor = Color(stagedCustomArgb),
                                activeTrackColor = Color(stagedCustomArgb)
                            ),
                            modifier = Modifier.testTag("custom_color_hue_slider")
                        )

                        Text(
                            text = "${strings.saturationLabel}: ${(customSat * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedText
                        )
                        Slider(
                            value = customSat,
                            onValueChange = { customSat = it },
                            valueRange = 0.05f..1f,
                            colors = SliderDefaults.colors(
                                thumbColor = colors.accent,
                                activeTrackColor = colors.accent
                            ),
                            modifier = Modifier.testTag("custom_color_sat_slider")
                        )

                        Text(
                            text = "${strings.brightnessLabel}: ${(customVal * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedText
                        )
                        Slider(
                            value = customVal,
                            onValueChange = { customVal = it },
                            valueRange = 0.2f..1f,
                            colors = SliderDefaults.colors(
                                thumbColor = colors.accent,
                                activeTrackColor = colors.accent
                            ),
                            modifier = Modifier.testTag("custom_color_val_slider")
                        )
                    }
                }
            }

            // 2. Five Application Themes
            Text(
                text = strings.themeSection,
                style = MaterialTheme.typography.titleSmall,
                color = colors.primaryText
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppThemePreset.entries.forEach { theme ->
                    val selected = stagedTheme == theme
                    val swatch = remember(theme) {
                        resolveAmmaThemeTokens(theme, AppFontColorPreset.WHITE, 0xFFE8A849.toInt())
                    }
                    Surface(
                        onClick = { stagedTheme = theme },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("theme_option_${theme.id}"),
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) colors.accent.copy(alpha = 0.20f) else colors.surface,
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) colors.accent else colors.border
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                // Mini 3-swatch theme preview
                                Row(horizontalArrangement = Arrangement.spacedBy((-4).dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(swatch.background)
                                            .border(1.dp, swatch.border, CircleShape)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(swatch.cardSurface)
                                            .border(1.dp, swatch.border, CircleShape)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(swatch.accent)
                                            .border(1.dp, swatch.border, CircleShape)
                                    )
                                }
                                Text(
                                    text = strings.themeLabel(theme),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (selected) colors.accentGlow else colors.primaryText
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = colors.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 3. Live Theme + Font Colour Preview Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("theme_live_preview"),
                shape = RoundedCornerShape(18.dp),
                color = previewTokens.surface,
                border = BorderStroke(1.5.dp, previewTokens.border)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.themePreviewTitle,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = previewTokens.accentGlow
                        )
                        Surface(
                            shape = CircleShape,
                            color = previewTokens.accent
                        ) {
                            Text(
                                text = strings.ammaDisplayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = previewTokens.onAccent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = previewTokens.cardSurface,
                        border = BorderStroke(1.dp, previewTokens.border)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "வணக்கம் கண்ணா! அம்மா உனக்காகக் காத்திருக்கேன்.",
                                style = tamilTypography.transcript,
                                color = previewTokens.primaryText
                            )
                            Text(
                                text = "Hello dear! Amma is waiting to talk with you.",
                                style = MaterialTheme.typography.bodySmall,
                                color = previewTokens.secondaryText
                            )
                        }
                    }
                }
            }

            // 4. Apply Theme Button
            Button(
                onClick = {
                    onApplyThemeAndColor(stagedTheme, stagedFontColor, stagedCustomArgb)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("apply_theme_button"),
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.onAccent
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = strings.applyThemeButton,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}
