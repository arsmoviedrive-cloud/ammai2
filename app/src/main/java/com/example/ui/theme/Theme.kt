package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val AmmaDarkColorScheme = darkColorScheme(
    primary = MarigoldGold,
    onPrimary = DeepSandalwood,
    primaryContainer = DeepBronze,
    onPrimaryContainer = SoftAmberGlow,
    secondary = KumkumTerracotta,
    onSecondary = JasmineCream,
    secondaryContainer = SoftCoralTint,
    onSecondaryContainer = SoftIvory,
    tertiary = ListeningEmerald,
    onTertiary = DeepSandalwood,
    background = DeepSandalwood,
    onBackground = JasmineCream,
    surface = WarmEspresso,
    onSurface = JasmineCream,
    surfaceVariant = RoastedTeak,
    onSurfaceVariant = SoftIvory,
    outline = HairlineOutline,
    error = EndCallCrimson,
    onError = JasmineCream
)

private val AmmaShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

@Composable
fun AmmaAiTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AmmaDarkColorScheme,
        typography = AmmaTypography,
        shapes = AmmaShapes,
        content = content
    )
}
