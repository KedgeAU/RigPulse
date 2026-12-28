package com.example.wear.ui

import androidx.compose.runtime.Composable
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

val WearJetBrainsMono = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.SemiBold),
    Font(R.font.jetbrains_mono, FontWeight.Bold),
)

val WearMonoMetric = TextStyle(
    fontFamily = WearJetBrainsMono,
    fontWeight = FontWeight.SemiBold,
    fontSize = 13.sp,
    lineHeight = 16.sp,
    fontFeatureSettings = "tnum",
)

val WearMonoLabel = TextStyle(
    fontFamily = WearJetBrainsMono,
    fontWeight = FontWeight.Medium,
    fontSize = 9.sp,
    lineHeight = 12.sp,
    letterSpacing = 0.4.sp,
    fontFeatureSettings = "tnum",
)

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

@Composable
fun WearRigPulseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colors = WearTokyoStormColors,
        content = content,
    )
}
