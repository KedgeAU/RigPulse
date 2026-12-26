package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.PreferencesRepository
import com.example.data.local.RigPulseDatabase
import com.example.data.repository.RigPulseRepository
import com.example.data.telemetry.LocalDeviceTelemetryProvider
import com.example.data.telemetry.RemotePcTelemetryClient
import com.example.model.AppPreferences
import com.example.model.ComputerHost
import com.example.model.ConnectionTestState
import com.example.model.HistoryPoint
import com.example.model.TelemetryProtocol
import com.example.model.TelemetryUiState
import com.example.model.TempUnit
import com.example.model.ThemeMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class RigPulseViewModel(application: Application) : AndroidViewModel(application) {

    private val database = RigPulseDatabase.getInstance(application)
    private val repository = RigPulseRepository(
        hostDao = database.computerHostDao(),
        sampleDao = database.telemetrySampleDao(),
        preferencesRepository = PreferencesRepository(application),
        localProvider = LocalDeviceTelemetryProvider(application),
        remoteClient = RemotePcTelemetryClient(),
    )

    val preferences: StateFlow<AppPreferences> = repository.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppPreferences(),
    )

    val remoteHosts: StateFlow<List<ComputerHost>> = repository.savedRemoteHosts.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val allHosts: StateFlow<List<ComputerHost>> = remoteHosts.combine(preferences) { remotes, _ ->
        listOf(ComputerHost.localDevice()) + remotes
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = listOf(ComputerHost.localDevice()),
    )

    val activeHost: StateFlow<ComputerHost> = combine(allHosts, preferences) { hosts, prefs ->
        hosts.firstOrNull { it.id == prefs.activeHostId } ?: ComputerHost.localDevice()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ComputerHost.localDevice(),
    )

    val history: StateFlow<List<HistoryPoint>> = activeHost
        .flatMapLatest { host -> repository.observeHistory(host.id, limit = 45) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    private val _telemetryState = MutableStateFlow<TelemetryUiState>(TelemetryUiState.Loading)
    val telemetryState: StateFlow<TelemetryUiState> = _telemetryState.asStateFlow()

    private val _isPollingPaused = MutableStateFlow(false)
    val isPollingPaused: StateFlow<Boolean> = _isPollingPaused.asStateFlow()

    private val _connectionTestState = MutableStateFlow<ConnectionTestState>(ConnectionTestState.Idle)
    val connectionTestState: StateFlow<ConnectionTestState> = _connectionTestState.asStateFlow()

    private var pollingJob: Job? = null

    init {
        viewModelScope.launch {
            combine(activeHost, preferences, _isPollingPaused) { host, prefs, paused ->
                Triple(host, prefs.refreshIntervalSec, paused)
            }.collect { (host, intervalSec, paused) ->
                restartPollingLoop(host, intervalSec, paused)
            }
        }
    }

    private fun restartPollingLoop(host: ComputerHost, intervalSec: Int, paused: Boolean) {
        pollingJob?.cancel()
        val currentLive = _telemetryState.value as? TelemetryUiState.Live
        if (currentLive == null || currentLive.snapshot.hostId != host.id) {
            _telemetryState.value = TelemetryUiState.Loading
        }
        if (paused) return

        pollingJob = viewModelScope.launch {
            while (isActive) {
                pollOnceInternal(host)
                delay(intervalSec * 1000L)
            }
        }
    }

    private suspend fun pollOnceInternal(host: ComputerHost) {
        val result = repository.pollHost(host)
        result.fold(
            onSuccess = { snapshot ->
                _telemetryState.value = TelemetryUiState.Live(
                    snapshot = snapshot,
                    isStale = false,
                    lastError = null,
                )
            },
            onFailure = { error ->
                val existing = _telemetryState.value as? TelemetryUiState.Live
                if (existing != null && existing.snapshot.hostId == host.id) {
                    _telemetryState.value = existing.copy(
                        isStale = true,
                        lastError = error.message ?: "Connection interrupted",
                    )
                } else {
                    _telemetryState.value = TelemetryUiState.Error(
                        host = host,
                        message = error.message ?: "Unable to reach ${host.host}:${host.port}",
                        details = "Protocol: ${host.protocol.displayName} • Endpoint: ${host.endpointLabel}",
                    )
                }
            },
        )
    }

    fun refreshNow() {
        viewModelScope.launch {
            pollOnceInternal(activeHost.value)
        }
    }

    fun togglePollingPaused() {
        _isPollingPaused.value = !_isPollingPaused.value
    }

    fun selectHost(hostId: String) {
        viewModelScope.launch {
            repository.setActiveHostId(hostId)
        }
    }

    fun saveRemoteHost(
        existingId: String?,
        name: String,
        hostAddress: String,
        port: Int,
        useHttps: Boolean,
        protocol: TelemetryProtocol,
        apiToken: String,
        selectImmediately: Boolean = true,
    ) {
        val id = existingId ?: UUID.randomUUID().toString()
        val host = ComputerHost(
            id = id,
            name = name.trim().ifBlank { hostAddress.trim() },
            host = hostAddress.trim(),
            port = port.coerceIn(1, 65535),
            useHttps = useHttps,
            protocol = protocol,
            apiToken = apiToken.trim(),
            isLocal = false,
        )
        viewModelScope.launch {
            repository.saveHost(host)
            if (selectImmediately) {
                repository.setActiveHostId(id)
            }
        }
    }

    fun deleteRemoteHost(hostId: String) {
        viewModelScope.launch {
            if (activeHost.value.id == hostId) {
                repository.setActiveHostId(ComputerHost.LOCAL_HOST_ID)
            }
            repository.deleteHost(hostId)
        }
    }

    fun testHostConnection(
        hostAddress: String,
        port: Int,
        useHttps: Boolean,
        protocol: TelemetryProtocol,
        apiToken: String,
    ) {
        val tempHost = ComputerHost(
            id = "probe",
            name = hostAddress.trim(),
            host = hostAddress.trim(),
            port = port.coerceIn(1, 65535),
            useHttps = useHttps,
            protocol = protocol,
            apiToken = apiToken.trim(),
        )
        _connectionTestState.value = ConnectionTestState.Testing
        viewModelScope.launch {
            _connectionTestState.value = repository.testConnection(tempHost)
        }
    }

    fun resetConnectionTest() {
        _connectionTestState.value = ConnectionTestState.Idle
    }

    fun setRefreshInterval(seconds: Int) = viewModelScope.launch { repository.setRefreshInterval(seconds) }
    fun setTempUnit(unit: TempUnit) = viewModelScope.launch { repository.setTempUnit(unit) }
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { repository.setThemeMode(mode) }
    fun setCpuAlertThreshold(percent: Int) = viewModelScope.launch { repository.setCpuAlertThreshold(percent) }
    fun setRamAlertThreshold(percent: Int) = viewModelScope.launch { repository.setRamAlertThreshold(percent) }
    fun setTempAlertThreshold(celsius: Int) = viewModelScope.launch { repository.setTempAlertThreshold(celsius) }
    fun clearHistory() = viewModelScope.launch { repository.clearAllHistory() }
}
