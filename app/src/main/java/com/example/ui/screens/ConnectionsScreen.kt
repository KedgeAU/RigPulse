package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.LaptopMac
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.telemetry.HostRouteResolver
import com.example.model.ActiveRoute
import com.example.model.AppPreferences
import com.example.model.ComputerHost
import com.example.model.DevicePlatform
import com.example.model.HistoryPoint
import com.example.model.HostConnectionStatus
import com.example.model.RouteMode
import com.example.model.TelemetryUiState
import com.example.ui.components.DeviceArtworkThumbnail
import com.example.ui.components.TelemetryCard
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricSmall
import com.example.ui.theme.StormAccentPrimary
import com.example.ui.theme.StormBorderSubtle
import com.example.ui.theme.StormCoralError
import com.example.ui.theme.StormCyan
import com.example.ui.theme.StormGreenHealthy
import com.example.ui.theme.StormPurpleMac
import com.example.ui.theme.StormTextBody
import com.example.ui.theme.StormWindowsGrey
import com.example.util.QuickActionUriBuilder

@Composable
fun ConnectionsScreen(
    allHosts: List<ComputerHost>,
    activeHost: ComputerHost,
    hostStatuses: Map<String, HostConnectionStatus>,
    telemetryState: TelemetryUiState,
    history: List<HistoryPoint>,
    preferences: AppPreferences,
    isProbing: Boolean,
    isPollingPaused: Boolean,
    onSelectHost: (String) -> Unit,
    onRefreshStatuses: () -> Unit,
    onRefreshTelemetry: () -> Unit,
    onTogglePause: () -> Unit,
    onAddComputer: () -> Unit,
    onEditComputer: (ComputerHost) -> Unit,
    onDeleteComputer: (String) -> Unit,
    onOpenSetupGuide: () -> Unit,
    onUpdateRouteMode: (hostId: String, routeMode: RouteMode) -> Unit,
    onShowMessage: (String) -> Unit,
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier,
) {
    var quickActionHostId by remember { mutableStateOf<String?>(null) }
    val quickActionHost = remember(quickActionHostId, allHosts) {
        quickActionHostId?.let { id -> allHosts.firstOrNull { it.id == id } }
    }
    var pendingDeleteHost by remember { mutableStateOf<ComputerHost?>(null) }
    val remoteHosts = remember(allHosts) { allHosts.filter { !it.isLocal } }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val columnCount = when {
            maxWidth >= 840.dp -> 4
            maxWidth >= 600.dp -> 3
            else -> 2
        }
        val isWide = maxWidth >= 680.dp
        val hostRows = remember(allHosts, columnCount) { allHosts.chunked(columnCount) }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1040.dp)
                .testTag("connections_grid"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "connections_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.connections_title),
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        Text(
                            text = stringResource(R.string.connections_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onOpenSetupGuide,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
                                .testTag("connections_setup_guide_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Code,
                                contentDescription = stringResource(R.string.action_setup_guide),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = {
                                onRefreshStatuses()
                                onRefreshTelemetry()
                            },
                            enabled = !isProbing,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
                                .testTag("refresh_connections_button"),
                        ) {
                            if (isProbing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = stringResource(R.string.action_refresh_now),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        Button(
                            onClick = onAddComputer,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
                                .testTag("connections_add_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.action_add_short))
                        }
                    }
                }
            }

            // Selectable device grid at top
            item(key = "connections_device_grid") {
                val showTrailingAddCard = columnCount == 2 && allHosts.size % 2 == 1
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    hostRows.forEachIndexed { rowIndex, rowHosts ->
                        val isLastRow = rowIndex == hostRows.lastIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            rowHosts.forEach { host ->
                                val isSelected = host.id == activeHost.id
                                ConnectionDeviceCard(
                                    host = host,
                                    isSelected = isSelected,
                                    status = hostStatuses[host.id],
                                    onClick = {
                                        if (isSelected) {
                                            quickActionHostId = host.id
                                        } else {
                                            onSelectHost(host.id)
                                        }
                                    },
                                    onOpenActions = { quickActionHostId = host.id },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            val emptySlots = columnCount - rowHosts.size
                            if (isLastRow && showTrailingAddCard && emptySlots == 1) {
                                AddDeviceDashedCard(
                                    onClick = onAddComputer,
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                repeat(emptySlots) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            if (remoteHosts.isEmpty()) {
                item(key = "connections_empty_remote") {
                    TelemetryCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lan,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp),
                            )
                            Text(
                                text = stringResource(R.string.connections_empty_title),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = stringResource(R.string.connections_empty_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Button(
                                    onClick = onAddComputer,
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 44.dp)
                                        .testTag("connections_empty_add_button"),
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.action_add_computer))
                                }
                                OutlinedButton(
                                    onClick = onOpenSetupGuide,
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 44.dp)
                                        .testTag("connections_empty_setup_button"),
                                ) {
                                    Text(stringResource(R.string.action_setup_guide))
                                }
                            }
                        }
                    }
                }
            }

            // Selected device live status banner & detailed telemetry directly below
            when (telemetryState) {
                TelemetryUiState.Loading -> {
                    item(key = "selected_loading_state") {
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
                    item(key = "selected_error_state") {
                        RemoteUnreachableCard(
                            error = telemetryState,
                            onRetry = onRefreshTelemetry,
                            onOpenSetupGuide = onOpenSetupGuide,
                            onSwitchToLocal = { onSelectHost(ComputerHost.LOCAL_HOST_ID) },
                        )
                    }
                }

                is TelemetryUiState.Live -> {
                    val snapshot = telemetryState.snapshot
                    item(key = "selected_hero_banner") {
                        HeroSystemBanner(
                            host = activeHost,
                            snapshot = snapshot,
                            isPaused = isPollingPaused,
                            isStale = telemetryState.isStale,
                            lastError = telemetryState.lastError,
                            onTogglePause = onTogglePause,
                            onRefreshNow = onRefreshTelemetry,
                            onOpenQuickActions = { quickActionHostId = activeHost.id },
                        )
                    }

                    if (isWide) {
                        item(key = "selected_cpu_mem_row") {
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
                        item(key = "selected_cpu_card") {
                            CpuTelemetryCard(
                                cpu = snapshot.cpu,
                                history = history,
                                preferences = preferences,
                            )
                        }
                        item(key = "selected_mem_card") {
                            MemoryTelemetryCard(
                                memory = snapshot.memory,
                                history = history,
                                preferences = preferences,
                            )
                        }
                    }

                    if (snapshot.gpu != null) {
                        item(key = "selected_gpu_card") {
                            GpuThermalCard(
                                gpu = snapshot.gpu,
                                isLocalDevice = activeHost.isLocal,
                                preferences = preferences,
                            )
                        }
                    }

                    if (snapshot.network != null) {
                        item(key = "selected_network_card") {
                            NetworkIoCard(
                                network = snapshot.network,
                                history = history,
                            )
                        }
                    }

                    if (snapshot.storage.isNotEmpty()) {
                        item(key = "selected_storage_card") {
                            StorageSummaryCard(volumes = snapshot.storage)
                        }
                    }

                    if (snapshot.topProcesses.isNotEmpty()) {
                        item(key = "selected_processes_card") {
                            TopProcessesCard(processes = snapshot.topProcesses)
                        }
                    }
                }
            }

            item(key = "connections_bottom_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (quickActionHost != null) {
        DeviceQuickActionsSheet(
            host = quickActionHost,
            status = hostStatuses[quickActionHost.id],
            onEditHost = {
                val hostToEdit = quickActionHost
                quickActionHostId = null
                onEditComputer(hostToEdit)
            },
            onDeleteHost = {
                val hostToDelete = quickActionHost
                quickActionHostId = null
                pendingDeleteHost = hostToDelete
            },
            onSelectRouteMode = { mode ->
                onUpdateRouteMode(quickActionHost.id, mode)
            },
            onShowMessage = onShowMessage,
            onDismiss = { quickActionHostId = null },
        )
    }

    pendingDeleteHost?.let { host ->
        AlertDialog(
            onDismissRequest = { pendingDeleteHost = null },
            title = { Text("Remove ${host.name}?") },
            text = { Text("This deletes the saved connection and its local telemetry sparkline cache.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteComputer(host.id)
                        pendingDeleteHost = null
                    },
                    modifier = Modifier.testTag("confirm_delete_host_button"),
                ) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteHost = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

internal fun resolveDisplayedRoute(
    host: ComputerHost,
    status: HostConnectionStatus?,
): ActiveRoute {
    if (host.isLocal) return ActiveRoute.LOCAL_DEVICE
    val address = status?.resolvedHost?.takeIf { it.isNotBlank() } ?: host.primaryDisplayHost
    if (HostRouteResolver.isTailscaleAddress(address)) return ActiveRoute.TAILSCALE
    status?.activeRoute?.let { return it }
    return when {
        host.routeMode == RouteMode.TAILSCALE_ONLY -> ActiveRoute.TAILSCALE
        host.effectiveLocalHost.isNotBlank() -> HostRouteResolver.classifyRoute(host.effectiveLocalHost, ActiveRoute.LAN)
        host.effectiveTailscaleHost.isNotBlank() -> ActiveRoute.TAILSCALE
        else -> HostRouteResolver.classifyRoute(host.host, ActiveRoute.LAN)
    }
}

@Composable
private fun ConnectionDeviceCard(
    host: ComputerHost,
    isSelected: Boolean,
    status: HostConnectionStatus?,
    onClick: () -> Unit,
    onOpenActions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val telemetryColors = LocalTelemetryColors.current
    val platform = host.resolvedPlatform

    val isOnline = if (host.isLocal) true else (status?.isOnline == true)
    val activeRoute = resolveDisplayedRoute(host, status)
    val displayAddress = status?.resolvedHost?.takeIf { it.isNotBlank() } ?: host.primaryDisplayHost
    val statusColor = if (isOnline) telemetryColors.healthy else telemetryColors.critical
    val statusLabel = when {
        host.isLocal -> "Local"
        isOnline -> "Online"
        else -> "Offline"
    }

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 136.dp)
            .testTag("connection_card_${host.id}")
            .semantics {
                contentDescription = "${host.name}, $statusLabel via ${activeRoute.label}"
            },
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DeviceArtworkThumbnail(
                    host = host,
                    size = 40.dp,
                    cornerRadius = 10.dp,
                )
                RoutePill(activeRoute = activeRoute)
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (host.isLocal) localDeviceDisplayName() else host.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = displayAddress,
                    style = MonoMetricSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(statusColor, CircleShape),
                    )
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = statusColor,
                    )
                }
                IconButton(
                    onClick = onOpenActions,
                    modifier = Modifier
                        .size(28.dp)
                        .testTag("connection_actions_${host.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "Quick Actions for ${host.name}",
                        tint = telemetryColors.mutedText,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AddDeviceDashedCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 136.dp)
            .drawBehind {
                val strokeWidth = 1.dp.toPx()
                val dashLength = 6.dp.toPx()
                val gapLength = 4.dp.toPx()
                drawRoundRect(
                    color = StormBorderSubtle,
                    cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
                    style = Stroke(
                        width = strokeWidth,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashLength, gapLength), 0f),
                    ),
                )
            }
            .testTag("connections_add_device_dashed_card"),
        shape = shape,
        color = Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = null,
                tint = StormTextBody,
                modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Add Device",
                style = MaterialTheme.typography.titleSmall,
                color = StormTextBody,
                maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceQuickActionsSheet(
    host: ComputerHost,
    status: HostConnectionStatus?,
    onEditHost: () -> Unit,
    onDeleteHost: () -> Unit,
    onSelectRouteMode: (RouteMode) -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val telemetryColors = LocalTelemetryColors.current
    val context = LocalContext.current

    val isOnline = if (host.isLocal) true else (status?.isOnline == true)
    val activeRoute = resolveDisplayedRoute(host, status)
    val resolvedAddress = status?.resolvedHost?.takeIf { it.isNotBlank() } ?: host.primaryDisplayHost
    val statusColor = if (isOnline) telemetryColors.healthy else telemetryColors.critical
    val statusLabel = when {
        host.isLocal -> "Local"
        isOnline -> "Online"
        else -> "Offline"
    }

    val sshUri = if (!host.isLocal) {
        QuickActionUriBuilder.buildSshUri(
            host = resolvedAddress,
            user = host.sshUser,
            port = host.sshPort,
        )
    } else null

    val webAppUri = QuickActionUriBuilder.buildWebAppUri(host.webAppUrl)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Device header + live route
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DeviceArtworkThumbnail(
                    host = host,
                    size = 48.dp,
                    cornerRadius = 12.dp,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = if (host.isLocal) stringResource(R.string.local_device_title) else host.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(statusColor, CircleShape),
                            )
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = statusColor,
                            )
                        }
                        RoutePill(activeRoute = activeRoute)
                    }
                    Text(
                        text = resolvedAddress,
                        style = MonoMetricSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!host.isLocal) {
                    IconButton(
                        onClick = onEditHost,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
                            .testTag("quick_actions_edit_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = stringResource(R.string.action_edit),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = telemetryColors.cardBorder)

            // Quick Action Rows
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!host.isLocal) {
                    QuickActionRow(
                        icon = Icons.Filled.Terminal,
                        accentColor = StormCyan,
                        title = stringResource(R.string.quick_action_ssh),
                        subtitle = sshUri ?: "Configure a host address first",
                        enabled = sshUri != null,
                        testTag = "quick_action_ssh",
                        onClick = {
                            sshUri?.let { uri ->
                                QuickActionUriBuilder.launchUri(context, uri, "SSH")
                                    .onFailure { err -> onShowMessage(err.message ?: "No SSH app installed") }
                            }
                        },
                    )

                    QuickActionRow(
                        icon = Icons.Filled.Public,
                        accentColor = StormAccentPrimary,
                        title = stringResource(R.string.quick_action_web_app),
                        subtitle = webAppUri ?: "Not configured — tap to add Web App URL",
                        enabled = true,
                        isPlaceholderAction = webAppUri == null,
                        testTag = "quick_action_web_app",
                        onClick = {
                            if (webAppUri != null) {
                                QuickActionUriBuilder.launchUri(context, webAppUri, "Web App")
                                    .onFailure { err ->
                                        onShowMessage(err.message ?: "No browser installed")
                                    }
                            } else {
                                onEditHost()
                            }
                        },
                    )

                    QuickActionRow(
                        icon = Icons.Filled.Edit,
                        accentColor = StormPurpleMac,
                        title = stringResource(R.string.edit_host_title),
                        subtitle = host.endpointLabel,
                        enabled = true,
                        testTag = "quick_action_edit_host",
                        onClick = onEditHost,
                    )

                    QuickActionRow(
                        icon = Icons.Filled.Delete,
                        accentColor = StormCoralError,
                        title = stringResource(R.string.action_delete),
                        subtitle = "Remove host and local sparkline cache",
                        enabled = true,
                        testTag = "quick_action_delete_host",
                        onClick = onDeleteHost,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.local_device_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Compact segmented route selector persisted immediately to Room
            if (!host.isLocal) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.route_selector_label).uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    CompactRouteSegmentedSelector(
                        selected = host.routeMode,
                        onSelect = onSelectRouteMode,
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickActionRow(
    icon: ImageVector,
    accentColor: Color,
    title: String,
    subtitle: String,
    enabled: Boolean,
    testTag: String,
    isPlaceholderAction: Boolean = false,
    onClick: () -> Unit,
) {
    val telemetryColors = LocalTelemetryColors.current
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, telemetryColors.cardBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isPlaceholderAction || !enabled) {
                    telemetryColors.mutedText.copy(alpha = 0.16f)
                } else {
                    accentColor.copy(alpha = 0.16f)
                },
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isPlaceholderAction || !enabled) telemetryColors.mutedText else accentColor,
                    modifier = Modifier
                        .padding(8.dp)
                        .size(20.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else telemetryColors.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = if (isPlaceholderAction) MaterialTheme.typography.bodySmall else MonoMetricSmall,
                    color = if (isPlaceholderAction) telemetryColors.mutedText else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = telemetryColors.mutedText,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun CompactRouteSegmentedSelector(
    selected: RouteMode,
    onSelect: (RouteMode) -> Unit,
) {
    val telemetryColors = LocalTelemetryColors.current
    val options = listOf(
        RouteMode.AUTO_LOCAL_FIRST to stringResource(R.string.route_mode_auto_short),
        RouteMode.LOCAL_ONLY to stringResource(R.string.route_mode_local_short),
        RouteMode.TAILSCALE_ONLY to stringResource(R.string.route_mode_tailscale_short),
    )

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, telemetryColors.cardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.forEach { (mode, label) ->
                val isSelected = selected == mode
                Surface(
                    onClick = { onSelect(mode) },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 44.dp)
                        .testTag("route_segment_${mode.name.lowercase()}"),
                    shape = RoundedCornerShape(8.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                    } else {
                        Color.Transparent
                    },
                    border = if (isSelected) {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                    } else null,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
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
internal fun RoutePill(activeRoute: ActiveRoute) {
    val telemetryColors = LocalTelemetryColors.current
    val pillAccent = when (activeRoute) {
        ActiveRoute.LAN -> telemetryColors.info
        ActiveRoute.TAILSCALE -> telemetryColors.macAccent
        ActiveRoute.LOCAL_DEVICE -> telemetryColors.androidAccent
    }
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = pillAccent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, pillAccent.copy(alpha = 0.45f)),
    ) {
        Text(
            text = activeRoute.label,
            style = MaterialTheme.typography.labelSmall,
            color = pillAccent,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

internal fun connectionPlatformAccent(platform: DevicePlatform): Color = when (platform) {
    DevicePlatform.MACOS -> StormPurpleMac
    DevicePlatform.WINDOWS -> StormWindowsGrey
    DevicePlatform.ANDROID -> StormGreenHealthy
    DevicePlatform.LINUX -> StormCyan
    DevicePlatform.UNKNOWN -> StormAccentPrimary
}

internal fun connectionPlatformIcon(platform: DevicePlatform): ImageVector = when (platform) {
    DevicePlatform.MACOS -> Icons.Filled.LaptopMac
    DevicePlatform.WINDOWS -> Icons.Filled.DesktopWindows
    DevicePlatform.ANDROID -> Icons.Filled.Smartphone
    DevicePlatform.LINUX -> Icons.Filled.Computer
    DevicePlatform.UNKNOWN -> Icons.Filled.Computer
}
