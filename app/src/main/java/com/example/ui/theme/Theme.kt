package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.AppFontColorPreset
import com.example.data.AppFontSize
import com.example.data.AppThemePreset
import com.example.data.AppUiLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.localizedStringsFor

/**
 * Extended theme tokens powering all 5 Amma AI V6 application themes and user-selected font colour.
 */
@Immutable
data class AmmaThemeTokens(
    val background: Color = DeepSandalwood,
    val sheetBackdrop: Color = Color(0xEB1A110C),
    val surface: Color = WarmEspresso,
    val cardSurface: Color = RoastedTeak,
    val glassSurface: Color = WarmGlassSurface,
    val glassElevated: Color = WarmGlassElevated,
    val accent: Color = MarigoldGold,
    val accentGlow: Color = SoftAmberGlow,
    val onAccent: Color = DeepSandalwood,
    val border: Color = HairlineOutline,
    val primaryText: Color = JasmineCream,
    val secondaryText: Color = SoftIvory,
    val mutedText: Color = WarmTaupe,
    val isLight: Boolean = false
)

val LocalAmmaColors = staticCompositionLocalOf { AmmaThemeTokens() }

fun resolveAmmaThemeTokens(
    themePreset: AppThemePreset,
    fontColorPreset: AppFontColorPreset,
    customFontColorArgb: Int
): AmmaThemeTokens {
    val base = when (themePreset) {
        AppThemePreset.PREMIUM_GOLD -> AmmaThemeTokens(
            background = DeepSandalwood,
            sheetBackdrop = Color(0xEB1B110B),
            surface = WarmEspresso,
            cardSurface = RoastedTeak,
            glassSurface = WarmGlassSurface,
            glassElevated = WarmGlassElevated,
            accent = MarigoldGold,
            accentGlow = SoftAmberGlow,
            onAccent = DeepSandalwood,
            border = Color(0x66E8A849),
            primaryText = JasmineCream,
            secondaryText = SoftIvory,
            mutedText = WarmTaupe,
            isLight = false
        )

        AppThemePreset.DARK -> AmmaThemeTokens(
            background = Color(0xFF0E0F12),
            sheetBackdrop = Color(0xF0121418),
            surface = Color(0xFF171A20),
            cardSurface = Color(0xFF212630),
            glassSurface = Color(0xCC16191F),
            glassElevated = Color(0xE0212630),
            accent = Color(0xFFD8B46C),
            accentGlow = Color(0xFFF3DDA8),
            onAccent = Color(0xFF121418),
            border = Color(0x55D8B46C),
            primaryText = Color(0xFFF6F7F9),
            secondaryText = Color(0xFFD9DEE7),
            mutedText = Color(0xFF9BA4B4),
            isLight = false
        )

        AppThemePreset.LIGHT -> AmmaThemeTokens(
            background = Color(0xFFFBF5EB),
            sheetBackdrop = Color(0xF5F7EFE2),
            surface = Color(0xFFFFFAF2),
            cardSurface = Color(0xFFF3E6D3),
            glassSurface = Color(0xE0FFF9F0),
            glassElevated = Color(0xEDFAF0E1),
            accent = Color(0xFFC57B1E),
            accentGlow = Color(0xFF9C5B0E),
            onAccent = Color(0xFFFFFAF2),
            border = Color(0x70C57B1E),
            primaryText = Color(0xFF231710),
            secondaryText = Color(0xFF433024),
            mutedText = Color(0xFF705848),
            isLight = true
        )

        AppThemePreset.ROSE_GOLD -> AmmaThemeTokens(
            background = Color(0xFF1A0F14),
            sheetBackdrop = Color(0xEB211219),
            surface = Color(0xFF27151E),
            cardSurface = Color(0xFF351D29),
            glassSurface = Color(0xCC27151E),
            glassElevated = Color(0xE0371E2B),
            accent = Color(0xFFE6A1A8),
            accentGlow = Color(0xFFF7CCD0),
            onAccent = Color(0xFF1E0F15),
            border = Color(0x66E6A1A8),
            primaryText = Color(0xFFFFF4F6),
            secondaryText = Color(0xFFF2D6DA),
            mutedText = Color(0xFFC59EA6),
            isLight = false
        )

        AppThemePreset.TRADITIONAL_TAMIL -> AmmaThemeTokens(
            background = Color(0xFF1D090A),
            sheetBackdrop = Color(0xEB260B0D),
            surface = Color(0xFF300F12),
            cardSurface = Color(0xFF411519),
            glassSurface = Color(0xCC2D0E10),
            glassElevated = Color(0xE0411519),
            accent = Color(0xFFF3B229),
            accentGlow = Color(0xFFFFD873),
            onAccent = Color(0xFF24090A),
            border = Color(0x73F3B229),
            primaryText = Color(0xFFFFF7E6),
            secondaryText = Color(0xFFF6E2BE),
            mutedText = Color(0xFFD0AE85),
            isLight = false
        )
    }

    // Apply user-selected font colour cleanly across text tokens
    val chosenFontColor = when (fontColorPreset) {
        AppFontColorPreset.CUSTOM -> Color(customFontColorArgb)
        AppFontColorPreset.WHITE -> if (base.isLight) base.primaryText else Color(fontColorPreset.colorArgb)
        else -> Color(fontColorPreset.colorArgb)
    }
    val secondaryResolved = if (fontColorPreset == AppFontColorPreset.WHITE && base.isLight) {
        base.secondaryText
    } else {
        chosenFontColor.copy(alpha = 0.86f)
    }

    return base.copy(
        primaryText = chosenFontColor,
        secondaryText = secondaryResolved
    )
}

