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
    val info: Color,
    val macAccent: Color,
    val windowsAccent: Color,
    val androidAccent: Color,
    val cardBorder: Color,
    val gaugeTrack: Color,
    val bannerScrim: Color,
    val navSurface: Color,
    val codeSurface: Color,
    val mutedText: Color,
)

private val DarkTelemetryColors = TelemetryColors(
    cpu = StormAccentPrimary,
    memory = StormGreenHealthy,
    gpu = StormAmberWarning,
    networkRx = StormCyan,
    networkTx = StormPurpleMac,
    healthy = StormGreenHealthy,
    warning = StormAmberWarning,
    critical = StormCoralError,
    info = StormCyan,
    macAccent = StormPurpleMac,
    windowsAccent = StormWindowsGrey,
    androidAccent = StormGreenHealthy,
    cardBorder = StormBorderSubtle,
    gaugeTrack = StormBgDeep,
    bannerScrim = StormBgDeep,
    navSurface = StormBgDeep,
    codeSurface = StormBgDeep,
    mutedText = StormTextMuted,
)

private val LightTelemetryColors = TelemetryColors(
    cpu = CyanPrimaryLight,
    memory = EmeraldAccentLight,
    gpu = AmberAccentLight,
    networkRx = CyanInfoLight,
    networkTx = VioletAccentLight,
    healthy = EmeraldAccentLight,
    warning = AmberAccentLight,
    critical = CrimsonAccentLight,
    info = CyanInfoLight,
    macAccent = VioletAccentLight,
    windowsAccent = LabMuted,
    androidAccent = EmeraldAccentLight,
    cardBorder = LabOutline,
    gaugeTrack = LabSurfaceHighest,
    bannerScrim = StormBgDeep,
    navSurface = LabSurface,
    codeSurface = LabSurfaceElevated,
    mutedText = LabMuted,
)

private val BasaltTelemetryColors = TelemetryColors(
    cpu = BasaltBrassPrimary,
    memory = BasaltOk,
    gpu = BasaltWarn,
    networkRx = BasaltSteelTealInfo,
    networkTx = BasaltBrassPrimary,
    healthy = BasaltOk,
    warning = BasaltWarn,
    critical = BasaltError,
    info = BasaltSteelTealInfo,
    macAccent = BasaltBrassPrimary,
    windowsAccent = BasaltSteelTealInfo,
    androidAccent = BasaltOk,
    cardBorder = BasaltBorder,
    gaugeTrack = BasaltCanvas,
    bannerScrim = BasaltCanvas,
    navSurface = BasaltCanvas,
    codeSurface = BasaltCanvas,
    mutedText = BasaltTextMuted,
)

val LocalTelemetryColors = staticCompositionLocalOf { DarkTelemetryColors }

private val DarkColorScheme = darkColorScheme(
    primary = StormAccentPrimary,
    onPrimary = StormOnAccent,
    primaryContainer = StormAccentPrimaryContainer,
    onPrimaryContainer = StormTextPrimary,
    secondary = StormGreenHealthy,
    onSecondary = StormOnAccent,
    secondaryContainer = StormGreenContainer,
    onSecondaryContainer = StormTextPrimary,
    tertiary = StormAmberWarning,
    onTertiary = StormOnAccent,
    tertiaryContainer = StormAmberContainer,
    onTertiaryContainer = StormTextPrimary,
    error = StormCoralError,
    onError = StormOnAccent,
    errorContainer = StormCoralContainer,
    onErrorContainer = StormTextPrimary,
    background = StormBgBase,
    onBackground = StormTextPrimary,
    surface = StormSurface,
    onSurface = StormTextPrimary,
    surfaceVariant = StormBgDeep,
    onSurfaceVariant = StormTextBody,
    surfaceContainerLowest = StormBgDeep,
    surfaceContainerLow = StormBgBase,
    surfaceContainer = StormSurface,
    surfaceContainerHigh = StormSurfaceElevated,
    surfaceContainerHighest = StormSurfaceElevated,
    outline = StormBorderSubtle,
    outlineVariant = StormBorderSubtle,
)

private val LightColorScheme = lightColorScheme(
    primary = CyanPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = CyanContainerLight,
    onPrimaryContainer = Color(0xFF0F295C),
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
    outlineVariant = LabOutline,
)

private val BasaltColorScheme = darkColorScheme(
    primary = BasaltBrassPrimary,
    onPrimary = BasaltOnAccent,
    primaryContainer = BasaltBrassContainer,
    onPrimaryContainer = BasaltTextPrimary,
    secondary = BasaltSteelTealInfo,
    onSecondary = BasaltOnAccent,
    secondaryContainer = BasaltRaised,
    onSecondaryContainer = BasaltTextPrimary,
    tertiary = BasaltOk,
    onTertiary = BasaltOnAccent,
    tertiaryContainer = BasaltOkContainer,
    onTertiaryContainer = BasaltTextPrimary,
    error = BasaltError,
    onError = BasaltOnAccent,
    errorContainer = BasaltErrorContainer,
    onErrorContainer = BasaltTextPrimary,
    background = BasaltCanvas,
    onBackground = BasaltTextPrimary,
    surface = BasaltSurface,
    onSurface = BasaltTextPrimary,
    surfaceVariant = BasaltRaised,
    onSurfaceVariant = BasaltTextSecondary,
    surfaceContainerLowest = BasaltCanvas,
    surfaceContainerLow = BasaltSurface,
    surfaceContainer = BasaltSurface,
    surfaceContainerHigh = BasaltRaised,
    surfaceContainerHighest = BasaltRaised,
    outline = BasaltBorder,
    outlineVariant = BasaltBorder,
)

// Tokyo Storm UI corner radii: 6-8dp chips/inputs, 12-16dp cards/panels, 20dp modals/sheets
private val RigPulseShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

@Composable
fun RigPulseTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit,
) {
    val isBasalt = themeMode == ThemeMode.BASALT
    val isDark = when (themeMode) {
        ThemeMode.DARK, ThemeMode.BASALT -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = when {
        isBasalt -> BasaltColorScheme
        isDark -> DarkColorScheme
        else -> LightColorScheme
    }
    val telemetryColors = when {
        isBasalt -> BasaltTelemetryColors
        isDark -> DarkTelemetryColors
        else -> LightTelemetryColors
    }
    val typography = if (isBasalt) BasaltTypography else RigPulseTypography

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
            typography = typography,
            shapes = RigPulseShapes,
            content = content,
        )
    }
}
