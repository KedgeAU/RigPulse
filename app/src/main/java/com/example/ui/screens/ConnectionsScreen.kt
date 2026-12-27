package com.example.ui.screens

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ScreenShare
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.LaptopMac
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.example.model.ActiveRoute
import com.example.model.ComputerHost
import com.example.model.DevicePlatform
import com.example.model.HostConnectionStatus
import com.example.model.RemoteDesktopProtocol
import com.example.model.RouteMode
import com.example.ui.components.TelemetryCard
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricSmall
import com.example.ui.theme.StormAccentPrimary
import com.example.ui.theme.StormCyan
import com.example.ui.theme.StormGreenHealthy
import com.example.ui.theme.StormPurpleMac
import com.example.util.QuickActionUriBuilder

@Composable
fun ConnectionsScreen(
    allHosts: List<ComputerHost>,
    hostStatuses: Map<String, HostConnectionStatus>,
    isProbing: Boolean,
    onRefreshStatuses: () -> Unit,
    onAddComputer: () -> Unit,
    onEditComputer: (ComputerHost) -> Unit,
    onOpenTelemetry: (String) -> Unit,
    onUpdateRouteMode: (hostId: String, routeMode: RouteMode) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedHostId by remember { mutableStateOf<String?>(null) }
    val selectedHost = remember(selectedHostId, allHosts) {
        selectedHostId?.let { id -> allHosts.firstOrNull { it.id == id } }
    }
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

        LazyVerticalGrid(
            columns = GridCells.Fixed(columnCount),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1040.dp)
                .testTag("connections_grid"),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(
                key = "connections_header",
                span = { GridItemSpan(columnCount) },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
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
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onRefreshStatuses,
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

            items(allHosts, key = { it.id }) { host ->
                val status = hostStatuses[host.id]
                ConnectionDeviceCard(
                    host = host,
                    status = status,
                    onClick = { selectedHostId = host.id },
                )
            }

            if (remoteHosts.isEmpty()) {
                item(
                    key = "connections_empty_remote",
                    span = { GridItemSpan(columnCount) },
                ) {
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
                        }
                    }
                }
            }

            item(
                key = "connections_bottom_spacer",
                span = { GridItemSpan(columnCount) },
            ) {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (selectedHost != null) {
        DeviceQuickActionsSheet(
            host = selectedHost,
            status = hostStatuses[selectedHost.id],
            onOpenTelemetry = {
                val id = selectedHost.id
                selectedHostId = null
                onOpenTelemetry(id)
            },
            onEditHost = {
                val hostToEdit = selectedHost
                selectedHostId = null
                onEditComputer(hostToEdit)
            },
            onSelectRouteMode = { mode ->
                onUpdateRouteMode(selectedHost.id, mode)
            },
            onShowMessage = onShowMessage,
            onDismiss = { selectedHostId = null },
        )
    }
}

