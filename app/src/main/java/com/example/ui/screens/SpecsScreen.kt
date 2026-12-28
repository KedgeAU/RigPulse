package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppPreferences
import com.example.model.SystemTelemetrySnapshot
import com.example.model.TelemetryUiState
import com.example.ui.components.SegmentedTelemetryBar
import com.example.ui.components.TelemetryCard
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricSmall
import com.example.util.TelemetryFormatters
import java.util.Locale

@Composable
fun SpecsScreen(
    telemetryState: TelemetryUiState,
    preferences: AppPreferences,
    onShowMessage: (String) -> Unit,
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    val copiedMsg = stringResource(R.string.specs_copied)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val snapshot = (telemetryState as? TelemetryUiState.Live)?.snapshot
        if (snapshot == null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.DeveloperBoard,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(44.dp),
                )
                Text(
                    text = "No Active Hardware Telemetry",
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = "Connect to an online computer or switch to This Device to inspect complete hardware specifications.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            return
        }

        SpecsContentList(
            snapshot = snapshot,
            preferences = preferences,
            listState = listState,
            onCopySpecSheet = {
                val text = TelemetryFormatters.buildPlainTextSpecSheet(snapshot, preferences.tempUnit)
                clipboard.setText(AnnotatedString(text))
                onShowMessage(copiedMsg)
            },
        )
    }
}