private fun buildColorScheme(tokens: AmmaThemeTokens): ColorScheme {
    return if (tokens.isLight) {
        lightColorScheme(
            primary = tokens.accent,
            onPrimary = tokens.onAccent,
            primaryContainer = tokens.cardSurface,
            onPrimaryContainer = tokens.accentGlow,
            secondary = KumkumTerracotta,
            onSecondary = JasmineCream,
            tertiary = ListeningEmerald,
            onTertiary = DeepSandalwood,
            background = tokens.background,
            onBackground = tokens.primaryText,
            surface = tokens.surface,
            onSurface = tokens.primaryText,
            surfaceVariant = tokens.cardSurface,
            onSurfaceVariant = tokens.secondaryText,
            outline = tokens.border,
            error = EndCallCrimson,
            onError = JasmineCream
        )
    } else {
        darkColorScheme(
            primary = tokens.accent,
            onPrimary = tokens.onAccent,
            primaryContainer = DeepBronze,
            onPrimaryContainer = tokens.accentGlow,
            secondary = KumkumTerracotta,
            onSecondary = JasmineCream,
            secondaryContainer = SoftCoralTint,
            onSecondaryContainer = tokens.secondaryText,
            tertiary = ListeningEmerald,
            onTertiary = DeepSandalwood,
            background = tokens.background,
            onBackground = tokens.primaryText,
            surface = tokens.surface,
            onSurface = tokens.primaryText,
            surfaceVariant = tokens.cardSurface,
            onSurfaceVariant = tokens.secondaryText,
            outline = tokens.border,
            error = EndCallCrimson,
            onError = JasmineCream
        )
    }
}

private val AmmaShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

@Composable
fun AmmaAiTheme(
    themePreset: AppThemePreset = AppThemePreset.PREMIUM_GOLD,
    fontSize: AppFontSize = AppFontSize.MEDIUM,
    fontColorPreset: AppFontColorPreset = AppFontColorPreset.WHITE,
    customFontColorArgb: Int = 0xFFE8A849.toInt(),
    appUiLanguage: AppUiLanguage = AppUiLanguage.ENGLISH,
    content: @Composable () -> Unit
) {
    val tokens = remember(themePreset, fontColorPreset, customFontColorArgb) {
        resolveAmmaThemeTokens(themePreset, fontColorPreset, customFontColorArgb)
    }
    val colorScheme = remember(tokens) { buildColorScheme(tokens) }
    val typography = remember(fontSize) { scaledAmmaTypography(fontSize.scaleFactor) }
    val tamilTypography = remember(fontSize) { scaledTamilTypography(fontSize.scaleFactor) }
    val appStrings = remember(appUiLanguage) { localizedStringsFor(appUiLanguage) }

    CompositionLocalProvider(
        LocalAmmaColors provides tokens,
        LocalAmmaTamilTypography provides tamilTypography,
        LocalAppStrings provides appStrings
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = AmmaShapes,
            content = content
        )
    }
}