@Composable
private fun ConnectionDeviceCard(
    host: ComputerHost,
    status: HostConnectionStatus?,
    onClick: () -> Unit,
) {
    val telemetryColors = LocalTelemetryColors.current
    val platform = host.resolvedPlatform
    val accentColor = connectionPlatformAccent(platform)
    val platformIcon = connectionPlatformIcon(platform)

    val isOnline = if (host.isLocal) true else (status?.isOnline == true)
    val activeRoute = when {
        host.isLocal -> ActiveRoute.LOCAL_DEVICE
        status?.activeRoute != null -> status.activeRoute
        host.routeMode == RouteMode.TAILSCALE_ONLY -> ActiveRoute.TAILSCALE
        host.effectiveLocalHost.isNotBlank() -> ActiveRoute.LAN
        host.effectiveTailscaleHost.isNotBlank() -> ActiveRoute.TAILSCALE
        else -> ActiveRoute.LAN
    }
    val displayAddress = status?.resolvedHost?.takeIf { it.isNotBlank() } ?: host.primaryDisplayHost
    val statusColor = if (isOnline) telemetryColors.healthy else telemetryColors.critical
    val statusLabel = when {
        host.isLocal -> "Local"
        isOnline -> "Online"
        else -> "Offline"
    }

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 136.dp)
            .testTag("connection_card_${host.id}")
            .semantics {
                contentDescription = "${host.name}, $statusLabel via ${activeRoute.label}"
            },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, telemetryColors.cardBorder),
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
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accentColor.copy(alpha = 0.16f),
                ) {
                    Icon(
                        imageVector = platformIcon,
                        contentDescription = platform.displayName,
                        tint = accentColor,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(20.dp),
                    )
                }
                RoutePill(activeRoute = activeRoute)
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = host.name,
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
                Text(
                    text = platform.displayName.takeIf { platform != DevicePlatform.UNKNOWN } ?: "",
                    style = MaterialTheme.typography.labelSmall,
                    color = telemetryColors.mutedText,
                    maxLines = 1,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceQuickActionsSheet(
    host: ComputerHost,
    status: HostConnectionStatus?,
    onOpenTelemetry: () -> Unit,
    onEditHost: () -> Unit,
    onSelectRouteMode: (RouteMode) -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val telemetryColors = LocalTelemetryColors.current
    val context = LocalContext.current

    val platform = host.resolvedPlatform
    val accentColor = connectionPlatformAccent(platform)
    val platformIcon = connectionPlatformIcon(platform)
    val isOnline = if (host.isLocal) true else (status?.isOnline == true)
    val activeRoute = when {
        host.isLocal -> ActiveRoute.LOCAL_DEVICE
        status?.activeRoute != null -> status.activeRoute
        host.routeMode == RouteMode.TAILSCALE_ONLY -> ActiveRoute.TAILSCALE
        host.effectiveLocalHost.isNotBlank() -> ActiveRoute.LAN
        host.effectiveTailscaleHost.isNotBlank() -> ActiveRoute.TAILSCALE
        else -> ActiveRoute.LAN
    }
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

    val remoteDesktopUri = if (!host.isLocal) {
        QuickActionUriBuilder.buildRemoteDesktopUri(
            protocol = host.remoteDesktopProtocol,
            host = resolvedAddress,
            port = host.remoteDesktopPort,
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
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accentColor.copy(alpha = 0.16f),
                ) {
                    Icon(
                        imageVector = platformIcon,
                        contentDescription = platform.displayName,
                        tint = accentColor,
                        modifier = Modifier
                            .padding(12.dp)
                            .size(24.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = host.name,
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

                    val rdTitle = when (host.remoteDesktopProtocol) {
                        RemoteDesktopProtocol.VNC -> stringResource(R.string.quick_action_vnc)
                        RemoteDesktopProtocol.RDP -> stringResource(R.string.quick_action_rdp)
                        RemoteDesktopProtocol.NONE -> stringResource(R.string.quick_action_remote_desktop)
                    }
                    QuickActionRow(
                        icon = Icons.AutoMirrored.Filled.ScreenShare,
                        accentColor = StormPurpleMac,
                        title = rdTitle,
                        subtitle = remoteDesktopUri ?: "Not configured — tap to set VNC or RDP",
                        enabled = true,
                        isPlaceholderAction = remoteDesktopUri == null,
                        testTag = "quick_action_remote_desktop",
                        onClick = {
                            if (remoteDesktopUri != null) {
                                QuickActionUriBuilder.launchUri(
                                    context,
                                    remoteDesktopUri,
                                    host.remoteDesktopProtocol.displayName,
                                ).onFailure { err ->
                                    onShowMessage(err.message ?: "No Remote Desktop app installed")
                                }
                            } else {
                                onEditHost()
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
                }

                QuickActionRow(
                    icon = Icons.Filled.Memory,
                    accentColor = StormGreenHealthy,
                    title = stringResource(R.string.quick_action_telemetry),
                    subtitle = if (host.isLocal) "On-device hardware dashboard" else host.endpointLabel,
                    enabled = true,
                    testTag = "quick_action_telemetry",
                    onClick = onOpenTelemetry,
                )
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
    DevicePlatform.WINDOWS -> StormAccentPrimary
    DevicePlatform.MACOS -> StormPurpleMac
    DevicePlatform.ANDROID -> StormGreenHealthy
    DevicePlatform.LINUX -> StormCyan
    DevicePlatform.UNKNOWN -> StormAccentPrimary
}

internal fun connectionPlatformIcon(platform: DevicePlatform): ImageVector = when (platform) {
    DevicePlatform.WINDOWS -> Icons.Filled.DesktopWindows
    DevicePlatform.MACOS -> Icons.Filled.LaptopMac
    DevicePlatform.ANDROID -> Icons.Filled.Smartphone
    DevicePlatform.LINUX -> Icons.Filled.Terminal
    DevicePlatform.UNKNOWN -> Icons.Filled.Computer
}
