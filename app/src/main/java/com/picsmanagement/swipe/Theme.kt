package com.picsmanagement.swipe

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Retro office terminal: deep blue-teal, pale cyan text, pastel mint and coral. */
object Palette {
    val Background = Color(0xFF0D1A21)
    val Surface = Color(0xFF11222B)
    val Hairline = Color(0xFF26414C)
    val Text = Color(0xFFD3E9EA)
    val TextMuted = Color(0xFF6F8E95)
    val Accent = Color(0xFFA3DCCF) // keep: pastel mint
    val Danger = Color(0xFFE8AA9C) // trash: pastel coral
}

val PlexMono = FontFamily(
    Font(R.font.plex_mono_light, FontWeight.Light),
    Font(R.font.plex_mono_regular, FontWeight.Normal),
    Font(R.font.plex_mono_medium, FontWeight.Medium),
    Font(R.font.plex_mono_semibold, FontWeight.SemiBold),
)

private fun TextStyle.mono() = copy(fontFamily = PlexMono)

private val AppTypography = Typography().let { t ->
    t.copy(
        displayLarge = t.displayLarge.mono(),
        displayMedium = t.displayMedium.mono(),
        displaySmall = t.displaySmall.mono().copy(
            fontWeight = FontWeight.Normal, fontSize = 30.sp, lineHeight = 38.sp, letterSpacing = (-0.5).sp,
        ),
        headlineLarge = t.headlineLarge.mono(),
        headlineMedium = t.headlineMedium.mono(),
        headlineSmall = t.headlineSmall.mono().copy(fontSize = 24.sp, lineHeight = 32.sp),
        titleLarge = t.titleLarge.mono(),
        titleMedium = t.titleMedium.mono().copy(fontWeight = FontWeight.Medium),
        titleSmall = t.titleSmall.mono(),
        bodyLarge = t.bodyLarge.mono(),
        bodyMedium = t.bodyMedium.mono().copy(fontSize = 14.sp, lineHeight = 22.sp),
        bodySmall = t.bodySmall.mono().copy(fontSize = 12.sp, lineHeight = 18.sp),
        labelLarge = t.labelLarge.mono().copy(fontWeight = FontWeight.Medium, letterSpacing = 1.5.sp),
        labelMedium = t.labelMedium.mono(),
        labelSmall = t.labelSmall.mono().copy(
            fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 1.2.sp,
        ),
    )
}

private val AppColors = darkColorScheme(
    primary = Palette.Accent,
    onPrimary = Palette.Background,
    background = Palette.Background,
    onBackground = Palette.Text,
    surface = Palette.Background,
    onSurface = Palette.Text,
    surfaceVariant = Palette.Surface,
    onSurfaceVariant = Palette.TextMuted,
    outline = Palette.Hairline,
    outlineVariant = Palette.Hairline,
    error = Palette.Danger,
)

@Composable
fun PhotoSwipeTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AppColors, typography = AppTypography) {
        Surface(Modifier.fillMaxSize(), color = Palette.Background, content = content)
    }
}
