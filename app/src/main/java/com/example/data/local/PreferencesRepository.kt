package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppPreferences
import com.example.model.ComputerHost
import com.example.model.TempUnit
import com.example.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.rigPulseDataStore: DataStore<Preferences> by preferencesDataStore(name = "rigpulse_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val REFRESH_INTERVAL = intPreferencesKey("refresh_interval_sec")
        val TEMP_UNIT = stringPreferencesKey("temp_unit")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val CPU_ALERT = intPreferencesKey("cpu_alert_threshold")
        val RAM_ALERT = intPreferencesKey("ram_alert_threshold")
        val TEMP_ALERT = intPreferencesKey("temp_alert_threshold_c")
        val ACTIVE_HOST_ID = stringPreferencesKey("active_host_id")
        val TERMINAL_HUB_PUSH_ENABLED = booleanPreferencesKey("terminal_hub_push_enabled")
        val TERMINAL_HUB_BASE_URL = stringPreferencesKey("terminal_hub_base_url")
        val TERMINAL_HUB_PUSH_TOKEN = stringPreferencesKey("terminal_hub_push_token")
    }

    val preferencesFlow: Flow<AppPreferences> = context.rigPulseDataStore.data.map { prefs ->
        AppPreferences(
            refreshIntervalSec = (prefs[Keys.REFRESH_INTERVAL] ?: 2).coerceIn(1, 30),
            tempUnit = TempUnit.fromName(prefs[Keys.TEMP_UNIT] ?: TempUnit.CELSIUS.name),
            themeMode = ThemeMode.fromName(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name),
            cpuAlertThreshold = (prefs[Keys.CPU_ALERT] ?: 85).coerceIn(50, 99),
            ramAlertThreshold = (prefs[Keys.RAM_ALERT] ?: 85).coerceIn(50, 99),
            tempAlertThresholdC = (prefs[Keys.TEMP_ALERT] ?: 80).coerceIn(55, 105),
            activeHostId = prefs[Keys.ACTIVE_HOST_ID] ?: ComputerHost.LOCAL_HOST_ID,
            terminalHubPushEnabled = prefs[Keys.TERMINAL_HUB_PUSH_ENABLED] ?: false,
            terminalHubBaseUrl = prefs[Keys.TERMINAL_HUB_BASE_URL] ?: "",
            terminalHubPushToken = prefs[Keys.TERMINAL_HUB_PUSH_TOKEN] ?: "",
        )
    }

    suspend fun setRefreshInterval(seconds: Int) {
        context.rigPulseDataStore.edit { it[Keys.REFRESH_INTERVAL] = seconds.coerceIn(1, 30) }
    }

    suspend fun setTempUnit(unit: TempUnit) {
        context.rigPulseDataStore.edit { it[Keys.TEMP_UNIT] = unit.name }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.rigPulseDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setCpuAlertThreshold(percent: Int) {
        context.rigPulseDataStore.edit { it[Keys.CPU_ALERT] = percent.coerceIn(50, 99) }
    }

    suspend fun setRamAlertThreshold(percent: Int) {
        context.rigPulseDataStore.edit { it[Keys.RAM_ALERT] = percent.coerceIn(50, 99) }
    }

    suspend fun setTempAlertThreshold(celsius: Int) {
        context.rigPulseDataStore.edit { it[Keys.TEMP_ALERT] = celsius.coerceIn(55, 105) }
    }

    suspend fun setActiveHostId(hostId: String) {
        context.rigPulseDataStore.edit { it[Keys.ACTIVE_HOST_ID] = hostId }
    }

    suspend fun setTerminalHubPushConfig(enabled: Boolean, baseUrl: String, pushToken: String) {
        context.rigPulseDataStore.edit {
            it[Keys.TERMINAL_HUB_PUSH_ENABLED] = enabled
            it[Keys.TERMINAL_HUB_BASE_URL] = baseUrl.trim()
            it[Keys.TERMINAL_HUB_PUSH_TOKEN] = pushToken.trim()
        }
    }
}
