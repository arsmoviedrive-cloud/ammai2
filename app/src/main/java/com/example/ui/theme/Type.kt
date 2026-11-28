package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val PlayfairDisplayFontFamily = FontFamily(
    Font(R.font.playfair_display, FontWeight.Normal),
    Font(R.font.playfair_display, FontWeight.Medium),
    Font(R.font.playfair_display, FontWeight.SemiBold),
    Font(R.font.playfair_display, FontWeight.Bold)
)

val PlusJakartaSansFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

val NotoSansTamilFontFamily = FontFamily(
    Font(R.font.noto_sans_tamil, FontWeight.Normal),
    Font(R.font.noto_sans_tamil, FontWeight.Medium),
    Font(R.font.noto_sans_tamil, FontWeight.SemiBold),
    Font(R.font.noto_sans_tamil, FontWeight.Bold)
)

val TamilGreetingTextStyle = TextStyle(
    fontFamily = NotoSansTamilFontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 18.sp,
    lineHeight = 28.sp,
    letterSpacing = 0.1.sp
)

val TamilTranscriptTextStyle = TextStyle(
    fontFamily = NotoSansTamilFontFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 15.sp,
    lineHeight = 23.sp,
    letterSpacing = 0.15.sp
)

val TamilCaptionTextStyle = TextStyle(
    fontFamily = NotoSansTamilFontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 12.sp,
    lineHeight = 17.sp
)

val AmmaTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = PlayfairDisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.25).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = PlayfairDisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 32.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = PlayfairDisplayFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleLarge = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.2.sp
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.3.sp
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp
    )
)

@androidx.compose.runtime.Immutable
data class AmmaTamilTypography(
    val greeting: TextStyle = TamilGreetingTextStyle,
    val transcript: TextStyle = TamilTranscriptTextStyle,
    val caption: TextStyle = TamilCaptionTextStyle
)

val LocalAmmaTamilTypography = androidx.compose.runtime.staticCompositionLocalOf {
    AmmaTamilTypography()
}

private fun TextStyle.scaleBy(factor: Float): TextStyle = copy(
    fontSize = (fontSize.value * factor).sp,
    lineHeight = (lineHeight.value * factor).sp
)

fun scaledTamilTypography(scale: Float): AmmaTamilTypography = AmmaTamilTypography(
    greeting = TamilGreetingTextStyle.scaleBy(scale),
    transcript = TamilTranscriptTextStyle.scaleBy(scale),
    caption = TamilCaptionTextStyle.scaleBy(scale)
)

fun scaledAmmaTypography(scale: Float): Typography = Typography(
    displaySmall = AmmaTypography.displaySmall.scaleBy(scale),
    headlineMedium = AmmaTypography.headlineMedium.scaleBy(scale),
    headlineSmall = AmmaTypography.headlineSmall.scaleBy(scale),
    titleLarge = AmmaTypography.titleLarge.scaleBy(scale),
    titleMedium = AmmaTypography.titleMedium.scaleBy(scale),
    titleSmall = AmmaTypography.titleSmall.scaleBy(scale),
    bodyLarge = AmmaTypography.bodyLarge.scaleBy(scale),
    bodyMedium = AmmaTypography.bodyMedium.scaleBy(scale),
    bodySmall = AmmaTypography.bodySmall.scaleBy(scale),
    labelLarge = AmmaTypography.labelLarge.scaleBy(scale),
    labelMedium = AmmaTypography.labelMedium.scaleBy(scale),
    labelSmall = AmmaTypography.labelSmall.scaleBy(scale)
)
