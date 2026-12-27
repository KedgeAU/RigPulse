package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.WifiFind
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.telemetry.CompanionScriptProvider
import com.example.model.ComputerHost
import com.example.model.ConnectionTestState
import com.example.model.DevicePlatform
import com.example.model.RemoteDesktopProtocol
import com.example.model.RouteMode
import com.example.model.TelemetryProtocol
import com.example.ui.components.StatusLedBadge
import com.example.ui.components.TelemetryCard
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricSmall

data class HostFormSubmission(
    val name: String,
    val hostAddress: String,
    val port: Int,
    val useHttps: Boolean,
    val protocol: TelemetryProtocol,
    val apiToken: String,
    val localHost: String,
    val tailscaleHost: String,
    val routeMode: RouteMode,
    val sshUser: String,
    val sshPort: Int,
    val remoteDesktopProtocol: RemoteDesktopProtocol,
    val remoteDesktopPort: Int?,
    val webAppUrl: String,
    val platform: DevicePlatform,
)

@Composable
fun ComputersScreen(
    remoteHosts: List<ComputerHost>,
    activeHostId: String,
    onSelectHost: (String) -> Unit,
    onAddComputer: () -> Unit,
    onEditComputer: (ComputerHost) -> Unit,
    onDeleteComputer: (String) -> Unit,
    onOpenSetupGuide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingDeleteHost by remember { mutableStateOf<ComputerHost?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "computers_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.computers_title),
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Button(
                        onClick = onAddComputer,
                        modifier = Modifier.testTag("add_computer_button"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_add_computer))
                    }
                }
            }

            item(key = "setup_guide_banner") {
                TelemetryCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionCardHeader(
                            icon = Icons.Filled.Terminal,
                            title = "Connect Windows, macOS, or Linux PC",
                            subtitle = "Works with RigPulse Python Agent, LibreHardwareMonitor, Glances & Netdata",
                            accentColor = MaterialTheme.colorScheme.primary,
                        )
                        FilledTonalButton(
                            onClick = onOpenSetupGuide,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("open_setup_guide_button"),
                        ) {
                            Icon(Icons.Filled.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.action_setup_guide))
                        }
                    }
                }
            }

            item(key = "local_device_card") {
                val isSelected = activeHostId == ComputerHost.LOCAL_HOST_ID
                val telemetryColors = LocalTelemetryColors.current
                Surface(
                    onClick = { onSelectHost(ComputerHost.LOCAL_HOST_ID) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("select_local_device_card"),
                    shape = MaterialTheme.shapes.medium,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else telemetryColors.cardBorder,
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = telemetryColors.androidAccent.copy(alpha = 0.16f),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Smartphone,
                                contentDescription = null,
                                tint = telemetryColors.androidAccent,
                                modifier = Modifier
                                    .padding(8.dp)
                                    .size(22.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.local_device_title),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = stringResource(R.string.local_device_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (isSelected) {
                            StatusLedBadge(
                                label = "ACTIVE",
                                color = LocalTelemetryColors.current.healthy,
                                pulsing = true,
                            )
                        }
                    }
                }
            }

            item(key = "remote_section_label") {
                Text(
                    text = stringResource(R.string.computers_remote_section).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            if (remoteHosts.isEmpty()) {
                item(key = "empty_remote_hosts") {
                    TelemetryCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lan,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp),
                            )
                            Text(
                                text = stringResource(R.string.computers_empty_title),
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Text(
                                text = stringResource(R.string.computers_empty_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = onAddComputer,
                                    modifier = Modifier.testTag("empty_add_computer_button"),
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.action_add_computer))
                                }
                                OutlinedButton(
                                    onClick = onOpenSetupGuide,
                                    modifier = Modifier.testTag("empty_setup_guide_button"),
                                ) {
                                    Text("Setup Guide")
                                }
                            }
                        }
                    }
                }
            } else {
                items(remoteHosts, key = { it.id }) { host ->
                    val isSelected = host.id == activeHostId
                    RemoteHostCard(
                        host = host,
                        isSelected = isSelected,
                        onSelect = { onSelectHost(host.id) },
                        onEdit = { onEditComputer(host) },
                        onDelete = { pendingDeleteHost = host },
                    )
                }
            }

            item(key = "computers_bottom_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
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

@Composable
private fun RemoteHostCard(
    host: ComputerHost,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val telemetryColors = LocalTelemetryColors.current
    val hostAccent = platformAccentColor(
        host = host,
        colors = telemetryColors,
        fallback = MaterialTheme.colorScheme.primary,
    )
    Surface(
        onClick = onSelect,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("remote_host_card_${host.id}"),
        shape = MaterialTheme.shapes.medium,
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = hostAccent.copy(alpha = 0.14f),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Computer,
                        contentDescription = null,
                        tint = hostAccent,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(20.dp),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = host.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, telemetryColors.cardBorder.copy(alpha = 0.7f)),
                        ) {
                            Text(
                                text = host.protocol.shortBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                    Text(
                        text = host.endpointLabel,
                        style = MonoMetricSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("edit_host_${host.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = stringResource(R.string.action_edit),
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_host_${host.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            if (host.lastKnownOs.isNotBlank() || host.lastKnownCpu.isNotBlank()) {
                Text(
                    text = listOf(host.lastKnownOs, host.lastKnownCpu).filter { it.isNotBlank() }.joinToString("  •  "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditHostSheet(
    editingHost: ComputerHost?,
    testState: ConnectionTestState,
    onTestConnection: (HostFormSubmission) -> Unit,
    onSave: (HostFormSubmission) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by rememberSaveable(editingHost?.id) { mutableStateOf(editingHost?.name ?: "") }
    var localHost by rememberSaveable(editingHost?.id) {
        mutableStateOf(editingHost?.effectiveLocalHost ?: "")
    }
    var tailscaleHost by rememberSaveable(editingHost?.id) {
        mutableStateOf(editingHost?.tailscaleHost ?: "")
    }
    var routeMode by rememberSaveable(editingHost?.id) {
        mutableStateOf(editingHost?.routeMode ?: RouteMode.AUTO_LOCAL_FIRST)
    }
    var platform by rememberSaveable(editingHost?.id) {
        mutableStateOf(editingHost?.platform ?: DevicePlatform.UNKNOWN)
    }
    var protocol by rememberSaveable(editingHost?.id) {
        mutableStateOf(editingHost?.protocol ?: TelemetryProtocol.AUTO)
    }
    var portText by rememberSaveable(editingHost?.id) {
        mutableStateOf((editingHost?.port ?: protocol.defaultPort).toString())
    }
    var useHttps by rememberSaveable(editingHost?.id) { mutableStateOf(editingHost?.useHttps ?: false) }
    var apiToken by rememberSaveable(editingHost?.id) { mutableStateOf(editingHost?.apiToken ?: "") }
    var sshUser by rememberSaveable(editingHost?.id) { mutableStateOf(editingHost?.sshUser ?: "") }
    var sshPortText by rememberSaveable(editingHost?.id) {
        mutableStateOf((editingHost?.sshPort ?: 22).toString())
    }
    var remoteDesktopProtocol by rememberSaveable(editingHost?.id) {
        mutableStateOf(editingHost?.remoteDesktopProtocol ?: RemoteDesktopProtocol.NONE)
    }
    var remoteDesktopPortText by rememberSaveable(editingHost?.id) {
        mutableStateOf(editingHost?.remoteDesktopPort?.toString() ?: "")
    }
    var webAppUrl by rememberSaveable(editingHost?.id) { mutableStateOf(editingHost?.webAppUrl ?: "") }

    val parsedPort = portText.toIntOrNull()
    val parsedSshPort = sshPortText.toIntOrNull()?.takeIf { it in 1..65535 } ?: 22
    val parsedRdPort = remoteDesktopPortText.toIntOrNull()?.takeIf { it in 1..65535 }
    val hasRequiredHost = when (routeMode) {
        RouteMode.LOCAL_ONLY -> localHost.trim().isNotBlank()
        RouteMode.TAILSCALE_ONLY -> tailscaleHost.trim().isNotBlank()
        RouteMode.AUTO_LOCAL_FIRST -> localHost.trim().isNotBlank() || tailscaleHost.trim().isNotBlank()
    }
    val isFormValid = hasRequiredHost && parsedPort != null && parsedPort in 1..65535

    fun buildSubmission(): HostFormSubmission = HostFormSubmission(
        name = name,
        hostAddress = localHost.trim().ifBlank { tailscaleHost.trim() },
        port = parsedPort ?: protocol.defaultPort,
        useHttps = useHttps,
        protocol = protocol,
        apiToken = apiToken,
        localHost = localHost.trim(),
        tailscaleHost = tailscaleHost.trim(),
        routeMode = routeMode,
        sshUser = sshUser.trim(),
        sshPort = parsedSshPort,
        remoteDesktopProtocol = remoteDesktopProtocol,
        remoteDesktopPort = parsedRdPort,
        webAppUrl = webAppUrl.trim(),
        platform = platform,
    )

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
            Text(
                text = stringResource(if (editingHost == null) R.string.add_host_title else R.string.edit_host_title),
                style = MaterialTheme.typography.headlineMedium,
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.field_host_name)) },
                placeholder = { Text("Workstation / Home Server") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("host_name_input"),
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.field_platform),
                    style = MaterialTheme.typography.titleSmall,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    DevicePlatform.entries.forEach { item ->
                        FilterChip(
                            selected = platform == item,
                            onClick = { platform = item },
                            modifier = Modifier.testTag("platform_${item.name.lowercase()}"),
                            label = { Text(item.displayName) },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = localHost,
                    onValueChange = { localHost = it },
                    label = { Text(stringResource(R.string.field_local_host)) },
                    placeholder = { Text("192.0.2.10") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1.6f)
                        .testTag("host_address_input"),
                )
                OutlinedTextField(
                    value = portText,
                    onValueChange = { value -> portText = value.filter { it.isDigit() }.take(5) },
                    label = { Text(stringResource(R.string.field_host_port)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(0.9f)
                        .testTag("host_port_input"),
                )
            }

            OutlinedTextField(
                value = tailscaleHost,
                onValueChange = { tailscaleHost = it },
                label = { Text(stringResource(R.string.field_tailscale_host)) },
                placeholder = { Text("workstation.example.ts.net") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("host_tailscale_input"),
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.field_route_mode),
                    style = MaterialTheme.typography.titleSmall,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    RouteMode.entries.forEach { item ->
                        FilterChip(
                            selected = routeMode == item,
                            onClick = { routeMode = item },
                            modifier = Modifier.testTag("route_mode_${item.name.lowercase()}"),
                            label = { Text(item.label) },
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.field_protocol),
                    style = MaterialTheme.typography.titleSmall,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    TelemetryProtocol.entries.forEach { item ->
                        FilterChip(
                            selected = protocol == item,
                            onClick = {
                                protocol = item
                                portText = item.defaultPort.toString()
                            },
                            modifier = Modifier.testTag("protocol_${item.name.lowercase()}"),
                            label = { Text(item.displayName) },
                        )
                    }
                }
                Text(
                    text = protocol.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.field_host_https),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Switch(
                    checked = useHttps,
                    onCheckedChange = { useHttps = it },
                    modifier = Modifier.testTag("host_https_switch"),
                )
            }

            OutlinedTextField(
                value = apiToken,
                onValueChange = { apiToken = it },
                label = { Text(stringResource(R.string.field_host_token)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("host_token_input"),
            )

            HorizontalDivider(color = LocalTelemetryColors.current.cardBorder)

            Text(
                text = "Quick Actions (Optional)",
                style = MaterialTheme.typography.titleMedium,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = sshUser,
                    onValueChange = { sshUser = it },
                    label = { Text(stringResource(R.string.field_ssh_user)) },
                    placeholder = { Text("admin") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1.6f)
                        .testTag("host_ssh_user_input"),
                )
                OutlinedTextField(
                    value = sshPortText,
                    onValueChange = { value -> sshPortText = value.filter { it.isDigit() }.take(5) },
                    label = { Text(stringResource(R.string.field_ssh_port)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(0.9f)
                        .testTag("host_ssh_port_input"),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.field_remote_desktop),
                    style = MaterialTheme.typography.titleSmall,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    RemoteDesktopProtocol.entries.forEach { item ->
                        FilterChip(
                            selected = remoteDesktopProtocol == item,
                            onClick = { remoteDesktopProtocol = item },
                            modifier = Modifier.testTag("rdp_protocol_${item.name.lowercase()}"),
                            label = { Text(item.displayName) },
                        )
                    }
                }
            }

            if (remoteDesktopProtocol != RemoteDesktopProtocol.NONE) {
                OutlinedTextField(
                    value = remoteDesktopPortText,
                    onValueChange = { value -> remoteDesktopPortText = value.filter { it.isDigit() }.take(5) },
                    label = { Text(stringResource(R.string.field_remote_desktop_port)) },
                    placeholder = { Text(remoteDesktopProtocol.defaultPort.toString()) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("host_rdp_port_input"),
                )
            }

            OutlinedTextField(
                value = webAppUrl,
                onValueChange = { webAppUrl = it },
                label = { Text(stringResource(R.string.field_web_app_url)) },
                placeholder = { Text("https://hub.example.ts.net") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("host_web_app_url_input"),
            )

            // Connection test feedback banner
            when (testState) {
                ConnectionTestState.Idle -> Unit
                ConnectionTestState.Testing -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Probing endpoint...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                is ConnectionTestState.Success -> {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = LocalTelemetryColors.current.healthy.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, LocalTelemetryColors.current.healthy.copy(alpha = 0.5f)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = LocalTelemetryColors.current.healthy,
                            )
                            Column {
                                Text(
                                    text = "Connected: ${testState.hostname} (${testState.latencyMs} ms)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = LocalTelemetryColors.current.healthy,
                                )
                                Text(
                                    text = "${testState.detectedProtocol.displayName} • ${testState.osSummary}",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
                is ConnectionTestState.Failure -> {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                            Text(
                                text = testState.reason,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        if (isFormValid) {
                            onTestConnection(buildSubmission())
                        }
                    },
                    enabled = isFormValid && testState !is ConnectionTestState.Testing,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("test_connection_button"),
                ) {
                    Icon(Icons.Filled.WifiFind, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_test_connection))
                }
                Button(
                    onClick = {
                        if (isFormValid) {
                            onSave(buildSubmission())
                        }
                    },
                    enabled = isFormValid,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_host_button"),
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PcAgentSetupSheet(
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val copiedMsg = stringResource(R.string.agent_script_copied)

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
            Text(
                text = "PC Telemetry Setup Guide",
                style = MaterialTheme.typography.headlineMedium,
            )

            Text(
                text = "Run any of these on your computer on the same Wi-Fi/LAN, then enter your computer's local IP address in RigPulse:",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Option 1: Built-in Python Agent
            TelemetryCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Option 1: RigPulse Python Agent (Windows / macOS / Linux)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Save the script below as rigpulse_agent.py and run:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Text(
                            text = CompanionScriptProvider.QUICK_RUN_COMMAND,
                            style = MonoMetricSmall,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                clipboard.setText(AnnotatedString(CompanionScriptProvider.PYTHON_AGENT_SCRIPT))
                                onShowMessage(copiedMsg)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("copy_agent_script_button"),
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy Script")
                        }
                        OutlinedButton(
                            onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, CompanionScriptProvider.AGENT_FILENAME)
                                    putExtra(Intent.EXTRA_TEXT, CompanionScriptProvider.PYTHON_AGENT_SCRIPT)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share rigpulse_agent.py"))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("share_agent_script_button"),
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share File")
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = LocalTelemetryColors.current.codeSurface,
                        border = BorderStroke(1.dp, LocalTelemetryColors.current.cardBorder),
                    ) {
                        Text(
                            text = CompanionScriptProvider.PYTHON_AGENT_SCRIPT.lines().take(26).joinToString("\n") + "\n# ... (Copy or Share for full script)",
                            style = MonoMetricSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(12.dp),
                        )
                    }
                }
            }

            // Option 2 & 3: Existing Popular Monitors
            TelemetryCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Option 2: LibreHardwareMonitor (Windows)",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = "Open LibreHardwareMonitor → Options → Remote Web Server → Run (Port 8085). Add your PC IP with protocol LibreHardwareMonitor.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Text(
                        text = "Option 3: Glances or Netdata (Linux / macOS / Windows)",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = "Run `glances -w` (Port 61208) or install Netdata (Port 19999), then connect from RigPulse using your PC's local IP.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
