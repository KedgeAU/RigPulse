package com.example.wear.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material.Colors
import androidx.wear.compose.material.MaterialTheme
import com.example.wear.R

// Tokyo Storm OLED tokens
val WearStormDeep = Color(0xFF1A1B26)
val WearStormBase = Color(0xFF24283B)
val WearStormSurface = Color(0xFF292E42)
val WearStormBorder = Color(0xFF414868)
val WearStormTextPrimary = Color(0xFFC0CAF5)
val WearStormTextBody = Color(0xFFA9B1D6)
val WearStormTextMuted = Color(0xFF565F89)
val WearStormAccent = Color(0xFF7AA2F7)
val WearStormCyan = Color(0xFF7DCFFF)
val WearStormPurpleMac = Color(0xFFBB9AF7)
val WearStormGreen = Color(0xFF9ECE6A)
val WearStormAmber = Color(0xFFFF9E64)
val WearStormCoral = Color(0xFFF7768E)

// Basalt OLED tokens (pure #000000 canvas on Wear OS OLED, zero neon)
val WearBasaltCanvas = Color(0xFF000000)
val WearBasaltSurface = Color(0xFF171E27)
val WearBasaltRaised = Color(0xFF1F2833)
val WearBasaltBorder = Color(0xFF2D3745)
val WearBasaltTextPrimary = Color(0xFFE6ECF2)
val WearBasaltTextBody = Color(0xFFA7B4C4)
val WearBasaltTextMuted = Color(0xFF788699)
val WearBasaltBrass = Color(0xFFB0936A)
val WearBasaltSteelTeal = Color(0xFF6EA0BC)
val WearBasaltOk = Color(0xFF6D9C7E)
val WearBasaltWarn = Color(0xFFC2955B)
val WearBasaltError = Color(0xFFBE6B6B)

val WearJetBrainsMono = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.SemiBold),
    Font(R.font.jetbrains_mono, FontWeight.Bold),
)

val WearIbmPlexMono = FontFamily(
    Font(R.font.ibm_plex_mono_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_mono_medium, FontWeight.Medium),
    Font(R.font.ibm_plex_mono_semibold, FontWeight.SemiBold),
    Font(R.font.ibm_plex_mono_bold, FontWeight.Bold),
)

val WearIbmPlexSans = FontFamily(
    Font(R.font.ibm_plex_sans_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_sans_medium, FontWeight.Medium),
    Font(R.font.ibm_plex_sans_semibold, FontWeight.SemiBold),
    Font(R.font.ibm_plex_sans_bold, FontWeight.Bold),
)

@Immutable
data class WearPalette(
    val bgDeep: Color,
    val surface: Color,
    val border: Color,
    val textPrimary: Color,
    val textBody: Color,
    val textMuted: Color,
    val accent: Color,
    val info: Color,
    val macAccent: Color,
    val ok: Color,
    val warn: Color,
    val error: Color,
    val monoFont: FontFamily,
    val bodyFont: FontFamily,
) {
    val monoMetric: TextStyle
        get() = TextStyle(
            fontFamily = monoFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            lineHeight = 16.sp,
            fontFeatureSettings = "tnum",
        )

    val monoLabel: TextStyle
        get() = TextStyle(
            fontFamily = monoFont,
            fontWeight = FontWeight.Medium,
            fontSize = 9.sp,
            lineHeight = 12.sp,
            letterSpacing = 0.4.sp,
            fontFeatureSettings = "tnum",
        )
}

val TokyoStormWearPalette = WearPalette(
    bgDeep = WearStormDeep,
    surface = WearStormSurface,
    border = WearStormBorder,
    textPrimary = WearStormTextPrimary,
    textBody = WearStormTextBody,
    textMuted = WearStormTextMuted,
    accent = WearStormAccent,
    info = WearStormCyan,
    macAccent = WearStormPurpleMac,
    ok = WearStormGreen,
    warn = WearStormAmber,
    error = WearStormCoral,
    monoFont = WearJetBrainsMono,
    bodyFont = WearJetBrainsMono,
)

val BasaltOledWearPalette = WearPalette(
    bgDeep = WearBasaltCanvas,
    surface = WearBasaltSurface,
    border = WearBasaltBorder,
    textPrimary = WearBasaltTextPrimary,
    textBody = WearBasaltTextBody,
    textMuted = WearBasaltTextMuted,
    accent = WearBasaltBrass,
    info = WearBasaltSteelTeal,
    macAccent = WearBasaltBrass,
    ok = WearBasaltOk,
    warn = WearBasaltWarn,
    error = WearBasaltError,
    monoFont = WearIbmPlexMono,
    bodyFont = WearIbmPlexSans,
)

val LocalWearPalette = staticCompositionLocalOf { TokyoStormWearPalette }

val WearMonoMetric = TokyoStormWearPalette.monoMetric
val WearMonoLabel = TokyoStormWearPalette.monoLabel

private val WearTokyoStormColors = Colors(
    primary = WearStormAccent,
    primaryVariant = WearStormCyan,
    secondary = WearStormGreen,
    secondaryVariant = WearStormGreen,
    background = WearStormDeep,
    surface = WearStormSurface,
    error = WearStormCoral,
    onPrimary = WearStormDeep,
    onSecondary = WearStormDeep,
    onBackground = WearStormTextPrimary,
    onSurface = WearStormTextPrimary,
    onSurfaceVariant = WearStormTextBody,
    onError = WearStormDeep,
)

private val WearBasaltOledColors = Colors(
    primary = WearBasaltBrass,
    primaryVariant = WearBasaltSteelTeal,
    secondary = WearBasaltOk,
    secondaryVariant = WearBasaltOk,
    background = WearBasaltCanvas,
    surface = WearBasaltSurface,
    error = WearBasaltError,
    onPrimary = WearBasaltCanvas,
    onSecondary = WearBasaltCanvas,
    onBackground = WearBasaltTextPrimary,
    onSurface = WearBasaltTextPrimary,
    onSurfaceVariant = WearBasaltTextBody,
    onError = WearBasaltCanvas,
)

@Composable
fun WearRigPulseTheme(
    isBasalt: Boolean = false,
    content: @Composable () -> Unit,
) {
    val palette = if (isBasalt) BasaltOledWearPalette else TokyoStormWearPalette
    val colors = if (isBasalt) WearBasaltOledColors else WearTokyoStormColors
    CompositionLocalProvider(LocalWearPalette provides palette) {
        MaterialTheme(
            colors = colors,
            content = content,
        )
    }
}
