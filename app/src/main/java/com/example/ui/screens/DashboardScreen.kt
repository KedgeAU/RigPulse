package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.AppPreferences
import com.example.model.ComputerHost
import com.example.model.CpuStats
import com.example.model.DevicePlatform
import com.example.model.GpuStats
import com.example.model.HistoryPoint
import com.example.model.HostConnectionStatus
import com.example.model.MemoryStats
import com.example.model.NetworkStats
import com.example.model.ProcessInfo
import com.example.model.RouteMode
import com.example.model.StorageVolume
import com.example.model.SystemTelemetrySnapshot
import com.example.model.TelemetryUiState
import com.example.ui.components.CircularArcGauge
import com.example.ui.components.DeviceArtworkThumbnail
import com.example.ui.components.LiveSparklineChart
import com.example.ui.components.MetricPill
import com.example.ui.components.SegmentedTelemetryBar
import com.example.ui.components.StatusLedBadge
import com.example.ui.components.TelemetryCard
import com.example.ui.components.resolveDeviceAccentColor
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.MonoMetricSmall
import com.example.ui.theme.StormAmberWarning
import com.example.ui.theme.StormBgDeep
import com.example.ui.theme.StormCoralError
import com.example.ui.theme.StormGreenHealthy
import com.example.ui.theme.StormTextBody
import com.example.ui.theme.StormTextMuted
import com.example.ui.theme.StormTextPrimary
import com.example.ui.theme.TelemetryColors
import com.example.util.TelemetryFormatters
import com.example.util.TempSeverity
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
    allHosts: List<ComputerHost>,
    activeHost: ComputerHost,
    hostStatuses: Map<String, HostConnectionStatus>,
    latestSnapshots: Map<String, SystemTelemetrySnapshot>,
    telemetryState: TelemetryUiState,
    history: List<HistoryPoint>,
    preferences: AppPreferences,
    isPollingPaused: Boolean,
    onSelectHost: (String) -> Unit,
    onTogglePause: () -> Unit,
    onRefreshNow: () -> Unit,
    onOpenAddComputer: () -> Unit,
    onEditComputer: (ComputerHost) -> Unit,
    onUpdateRouteMode: (hostId: String, routeMode: RouteMode) -> Unit,
    onShowMessage: (String) -> Unit,
    onOpenSetupGuide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var quickActionHostId by remember { mutableStateOf<String?>(null) }
    val quickActionHost = remember(quickActionHostId, allHosts) {
        quickActionHostId?.let { id -> allHosts.firstOrNull { it.id == id } }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val isWide = maxWidth >= 680.dp
        val fleetColumns = when {
            maxWidth >= 840.dp -> 3
            maxWidth >= 520.dp -> 2
            else -> 1
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1040.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "host_switcher") {
                HostSwitcherStrip(
                    hosts = allHosts,
                    activeHostId = activeHost.id,
                    onSelectHost = onSelectHost,
                    onAddComputer = onOpenAddComputer,
                )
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
                        onCardClick = { host -> quickActionHostId = host.id },
                    )
                }
            }

            when (telemetryState) {
                TelemetryUiState.Loading -> {
                    item(key = "loading_state") {
                        TelemetryCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.primary,
                                    strokeWidth = 3.dp,
                                )
                                Text(
                                    text = "Polling ${activeHost.name}...",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = activeHost.endpointLabel,
                                    style = MonoMetricSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                is TelemetryUiState.Error -> {
                    item(key = "error_state") {
                        RemoteUnreachableCard(
                            error = telemetryState,
                            onRetry = onRefreshNow,
                            onOpenSetupGuide = onOpenSetupGuide,
                            onSwitchToLocal = { onSelectHost(ComputerHost.LOCAL_HOST_ID) },
                        )
                    }
                }

                is TelemetryUiState.Live -> {
                    val snapshot = telemetryState.snapshot
                    item(key = "hero_banner") {
                        HeroSystemBanner(
                            host = activeHost,
                            snapshot = snapshot,
                            isPaused = isPollingPaused,
                            isStale = telemetryState.isStale,
                            lastError = telemetryState.lastError,
                            onTogglePause = onTogglePause,
                            onRefreshNow = onRefreshNow,
                        )
                    }

                    if (isWide) {
                        item(key = "cpu_mem_row") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                CpuTelemetryCard(
                                    cpu = snapshot.cpu,
                                    history = history,
                                    preferences = preferences,
                                    modifier = Modifier.weight(1f),
                                )
                                MemoryTelemetryCard(
                                    memory = snapshot.memory,
                                    history = history,
                                    preferences = preferences,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    } else {
                        item(key = "cpu_card") {
                            CpuTelemetryCard(
                                cpu = snapshot.cpu,
                                history = history,
                                preferences = preferences,
                            )
                        }
                        item(key = "mem_card") {
                            MemoryTelemetryCard(
                                memory = snapshot.memory,
                                history = history,
                                preferences = preferences,
                            )
                        }
                    }

                    if (snapshot.gpu != null) {
                        item(key = "gpu_card") {
                            GpuThermalCard(
                                gpu = snapshot.gpu,
                                isLocalDevice = activeHost.isLocal,
                                preferences = preferences,
                            )
                        }
                    }

                    if (snapshot.network != null) {
                        item(key = "network_card") {
                            NetworkIoCard(
                                network = snapshot.network,
                                history = history,
                            )
                        }
                    }

                    if (snapshot.storage.isNotEmpty()) {
                        item(key = "storage_card") {
                            StorageSummaryCard(volumes = snapshot.storage)
                        }
                    }

                    if (snapshot.topProcesses.isNotEmpty()) {
                        item(key = "processes_card") {
                            TopProcessesCard(processes = snapshot.topProcesses)
                        }
                    }
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (quickActionHost != null) {
        DeviceQuickActionsSheet(
            host = quickActionHost,
            status = hostStatuses[quickActionHost.id],
            onOpenTelemetry = {
                val id = quickActionHost.id
                quickActionHostId = null
                onSelectHost(id)
            },
            onEditHost = {
                val hostToEdit = quickActionHost
                quickActionHostId = null
                onEditComputer(hostToEdit)
            },
            onSelectRouteMode = { mode ->
                onUpdateRouteMode(quickActionHost.id, mode)
            },
            onShowMessage = onShowMessage,
            onDismiss = { quickActionHostId = null },
        )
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
            // Card Header: Artwork thumbnail, device name, OS tag, and online/offline status dot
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
                        text = if (host.isLocal) stringResource(R.string.local_device_title) else host.name,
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

            // 3 Crisp Tabular JetBrains Mono Metrics: FREE RAM | FREE CPU | TEMP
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
                    label = "TEMP",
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

@Composable
private fun HostSwitcherStrip(
    hosts: List<ComputerHost>,
    activeHostId: String,
    onSelectHost: (String) -> Unit,
    onAddComputer: () -> Unit,
) {
    val telemetryColors = LocalTelemetryColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        hosts.forEach { host ->
            val selected = host.id == activeHostId
            val hostAccent = platformAccentColor(
                host = host,
                colors = telemetryColors,
                fallback = MaterialTheme.colorScheme.primary,
            )
            FilterChip(
                selected = selected,
                onClick = { onSelectHost(host.id) },
                modifier = Modifier.testTag("host_chip_${host.id}"),
                label = {
                    Text(
                        text = if (host.isLocal) stringResource(R.string.local_device_title) else host.name,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = if (host.isLocal) Icons.Filled.Smartphone else Icons.Filled.Computer,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedLeadingIconColor = hostAccent,
                    iconColor = hostAccent,
                ),
            )
        }

        FilterChip(
            selected = false,
            onClick = onAddComputer,
            modifier = Modifier.testTag("connect_pc_chip"),
            label = { Text(stringResource(R.string.action_connect_pc)) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            },
        )
    }
}

@Composable
private fun HeroSystemBanner(
    host: ComputerHost,
    snapshot: SystemTelemetrySnapshot,
    isPaused: Boolean,
    isStale: Boolean,
    lastError: String?,
    onTogglePause: () -> Unit,
    onRefreshNow: () -> Unit,
) {
    val telemetryColors = LocalTelemetryColors.current
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_rig_console_banner_1798260257452)
    } else null

    val statusColor = when {
        isStale -> telemetryColors.warning
        isPaused -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> telemetryColors.healthy
    }
    val statusText = when {
        isStale -> "RECONNECTING"
        isPaused -> stringResource(R.string.status_paused)
        else -> stringResource(R.string.status_live)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, telemetryColors.cardBorder),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(152.dp),
        ) {
            AsyncImage(
                model = R.drawable.img_rig_console_banner_1798260257452,
                contentDescription = stringResource(R.string.banner_content_desc),
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )

            // High-contrast dark telemetry scrim for readable typography over banner artwork
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0.0f to telemetryColors.bannerScrim.copy(alpha = 0.94f),
                            0.62f to telemetryColors.bannerScrim.copy(alpha = 0.80f),
                            1.0f to telemetryColors.bannerScrim.copy(alpha = 0.45f),
                        ),
                    ),
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusLedBadge(
                            label = statusText,
                            color = statusColor,
                            pulsing = !isPaused && !isStale,
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = StormBgDeep.copy(alpha = 0.78f),
                            border = BorderStroke(1.dp, telemetryColors.cardBorder.copy(alpha = 0.85f)),
                        ) {
                            Text(
                                text = "${snapshot.latencyMs} ms",
                                style = MonoMetricSmall,
                                color = StormTextPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onRefreshNow,
                            modifier = Modifier.testTag("refresh_telemetry_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = stringResource(R.string.action_refresh_now),
                                tint = StormTextPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(
                            onClick = onTogglePause,
                            modifier = Modifier.testTag("toggle_pause_button"),
                        ) {
                            Icon(
                                imageVector = if (isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                contentDescription = stringResource(
                                    if (isPaused) R.string.action_resume_polling else R.string.action_pause_polling,
                                ),
                                tint = StormTextPrimary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = snapshot.specs.hostname.ifBlank { host.name },
                        style = MaterialTheme.typography.headlineMedium,
                        color = StormTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildString {
                            append(snapshot.specs.osName)
                            if (snapshot.specs.architecture.isNotBlank()) {
                                append("  •  ")
                                append(snapshot.specs.architecture)
                            }
                            if (snapshot.specs.uptimeSeconds > 0L) {
                                append("  •  Up ")
                                append(TelemetryFormatters.formatUptime(snapshot.specs.uptimeSeconds))
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = StormTextBody,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isStale && !lastError.isNullOrBlank()) {
                        Text(
                            text = "Retrying: $lastError",
                            style = MaterialTheme.typography.labelSmall,
                            color = telemetryColors.warning,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CpuTelemetryCard(
    cpu: CpuStats,
    history: List<HistoryPoint>,
    preferences: AppPreferences,
    modifier: Modifier = Modifier,
) {
    val colors = LocalTelemetryColors.current
    var coresExpanded by rememberSaveable { mutableStateOf(false) }

    val isLoadAlert = cpu.usagePercent >= preferences.cpuAlertThreshold
    val isTempAlert = (cpu.temperatureC ?: 0f) >= preferences.tempAlertThresholdC
    val accent = when {
        isTempAlert || cpu.usagePercent >= 95f -> colors.critical
        isLoadAlert -> colors.warning
        else -> colors.cpu
    }

    TelemetryCard(
        modifier = modifier,
        borderColor = if (isLoadAlert || isTempAlert) accent.copy(alpha = 0.65f) else colors.cardBorder,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionCardHeader(
                icon = Icons.Filled.DeveloperBoard,
                title = stringResource(R.string.section_cpu),
                subtitle = cpu.modelName,
                accentColor = accent,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularArcGauge(
                    percent = cpu.usagePercent,
                    label = "CPU",
                    accentColor = accent,
                    size = 112.dp,
                    subLabel = cpu.temperatureC?.let { preferences.tempUnit.format(it) },
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MetricPill(
                            label = "Cores",
                            value = if (cpu.physicalCores != cpu.logicalCores) {
                                "${cpu.physicalCores}C / ${cpu.logicalCores}T"
                            } else {
                                "${cpu.logicalCores} Cores"
                            },
                            accentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        MetricPill(
                            label = "Clock",
                            value = TelemetryFormatters.formatFrequency(cpu.currentClockMhz ?: cpu.maxClockMhz),
                            accentColor = accent,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MetricPill(
                            label = "Temp",
                            value = preferences.tempUnit.format(cpu.temperatureC),
                            accentColor = if (isTempAlert) colors.critical else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        MetricPill(
                            label = if (cpu.powerWatts != null) "Power" else "Max Clock",
                            value = cpu.powerWatts?.let { String.format(Locale.US, "%.1f W", it) }
                                ?: TelemetryFormatters.formatFrequency(cpu.maxClockMhz),
                            accentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            if (history.size >= 2) {
                LiveSparklineChart(
                    values = history.map { it.cpuPercent },
                    lineColor = accent,
                    maxValue = 100f,
                    modifier = Modifier.height(54.dp),
                    chartDescription = "CPU utilization sparkline over recent samples",
                )
            }

            if (cpu.perCoreUsage.isNotEmpty()) {
                TextButton(
                    onClick = { coresExpanded = !coresExpanded },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("toggle_per_core_button"),
                ) {
                    Text(
                        text = "${stringResource(R.string.per_core_loads)} (${cpu.perCoreUsage.size})",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = if (coresExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }

                AnimatedVisibility(visible = coresExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        cpu.perCoreUsage.chunked(2).forEachIndexed { rowIdx, pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                pair.forEachIndexed { colIdx, corePct ->
                                    val coreIndex = rowIdx * 2 + colIdx
                                    val coreColor = when {
                                        corePct >= preferences.cpuAlertThreshold -> colors.warning
                                        else -> accent
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = "C$coreIndex",
                                                style = MonoMetricSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Text(
                                                text = "${corePct.roundToInt()}%",
                                                style = MonoMetricSmall,
                                                color = coreColor,
                                            )
                                        }
                                        SegmentedTelemetryBar(
                                            percent = corePct,
                                            accentColor = coreColor,
                                            segments = 10,
                                            barHeight = 6.dp,
                                        )
                                    }
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MemoryTelemetryCard(
    memory: MemoryStats,
    history: List<HistoryPoint>,
    preferences: AppPreferences,
    modifier: Modifier = Modifier,
) {
    val colors = LocalTelemetryColors.current
    val isAlert = memory.usagePercent >= preferences.ramAlertThreshold
    val accent = when {
        memory.usagePercent >= 95f -> colors.critical
        isAlert -> colors.warning
        else -> colors.memory
    }

    TelemetryCard(
        modifier = modifier,
        borderColor = if (isAlert) accent.copy(alpha = 0.65f) else colors.cardBorder,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionCardHeader(
                icon = Icons.Filled.Memory,
                title = stringResource(R.string.section_memory),
                subtitle = "${TelemetryFormatters.formatBytes(memory.usedBytes)} used of ${TelemetryFormatters.formatBytes(memory.totalBytes)}",
                accentColor = accent,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularArcGauge(
                    percent = memory.usagePercent,
                    label = "RAM",
                    accentColor = accent,
                    size = 112.dp,
                    subLabel = TelemetryFormatters.formatBytes(memory.usedBytes),
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MetricPill(
                        label = "Available",
                        value = TelemetryFormatters.formatBytes(memory.availableBytes),
                        accentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    MetricPill(
                        label = "Installed Total",
                        value = TelemetryFormatters.formatBytes(memory.totalBytes),
                        accentColor = accent,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            SegmentedTelemetryBar(
                percent = memory.usagePercent,
                accentColor = accent,
                segments = 24,
                barHeight = 8.dp,
            )

            if (memory.swapTotalBytes > 0L) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Swap / Pagefile",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "${TelemetryFormatters.formatBytes(memory.swapUsedBytes)} / ${TelemetryFormatters.formatBytes(memory.swapTotalBytes)}",
                        style = MonoMetricSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            if (history.size >= 2) {
                LiveSparklineChart(
                    values = history.map { it.ramPercent },
                    lineColor = accent,
                    maxValue = 100f,
                    modifier = Modifier.height(48.dp),
                    chartDescription = "Memory usage sparkline over recent samples",
                )
            }
        }
    }
}

@Composable
private fun GpuThermalCard(
    gpu: GpuStats,
    isLocalDevice: Boolean,
    preferences: AppPreferences,
) {
    val colors = LocalTelemetryColors.current
    val isHot = (gpu.temperatureC ?: 0f) >= preferences.tempAlertThresholdC
    val accent = if (isHot) colors.critical else colors.gpu

    TelemetryCard(
        borderColor = if (isHot) accent.copy(alpha = 0.65f) else colors.cardBorder,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionCardHeader(
                icon = if (isLocalDevice) Icons.Filled.Thermostat else Icons.Filled.Speed,
                title = stringResource(R.string.section_gpu),
                subtitle = gpu.name,
                accentColor = accent,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MetricPill(
                    label = if (isLocalDevice) "Thermal Index" else "GPU Load",
                    value = gpu.usagePercent?.let { "${it.roundToInt()}%" } ?: "--",
                    accentColor = accent,
                    modifier = Modifier.weight(1f),
                )
                MetricPill(
                    label = "Temperature",
                    value = preferences.tempUnit.format(gpu.temperatureC),
                    accentColor = if (isHot) colors.critical else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                MetricPill(
                    label = if (gpu.powerWatts != null) "Power" else if (gpu.fanRpm != null) "Fan" else "Clock",
                    value = when {
                        gpu.powerWatts != null -> String.format(Locale.US, "%.1f W", gpu.powerWatts)
                        gpu.fanRpm != null -> "${gpu.fanRpm} RPM"
                        gpu.coreClockMhz != null -> TelemetryFormatters.formatFrequency(gpu.coreClockMhz)
                        else -> "--"
                    },
                    accentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }

            val vramPct = gpu.vramUsagePercent
            if (vramPct != null && gpu.vramUsedBytes != null && gpu.vramTotalBytes != null) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Dedicated VRAM",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "${TelemetryFormatters.formatBytes(gpu.vramUsedBytes)} / ${TelemetryFormatters.formatBytes(gpu.vramTotalBytes)}",
                            style = MonoMetricSmall,
                            color = accent,
                        )
                    }
                    SegmentedTelemetryBar(
                        percent = vramPct,
                        accentColor = accent,
                        segments = 20,
                        barHeight = 8.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun NetworkIoCard(
    network: NetworkStats,
    history: List<HistoryPoint>,
) {
    val colors = LocalTelemetryColors.current
    val rxSeries = history.map { it.netRxKbps }
    val txSeries = history.map { it.netTxKbps }
    val maxKbps = max(
        (rxSeries.maxOrNull() ?: 0f),
        (txSeries.maxOrNull() ?: 0f),
    ).coerceAtLeast(16f) * 1.15f

    TelemetryCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionCardHeader(
                icon = Icons.Filled.NetworkCheck,
                title = stringResource(R.string.section_network),
                subtitle = "${network.interfaceName}${if (network.ipAddress.isNotBlank()) "  •  ${network.ipAddress}" else ""}",
                accentColor = colors.networkRx,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MetricPill(
                    label = "Download (RX)",
                    value = TelemetryFormatters.formatThroughput(network.rxBytesPerSec),
                    accentColor = colors.networkRx,
                    modifier = Modifier.weight(1f),
                )
                MetricPill(
                    label = "Upload (TX)",
                    value = TelemetryFormatters.formatThroughput(network.txBytesPerSec),
                    accentColor = colors.networkTx,
                    modifier = Modifier.weight(1f),
                )
            }

            if (history.size >= 2) {
                LiveSparklineChart(
                    values = rxSeries,
                    lineColor = colors.networkRx,
                    secondaryValues = txSeries,
                    secondaryColor = colors.networkTx,
                    maxValue = maxKbps,
                    modifier = Modifier.height(48.dp),
                    chartDescription = "Network download and upload rate sparkline",
                )
            }
        }
    }
}

@Composable
private fun StorageSummaryCard(volumes: List<StorageVolume>) {
    val colors = LocalTelemetryColors.current
    TelemetryCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionCardHeader(
                icon = Icons.Filled.Storage,
                title = stringResource(R.string.section_storage),
                subtitle = "${volumes.size} mounted volume${if (volumes.size == 1) "" else "s"}",
                accentColor = MaterialTheme.colorScheme.primary,
            )

            volumes.forEachIndexed { idx, vol ->
                val volColor = when {
                    vol.usagePercent >= 92f -> colors.critical
                    vol.usagePercent >= 80f -> colors.warning
                    else -> MaterialTheme.colorScheme.primary
                }
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${vol.name} (${vol.mountPoint})",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${TelemetryFormatters.formatBytes(vol.usedBytes)} / ${TelemetryFormatters.formatBytes(vol.totalBytes)}",
                            style = MonoMetricSmall,
                            color = volColor,
                        )
                    }
                    SegmentedTelemetryBar(
                        percent = vol.usagePercent,
                        accentColor = volColor,
                        segments = 20,
                        barHeight = 6.dp,
                    )
                }
                if (idx < volumes.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
            }
        }
    }
}

@Composable
private fun TopProcessesCard(processes: List<ProcessInfo>) {
    val colors = LocalTelemetryColors.current
    TelemetryCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionCardHeader(
                icon = Icons.Filled.Terminal,
                title = stringResource(R.string.section_processes),
                subtitle = "Sorted by CPU activity",
                accentColor = MaterialTheme.colorScheme.primary,
            )

            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "PROCESS",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedText,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "CPU",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedText,
                    modifier = Modifier.width(64.dp),
                )
                Text(
                    text = "RAM",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedText,
                    modifier = Modifier.width(60.dp),
                )
            }
            HorizontalDivider(color = colors.cardBorder)

            processes.forEach { proc ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = proc.name,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "PID ${proc.pid}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedText,
                        )
                    }
                    Text(
                        text = String.format(Locale.US, "%.1f%%", proc.cpuPercent),
                        style = MonoMetricSmall,
                        color = colors.cpu,
                        modifier = Modifier.width(64.dp),
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f%%", proc.memoryPercent),
                        style = MonoMetricSmall,
                        color = colors.memory,
                        modifier = Modifier.width(60.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun RemoteUnreachableCard(
    error: TelemetryUiState.Error,
    onRetry: () -> Unit,
    onOpenSetupGuide: () -> Unit,
    onSwitchToLocal: () -> Unit,
) {
    val colors = LocalTelemetryColors.current
    TelemetryCard(borderColor = colors.critical.copy(alpha = 0.55f)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.WarningAmber,
                    contentDescription = null,
                    tint = colors.critical,
                    modifier = Modifier.size(28.dp),
                )
                Column {
                    Text(
                        text = stringResource(R.string.remote_unreachable_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = error.host.name,
                        style = MonoMetricSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, colors.critical.copy(alpha = 0.45f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = error.message,
                        style = MonoMetricSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    if (error.details.isNotBlank()) {
                        Text(
                            text = error.details,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f),
                        )
                    }
                }
            }

            Text(
                text = stringResource(R.string.remote_unreachable_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(
                    onClick = onRetry,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("retry_remote_button"),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_retry))
                }
                OutlinedButton(
                    onClick = onOpenSetupGuide,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("open_setup_from_error_button"),
                ) {
                    Text(stringResource(R.string.action_setup_guide))
                }
            }

            TextButton(
                onClick = onSwitchToLocal,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("switch_to_local_button"),
            ) {
                Text("Switch back to This Device (Local)")
            }
        }
    }
}

internal fun platformAccentColor(
    host: ComputerHost,
    colors: TelemetryColors,
    fallback: Color,
): Color {
    if (host.isLocal) return colors.androidAccent
    return when (host.resolvedPlatform) {
        com.example.model.DevicePlatform.MACOS -> colors.macAccent
        com.example.model.DevicePlatform.WINDOWS -> colors.windowsAccent
        com.example.model.DevicePlatform.ANDROID -> colors.androidAccent
        com.example.model.DevicePlatform.LINUX -> colors.info
        com.example.model.DevicePlatform.UNKNOWN -> fallback
    }
}

@Composable
internal fun SectionCardHeader(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = accentColor.copy(alpha = 0.14f),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier
                    .padding(8.dp)
                    .size(20.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
