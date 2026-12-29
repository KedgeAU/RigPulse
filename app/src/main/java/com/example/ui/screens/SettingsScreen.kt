package com.example.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppPreferences
import com.example.model.TempUnit
import com.example.model.ThemeMode
import com.example.ui.components.TelemetryCard
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricSmall
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    preferences: AppPreferences,
    onSetRefreshInterval: (Int) -> Unit,
    onSetTempUnit: (TempUnit) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetCpuThreshold: (Int) -> Unit,
    onSetRamThreshold: (Int) -> Unit,
    onSetTempThreshold: (Int) -> Unit,
    onSaveTerminalHubPush: (Boolean, String, String) -> Unit = { _, _, _ -> },
    onClearHistory: () -> Unit,
    onShowMessage: (String) -> Unit,
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier,
) {
    val clearedMsg = stringResource(R.string.settings_history_cleared)
    val colors = LocalTelemetryColors.current

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "settings_title") {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                )
            }

            item(key = "polling_card") {
                TelemetryCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SectionCardHeader(
                            icon = Icons.Filled.Timer,
                            title = stringResource(R.string.settings_polling_title),
                            subtitle = "How often RigPulse samples live metrics",
                            accentColor = MaterialTheme.colorScheme.primary,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            listOf(1, 2, 3, 5, 10).forEach { sec ->
                                FilterChip(
                                    selected = preferences.refreshIntervalSec == sec,
                                    onClick = { onSetRefreshInterval(sec) },
                                    modifier = Modifier.testTag("interval_${sec}s_chip"),
                                    label = { Text("${sec}s") },
                                )
                            }
                        }
                    }
                }
            }

            item(key = "units_theme_card") {
                TelemetryCard {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        SectionCardHeader(
                            icon = Icons.Filled.Palette,
                            title = "${stringResource(R.string.settings_theme)} & Units",
                            subtitle = "Personalize console visuals and sensor units",
                            accentColor = colors.memory,
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.settings_temp_unit),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TempUnit.entries.forEach { unit ->
                                    FilterChip(
                                        selected = preferences.tempUnit == unit,
                                        onClick = { onSetTempUnit(unit) },
                                        modifier = Modifier.testTag("unit_${unit.name.lowercase()}_chip"),
                                        label = {
                                            Text(if (unit == TempUnit.CELSIUS) "Celsius (°C)" else "Fahrenheit (°F)")
                                        },
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.settings_theme),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                ThemeMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = preferences.themeMode == mode,
                                        onClick = { onSetThemeMode(mode) },
                                        modifier = Modifier.testTag("theme_${mode.name.lowercase()}_chip"),
                                        label = { Text(mode.label) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "alerts_card") {
                TelemetryCard {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        SectionCardHeader(
                            icon = Icons.Filled.NotificationsActive,
                            title = stringResource(R.string.settings_alerts_title),
                            subtitle = "Cards highlight amber or coral when limits are exceeded",
                            accentColor = colors.warning,
                        )

                        ThresholdSliderRow(
                            title = stringResource(R.string.settings_cpu_threshold),
                            valueText = "${preferences.cpuAlertThreshold}%",
                            value = preferences.cpuAlertThreshold.toFloat(),
                            range = 50f..98f,
                            onValueChange = { onSetCpuThreshold(it.roundToInt()) },
                        )

                        ThresholdSliderRow(
                            title = stringResource(R.string.settings_ram_threshold),
                            valueText = "${preferences.ramAlertThreshold}%",
                            value = preferences.ramAlertThreshold.toFloat(),
                            range = 50f..98f,
                            onValueChange = { onSetRamThreshold(it.roundToInt()) },
                        )

                        ThresholdSliderRow(
                            title = stringResource(R.string.settings_temp_threshold),
                            valueText = preferences.tempUnit.format(preferences.tempAlertThresholdC.toFloat()),
                            value = preferences.tempAlertThresholdC.toFloat(),
                            range = 55f..100f,
                            onValueChange = { onSetTempThreshold(it.roundToInt()) },
                        )
                    }
                }
            }

            item(key = "terminal_hub_push_card") {
                var pushEnabled by remember { mutableStateOf(preferences.terminalHubPushEnabled) }
                var baseUrl by remember { mutableStateOf(preferences.terminalHubBaseUrl) }
                var pushToken by remember { mutableStateOf(preferences.terminalHubPushToken) }

                LaunchedEffect(
                    preferences.terminalHubPushEnabled,
                    preferences.terminalHubBaseUrl,
                    preferences.terminalHubPushToken,
                ) {
                    pushEnabled = preferences.terminalHubPushEnabled
                    baseUrl = preferences.terminalHubBaseUrl
                    pushToken = preferences.terminalHubPushToken
                }

                TelemetryCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SectionCardHeader(
                            icon = Icons.Filled.CloudUpload,
                            title = "Terminal Hub Push",
                            subtitle = "Push battery, temp, RAM, and uptime every 15 min over Tailscale/LAN",
                            accentColor = colors.healthy,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Enable Background Push",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = "Fails silently when offline or off-tailnet",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = pushEnabled,
                                onCheckedChange = { checked ->
                                    pushEnabled = checked
                                    onSaveTerminalHubPush(checked, baseUrl, pushToken)
                                },
                                modifier = Modifier.testTag("terminal_hub_push_switch"),
                            )
                        }

                        OutlinedTextField(
                            value = baseUrl,
                            onValueChange = { baseUrl = it },
                            label = { Text("Terminal Hub Base URL") },
                            placeholder = { Text("http://<host>:8080") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("terminal_hub_url_input"),
                        )

                        OutlinedTextField(
                            value = pushToken,
                            onValueChange = { pushToken = it },
                            label = { Text("Push Token (optional)") },
                            placeholder = { Text("Matches PIXEL_PUSH_TOKEN if configured") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("terminal_hub_token_input"),
                        )

                        Button(
                            onClick = {
                                onSaveTerminalHubPush(pushEnabled, baseUrl, pushToken)
                                onShowMessage(
                                    if (pushEnabled && baseUrl.isNotBlank()) {
                                        "Terminal Hub push saved"
                                    } else {
                                        "Terminal Hub push settings saved"
                                    },
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("terminal_hub_save_button"),
                        ) {
                            Text(if (pushEnabled) "Save & Push Now" else "Save Settings")
                        }
                    }
                }
            }

            item(key = "history_card") {
                TelemetryCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SectionCardHeader(
                            icon = Icons.Filled.DeleteSweep,
                            title = "Local Telemetry Cache",
                            subtitle = "Sparkline history is stored locally on this device",
                            accentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = {
                                onClearHistory()
                                onShowMessage(clearedMsg)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("clear_history_button"),
                        ) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.settings_clear_history))
                        }
                    }
                }
            }

            item(key = "settings_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ThresholdSliderRow(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = valueText,
                style = MonoMetricSmall,
                color = LocalTelemetryColors.current.warning,
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
        )
    }
}
