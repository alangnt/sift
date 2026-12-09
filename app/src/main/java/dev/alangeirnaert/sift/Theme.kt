package dev.alangeirnaert.sift

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Swiss print: ink on paper, one grey, and a single red kept for "trash".
 * Hierarchy comes from weight and size, not from color.
 */
object Palette {
    val Background = Color(0xFFF4F4F1) // paper
    val Surface = Color(0xFFE8E8E4) // photo placeholder, pressed states
    val Hairline = Color(0xFFD6D6D1) // light rules between rows
    val Text = Color(0xFF111111) // ink
    val TextMuted = Color(0xFF85857F) // the one grey
    val Accent = Text // "keep" and primary actions: plain ink
    val Danger = Color(0xFFE2231A) // Swiss red: trash and errors only
}

/** Inter for text, Inter Display for headlines: a neutral grotesk, tighter at large sizes. */
val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
)
val InterDisplay = FontFamily(Font(R.font.inter_display_bold, FontWeight.Bold))

/** Tabular figures: counters don't wobble as digits change. */
private const val Features = "tnum"

private fun text(size: Int, line: Int, weight: FontWeight = FontWeight.Normal, tracking: TextUnit = 0.sp) = TextStyle(
    fontFamily = Inter,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking,
    fontFeatureSettings = Features,
)

private fun display(size: Int, line: Int) = TextStyle(
    fontFamily = InterDisplay,
    fontWeight = FontWeight.Bold,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = (-0.03).em, // set tight, like a poster
    fontFeatureSettings = Features,
)

private val AppTypography = Typography(
    displayLarge = display(56, 56),
    displayMedium = display(44, 46),
    displaySmall = display(34, 36),
    headlineLarge = display(30, 34),
    headlineMedium = display(26, 30),
    headlineSmall = display(22, 26),
    titleLarge = text(20, 26, FontWeight.SemiBold, (-0.2).sp),
    titleMedium = text(16, 22, FontWeight.SemiBold, (-0.1).sp),
    titleSmall = text(14, 20, FontWeight.SemiBold),
    bodyLarge = text(16, 24),
    bodyMedium = text(15, 22),
    bodySmall = text(13, 18),
    labelLarge = text(15, 20, FontWeight.Medium), // buttons
    labelMedium = text(13, 18, FontWeight.Medium),
    labelSmall = text(12, 16, FontWeight.Medium, 0.2.sp), // counters, metadata
)

private val AppColors = lightColorScheme(
    primary = Palette.Text,
    onPrimary = Palette.Background,
    background = Palette.Background,
    onBackground = Palette.Text,
    surface = Palette.Background,
    onSurface = Palette.Text,
    surfaceVariant = Palette.Surface,
    onSurfaceVariant = Palette.TextMuted,
    outline = Palette.Text,
    outlineVariant = Palette.Hairline,
    error = Palette.Danger,
)

@Composable
fun SiftTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AppColors, typography = AppTypography) {
        Surface(Modifier.fillMaxSize(), color = Palette.Background, contentColor = Palette.Text, content = content)
    }
}