@Composable
private fun SpecsContentList(
    snapshot: SystemTelemetrySnapshot,
    preferences: AppPreferences,
    listState: LazyListState,
    onCopySpecSheet: () -> Unit,
) {
    val colors = LocalTelemetryColors.current

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 860.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "specs_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.specs_title),
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        text = snapshot.specs.hostname,
                        style = MonoMetricSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                FilledTonalButton(
                    onClick = onCopySpecSheet,
                    modifier = Modifier.testTag("copy_specs_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_copy_specs))
                }
            }
        }

        item(key = "spec_system") {
            TelemetryCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionCardHeader(
                        icon = Icons.Filled.Computer,
                        title = stringResource(R.string.spec_section_system),
                        subtitle = snapshot.specs.detectedProtocol,
                        accentColor = MaterialTheme.colorScheme.primary,
                    )
                    SpecKeyValueRow("Hostname", snapshot.specs.hostname)
                    SpecKeyValueRow("Operating System", snapshot.specs.osName)
                    if (snapshot.specs.osVersion.isNotBlank()) {
                        SpecKeyValueRow("OS Build / Version", snapshot.specs.osVersion)
                    }
                    if (snapshot.specs.kernelVersion.isNotBlank()) {
                        SpecKeyValueRow("Kernel", snapshot.specs.kernelVersion)
                    }
                    if (snapshot.specs.architecture.isNotBlank()) {
                        SpecKeyValueRow("Architecture", snapshot.specs.architecture)
                    }
                    if (snapshot.specs.motherboard.isNotBlank()) {
                        SpecKeyValueRow("Motherboard / Platform", snapshot.specs.motherboard)
                    }
                    if (snapshot.specs.uptimeSeconds > 0L) {
                        SpecKeyValueRow("System Uptime", TelemetryFormatters.formatUptime(snapshot.specs.uptimeSeconds))
                    }
                }
            }
        }

        item(key = "spec_cpu") {
            TelemetryCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionCardHeader(
                        icon = Icons.Filled.DeveloperBoard,
                        title = stringResource(R.string.spec_section_cpu),
                        subtitle = snapshot.cpu.modelName,
                        accentColor = colors.cpu,
                    )
                    SpecKeyValueRow("Processor Model", snapshot.cpu.modelName)
                    SpecKeyValueRow(
                        "Topology",
                        "${snapshot.cpu.physicalCores} Physical / ${snapshot.cpu.logicalCores} Logical",
                    )
                    if (snapshot.cpu.architecture.isNotBlank()) {
                        SpecKeyValueRow("Instruction Set / ABI", snapshot.cpu.architecture)
                    }
                    snapshot.cpu.currentClockMhz?.let {
                        SpecKeyValueRow("Current Clock", TelemetryFormatters.formatFrequency(it))
                    }
                    snapshot.cpu.maxClockMhz?.let {
                        SpecKeyValueRow("Max Boost Clock", TelemetryFormatters.formatFrequency(it))
                    }
                    snapshot.cpu.temperatureC?.let {
                        SpecKeyValueRow("Package Temp", preferences.tempUnit.format(it))
                    }
                    snapshot.cpu.powerWatts?.let {
                        SpecKeyValueRow("Package Power", String.format(Locale.US, "%.1f W", it))
                    }
                }
            }
        }

        if (snapshot.gpu != null || snapshot.specs.displaySummary.isNotBlank()) {
            item(key = "spec_gpu") {
                TelemetryCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionCardHeader(
                            icon = Icons.Filled.Speed,
                            title = stringResource(R.string.spec_section_gpu),
                            subtitle = snapshot.gpu?.name ?: "Display Pipeline",
                            accentColor = colors.gpu,
                        )
                        snapshot.gpu?.let { gpu ->
                            SpecKeyValueRow("Graphics / Thermal", gpu.name)
                            gpu.vramTotalBytes?.let {
                                SpecKeyValueRow("Total VRAM", TelemetryFormatters.formatBytes(it))
                            }
                            gpu.coreClockMhz?.let {
                                SpecKeyValueRow("Core Clock", TelemetryFormatters.formatFrequency(it))
                            }
                            gpu.fanRpm?.let {
                                SpecKeyValueRow("Cooling Fan", "$it RPM")
                            }
                            gpu.temperatureC?.let {
                                SpecKeyValueRow("Temperature", preferences.tempUnit.format(it))
                            }
                        }
                        if (snapshot.specs.displaySummary.isNotBlank()) {
                            SpecKeyValueRow("Display Output", snapshot.specs.displaySummary)
                        }
                    }
                }
            }
        }

        item(key = "spec_memory_storage") {
            TelemetryCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionCardHeader(
                        icon = Icons.Filled.Memory,
                        title = stringResource(R.string.spec_section_memory),
                        subtitle = "${TelemetryFormatters.formatBytes(snapshot.memory.totalBytes)} RAM",
                        accentColor = colors.memory,
                    )
                    SpecKeyValueRow("Total Memory", TelemetryFormatters.formatBytes(snapshot.memory.totalBytes))
                    SpecKeyValueRow("In Use", TelemetryFormatters.formatBytes(snapshot.memory.usedBytes))
                    SpecKeyValueRow("Available", TelemetryFormatters.formatBytes(snapshot.memory.availableBytes))
                    if (snapshot.memory.swapTotalBytes > 0L) {
                        SpecKeyValueRow(
                            "Swap Capacity",
                            "${TelemetryFormatters.formatBytes(snapshot.memory.swapUsedBytes)} / ${TelemetryFormatters.formatBytes(snapshot.memory.swapTotalBytes)}",
                        )
                    }

                    if (snapshot.storage.isNotEmpty()) {
                        HorizontalDivider(color = colors.cardBorder)
                        snapshot.storage.forEach { vol ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "${vol.name} (${vol.mountPoint})",
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = "${TelemetryFormatters.formatBytes(vol.freeBytes)} free",
                                        style = MonoMetricSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                SegmentedTelemetryBar(
                                    percent = vol.usagePercent,
                                    accentColor = colors.memory,
                                    segments = 18,
                                    barHeight = 8.dp,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (snapshot.sensors.isNotEmpty()) {
            item(key = "spec_sensors") {
                TelemetryCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionCardHeader(
                            icon = Icons.Filled.Sensors,
                            title = stringResource(R.string.spec_section_sensors),
                            subtitle = "${snapshot.sensors.size} active telemetry probes",
                            accentColor = MaterialTheme.colorScheme.primary,
                        )
                        snapshot.sensors.forEach { sensor ->
                            SpecKeyValueRow(
                                label = sensor.label,
                                value = sensor.value,
                                highlightWarning = sensor.isWarning,
                            )
                        }
                    }
                }
            }
        }

        item(key = "specs_spacer") {
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SpecKeyValueRow(
    label: String,
    value: String,
    highlightWarning: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.45f),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Row(
            modifier = Modifier.weight(0.55f),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (highlightWarning) {
                Icon(
                    imageVector = Icons.Filled.WarningAmber,
                    contentDescription = "Warning",
                    tint = LocalTelemetryColors.current.critical,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = value.ifBlank { "--" },
                style = MonoMetricSmall,
                color = if (highlightWarning) LocalTelemetryColors.current.critical else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.End,
            )
        }
    }
}
