package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.LaptopMac
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ComputerHost
import com.example.model.DevicePlatform
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.StormAccentPrimary
import com.example.ui.theme.StormCyan
import com.example.ui.theme.StormGreenHealthy
import com.example.ui.theme.StormPurpleMac
import com.example.ui.theme.StormWindowsGrey

/**
 * Pure mapper from a [ComputerHost] to its bundled device artwork drawable resource,
 * or null when a minimalist vector icon fallback should be displayed.
 */
@DrawableRes
fun resolveDeviceArtworkRes(host: ComputerHost): Int? {
    val platform = host.resolvedPlatform
    val hints = "${host.name} ${host.lastKnownOs}".lowercase()
    return when {
        host.isLocal || platform == DevicePlatform.ANDROID || hints.contains("pixel") || hints.contains("android") ->
            R.drawable.device_pixel
        platform == DevicePlatform.MACOS || hints.contains("mac") || hints.contains("darwin") ->
            R.drawable.device_macmini
        platform == DevicePlatform.WINDOWS || hints.contains("surface") || hints.contains("windows") ->
            R.drawable.device_surface
        else -> null
    }
}

fun resolveDeviceFallbackIcon(platform: DevicePlatform): ImageVector = when (platform) {
    DevicePlatform.MACOS -> Icons.Filled.LaptopMac
    DevicePlatform.WINDOWS -> Icons.Filled.DesktopWindows
    DevicePlatform.ANDROID -> Icons.Filled.Smartphone
    DevicePlatform.LINUX -> Icons.Filled.Computer
    DevicePlatform.UNKNOWN -> Icons.Filled.Computer
}

fun resolveDeviceAccentColor(platform: DevicePlatform): Color = when (platform) {
    DevicePlatform.MACOS -> StormPurpleMac
    DevicePlatform.WINDOWS -> StormWindowsGrey
    DevicePlatform.ANDROID -> StormGreenHealthy
    DevicePlatform.LINUX -> StormCyan
    DevicePlatform.UNKNOWN -> StormAccentPrimary
}

@Composable
fun DeviceArtworkThumbnail(
    host: ComputerHost,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    cornerRadius: Dp = 12.dp,
) {
    val telemetryColors = LocalTelemetryColors.current
    val artworkRes = resolveDeviceArtworkRes(host)
    val platform = host.resolvedPlatform
    val accent = resolveDeviceAccentColor(platform)
    val shape = RoundedCornerShape(cornerRadius)

    Surface(
        modifier = modifier.size(size),
        shape = shape,
        color = if (artworkRes != null) telemetryColors.navSurface else accent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, telemetryColors.cardBorder),
    ) {
        if (artworkRes != null) {
            Image(
                painter = painterResource(id = artworkRes),
                contentDescription = "${host.name} device artwork",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape),
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = resolveDeviceFallbackIcon(platform),
                    contentDescription = platform.displayName,
                    tint = accent,
                    modifier = Modifier
                        .padding(8.dp)
                        .size(size * 0.5f),
                )
            }
        }
    }
}
