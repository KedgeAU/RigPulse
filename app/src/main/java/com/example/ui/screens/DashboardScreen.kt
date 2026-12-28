package com.example.ui.screens

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppPreferences
import com.example.model.ComputerHost
import com.example.model.DevicePlatform
import com.example.model.HostConnectionStatus
import com.example.model.SystemTelemetrySnapshot
import com.example.ui.components.DeviceArtworkThumbnail
import com.example.ui.components.resolveDeviceAccentColor
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.StormAmberWarning
import com.example.ui.theme.StormCoralError
import com.example.ui.theme.StormGreenHealthy
import com.example.ui.theme.StormTextMuted
import com.example.util.TelemetryFormatters
import com.example.util.TempSeverity

/**
 * Overview tab: strictly the quick-glance comparison cards for all devices.
 * Tapping any device selects it and navigates to Connections for live stats and actions.
 */
@Composable
fun DashboardScreen(
    allHosts: List<ComputerHost>,
    activeHost: ComputerHost,
    hostStatuses: Map<String, HostConnectionStatus>,
    latestSnapshots: Map<String, SystemTelemetrySnapshot>,
    preferences: AppPreferences,
    onRefreshAll: () -> Unit,
    onSelectDevice: (String) -> Unit,
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val fleetColumns = when {
            maxWidth >= 840.dp -> 3
            maxWidth >= 520.dp -> 2
            else -> 1
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1040.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "overview_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.nav_dashboard),
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        Text(
                            text = stringResource(R.string.overview_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = onRefreshAll,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
                            .testTag("overview_refresh_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.action_refresh_now),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            if (allHosts.isNotEmpty()) {
                item(key = "fleet_quick_glance_grid") {
                    FleetQuickGlanceGrid(
                        hosts = allHosts,
                        activeHostId = activeHost.id,
                        hostStatuses = hostStatuses,
                        latestSnapshots = latestSnapshots,
                        preferences = preferences,
                        columns = fleetColumns,
                        onCardClick = { host -> onSelectDevice(host.id) },
                    )
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun FleetQuickGlanceGrid(
    hosts: List<ComputerHost>,
    activeHostId: String,
    hostStatuses: Map<String, HostConnectionStatus>,
    latestSnapshots: Map<String, SystemTelemetrySnapshot>,
    preferences: AppPreferences,
    columns: Int,
    onCardClick: (ComputerHost) -> Unit,
) {
    val rows = remember(hosts, columns) { hosts.chunked(columns) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("fleet_comparison_grid"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        rows.forEach { rowHosts ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                rowHosts.forEach { host ->
                    DeviceComparisonCard(
                        host = host,
                        isSelected = host.id == activeHostId,
                        status = hostStatuses[host.id],
                        snapshot = latestSnapshots[host.id],
                        preferences = preferences,
                        onClick = { onCardClick(host) },
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat(columns - rowHosts.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun DeviceComparisonCard(
    host: ComputerHost,
    isSelected: Boolean,
    status: HostConnectionStatus?,
    snapshot: SystemTelemetrySnapshot?,
    preferences: AppPreferences,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val telemetryColors = LocalTelemetryColors.current
    val platform = host.resolvedPlatform
    val osTag = when {
        platform != DevicePlatform.UNKNOWN -> platform.displayName
        snapshot?.specs?.osName?.isNotBlank() == true -> snapshot.specs.osName.substringBefore(" ")
        else -> "Host"
    }
    val platformAccent = resolveDeviceAccentColor(platform)

    val isOnline = if (host.isLocal) true else (status?.isOnline == true || snapshot != null)
    val statusDotColor = if (isOnline) StormGreenHealthy else StormCoralError
    val statusText = when {
        host.isLocal -> "Local"
        isOnline -> "Online"
        else -> "Offline"
    }

    val freeRamText = TelemetryFormatters.formatFreeRam(snapshot?.memory?.availableBytes)
    val freeCpuText = TelemetryFormatters.formatFreeCpuPercent(snapshot?.cpu?.usagePercent)
    val resolvedTemp = TelemetryFormatters.resolveTemperature(
        cpuTempC = snapshot?.cpuTempC ?: snapshot?.cpu?.temperatureC,
        batteryTempC = snapshot?.batteryTempC,
        tempUnit = preferences.tempUnit,
    )
    val tempColor = when (resolvedTemp.severity) {
        TempSeverity.HEALTHY -> StormGreenHealthy
        TempSeverity.WARNING -> StormAmberWarning
        TempSeverity.CRITICAL -> StormCoralError
        TempSeverity.NONE -> StormTextMuted
    }

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .testTag("comparison_card_${host.id}")
            .semantics {
                contentDescription = "${host.name}, $osTag, $statusText. Free RAM $freeRamText, Free CPU $freeCpuText, Temp ${resolvedTemp.formatted}"
            },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else telemetryColors.cardBorder,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DeviceArtworkThumbnail(
                    host = host,
                    size = 44.dp,
                    cornerRadius = 12.dp,
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = if (host.isLocal) localDeviceDisplayName() else host.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = platformAccent.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, platformAccent.copy(alpha = 0.35f)),
                        ) {
                            Text(
                                text = osTag,
                                style = MaterialTheme.typography.labelSmall,
                                color = platformAccent,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                maxLines = 1,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(statusDotColor, CircleShape),
                            )
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusDotColor,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = telemetryColors.cardBorder)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ComparisonMetricCell(
                    value = freeRamText,
                    label = "FREE RAM",
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                ComparisonMetricCell(
                    value = freeCpuText,
                    label = "FREE CPU",
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                ComparisonMetricCell(
                    value = resolvedTemp.formatted,
                    label = resolvedTemp.label,
                    valueColor = tempColor,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ComparisonMetricCell(
    value: String,
    label: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = value,
            style = MonoMetricMedium,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

internal fun localDeviceDisplayName(): String {
    val model = Build.MODEL?.trim().orEmpty()
    return if (model.isNotBlank() && !model.equals("unknown", ignoreCase = true)) {
        model
    } else {
        "Pixel 10 Pro"
    }
}
