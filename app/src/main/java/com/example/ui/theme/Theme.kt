package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.model.ThemeMode

@Immutable
data class TelemetryColors(
    val cpu: Color,
    val memory: Color,
    val gpu: Color,
    val networkRx: Color,
    val networkTx: Color,
    val healthy: Color,
    val warning: Color,
    val critical: Color,
    val cardBorder: Color,
    val gaugeTrack: Color,
    val bannerScrim: Color,
)

private val DarkTelemetryColors = TelemetryColors(
    cpu = CyanPrimaryDark,
    memory = EmeraldAccentDark,
    gpu = AmberAccentDark,
    networkRx = CyanPrimaryDark,
    networkTx = VioletAccentDark,
    healthy = EmeraldAccentDark,
    warning = AmberAccentDark,
    critical = CrimsonAccentDark,
    cardBorder = ObsidianOutline,
    gaugeTrack = ObsidianSurfaceHighest,
    bannerScrim = ObsidianBg,
)

private val LightTelemetryColors = TelemetryColors(
    cpu = CyanPrimaryLight,
    memory = EmeraldAccentLight,
    gpu = AmberAccentLight,
    networkRx = CyanPrimaryLight,
    networkTx = VioletAccentLight,
    healthy = EmeraldAccentLight,
    warning = AmberAccentLight,
    critical = CrimsonAccentLight,
    cardBorder = LabOutline,
    gaugeTrack = LabSurfaceHighest,
    bannerScrim = ObsidianBg,
)

val LocalTelemetryColors = staticCompositionLocalOf { DarkTelemetryColors }

private val DarkColorScheme = darkColorScheme(
    primary = CyanPrimaryDark,
    onPrimary = CyanOnDark,
    primaryContainer = CyanContainerDark,
    onPrimaryContainer = SlateInk,
    secondary = EmeraldAccentDark,
    onSecondary = Color(0xFF04210F),
    secondaryContainer = EmeraldContainerDark,
    onSecondaryContainer = Color(0xFFBBF7D0),
    tertiary = AmberAccentDark,
    onTertiary = Color(0xFF291800),
    tertiaryContainer = AmberContainerDark,
    onTertiaryContainer = Color(0xFFFDE68A),
    error = CrimsonAccentDark,
    onError = Color.White,
    errorContainer = CrimsonContainerDark,
    onErrorContainer = Color(0xFFFECDD3),
    background = ObsidianBg,
    onBackground = SlateInk,
    surface = ObsidianSurface,
    onSurface = SlateInk,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = SlateMuted,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurface,
    surfaceContainerHigh = ObsidianSurfaceElevated,
    surfaceContainerHighest = ObsidianSurfaceHighest,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle,
)

private val LightColorScheme = lightColorScheme(
    primary = CyanPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = CyanContainerLight,
    onPrimaryContainer = Color(0xFF082F49),
    secondary = EmeraldAccentLight,
    onSecondary = Color.White,
    secondaryContainer = EmeraldContainerLight,
    onSecondaryContainer = Color(0xFF052E16),
    tertiary = AmberAccentLight,
    onTertiary = Color.White,
    tertiaryContainer = AmberContainerLight,
    onTertiaryContainer = Color(0xFF451A03),
    error = CrimsonAccentLight,
    onError = Color.White,
    errorContainer = CrimsonContainerLight,
    onErrorContainer = Color(0xFF881337),
    background = LabBg,
    onBackground = LabInk,
    surface = LabSurface,
    onSurface = LabInk,
    surfaceVariant = LabSurfaceElevated,
    onSurfaceVariant = LabMuted,
    surfaceContainerLowest = LabSurface,
    surfaceContainerLow = LabBg,
    surfaceContainer = LabSurface,
    surfaceContainerHigh = LabSurfaceElevated,
    surfaceContainerHighest = LabSurfaceHighest,
    outline = LabOutline,
    outlineVariant = Color(0xFFE2E8F0),
)

private val RigPulseShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun RigPulseTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (isDark) DarkColorScheme else LightColorScheme
    val telemetryColors = if (isDark) DarkTelemetryColors else LightTelemetryColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !isDark
            controller.isAppearanceLightNavigationBars = !isDark
        }
    }

    CompositionLocalProvider(LocalTelemetryColors provides telemetryColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = RigPulseTypography,
            shapes = RigPulseShapes,
            content = content,
        )
    }
}
