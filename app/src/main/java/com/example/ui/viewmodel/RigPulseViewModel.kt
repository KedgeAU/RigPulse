package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.PreferencesRepository
import com.example.data.local.RigPulseDatabase
import com.example.data.repository.RigPulseRepository
import com.example.data.telemetry.LocalDeviceTelemetryProvider
import com.example.data.telemetry.RemotePcTelemetryClient
import com.example.data.telemetry.TerminalHubPushScheduler
import com.example.data.telemetry.TerminalHubPushSender
import com.example.data.wear.WearFleetSyncPublisher
import com.example.model.AppPreferences
import com.example.model.ComputerHost
import com.example.model.ConnectionTestState
import com.example.model.DevicePlatform
import com.example.model.HistoryPoint
import com.example.model.HostConnectionStatus
import com.example.model.RouteMode
import com.example.model.SystemTelemetrySnapshot
import com.example.model.TelemetryProtocol
import com.example.model.TelemetryUiState
import com.example.model.TempUnit
import com.example.model.ThemeMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class RigPulseViewModel(application: Application) : AndroidViewModel(application) {

    private val database = RigPulseDatabase.getInstance(application)
    private val wearSyncPublisher = WearFleetSyncPublisher(application)
    private val terminalHubPushSender = TerminalHubPushSender(application)
    private var lastTerminalHubPushMs = 0L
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

    val hostStatuses: StateFlow<Map<String, HostConnectionStatus>> = repository.hostStatuses
    val latestSnapshots: StateFlow<Map<String, SystemTelemetrySnapshot>> = repository.latestSnapshots

    private val _isProbingConnections = MutableStateFlow(false)
    val isProbingConnections: StateFlow<Boolean> = _isProbingConnections.asStateFlow()

    private val _telemetryState = MutableStateFlow<TelemetryUiState>(TelemetryUiState.Loading)
    val telemetryState: StateFlow<TelemetryUiState> = _telemetryState.asStateFlow()

    private val _isPollingPaused = MutableStateFlow(false)
    val isPollingPaused: StateFlow<Boolean> = _isPollingPaused.asStateFlow()

    private val _connectionTestState = MutableStateFlow<ConnectionTestState>(ConnectionTestState.Idle)
    val connectionTestState: StateFlow<ConnectionTestState> = _connectionTestState.asStateFlow()

    private var pollingJob: Job? = null
    private var fleetPollingJob: Job? = null
    private var connectionProbeJob: Job? = null
    private var wearPublishJob: Job? = null

    init {
        viewModelScope.launch {
            combine(activeHost, preferences, _isPollingPaused) { host, prefs, paused ->
                Triple(host, prefs.refreshIntervalSec, paused)
            }.collect { (host, intervalSec, paused) ->
                restartPollingLoop(host, intervalSec, paused)
            }
        }
        viewModelScope.launch {
            combine(allHosts, preferences, _isPollingPaused) { hosts, prefs, paused ->
                Triple(hosts, prefs.refreshIntervalSec, paused)
            }.collect { (hosts, intervalSec, paused) ->
                restartFleetPollingLoop(hosts, intervalSec, paused)
            }
        }
        viewModelScope.launch {
            remoteHosts.collect { hosts ->
                probeHostsInternal(hosts)
            }
        }
        viewModelScope.launch {
            combine(
                allHosts,
                hostStatuses,
                latestSnapshots,
                preferences.map { it.themeMode }.distinctUntilChanged(),
            ) { hosts, statuses, snapshots, themeMode ->
                listOf(hosts, statuses, snapshots, themeMode)
            }.collect { combined ->
                @Suppress("UNCHECKED_CAST")
                val hosts = combined[0] as List<ComputerHost>
                @Suppress("UNCHECKED_CAST")
                val statuses = combined[1] as Map<String, HostConnectionStatus>
                @Suppress("UNCHECKED_CAST")
                val snapshots = combined[2] as Map<String, SystemTelemetrySnapshot>
                val themeMode = combined[3] as ThemeMode
                if (snapshots.isNotEmpty()) {
                    wearPublishJob?.cancel()
                    wearPublishJob = viewModelScope.launch {
                        delay(400L)
                        val themeName = if (themeMode == ThemeMode.BASALT) "basalt" else "tokyo_storm"
                        wearSyncPublisher.publishFleetSnapshot(hosts, statuses, snapshots, themeName = themeName)
                    }
                }
            }
        }
        viewModelScope.launch {
            preferences
                .map { Triple(it.terminalHubPushEnabled, it.terminalHubBaseUrl, it.terminalHubPushToken) }
                .distinctUntilChanged()
                .collect { (enabled, baseUrl, token) ->
                    TerminalHubPushScheduler.syncSchedule(getApplication(), enabled, baseUrl)
                    if (enabled && baseUrl.isNotBlank()) {
                        triggerTerminalHubPushInternal(baseUrl, token, force = false)
                    }
                }
        }
    }

    fun refreshConnectionStatuses() {
        probeHostsInternal(remoteHosts.value)
    }

    private fun probeHostsInternal(hosts: List<ComputerHost>) {
        connectionProbeJob?.cancel()
        if (hosts.isEmpty()) {
            _isProbingConnections.value = false
            return
        }
        connectionProbeJob = viewModelScope.launch {
            _isProbingConnections.value = true
            try {
                coroutineScope {
                    hosts.map { host ->
                        async { repository.probeHostStatus(host) }
                    }.awaitAll()
                }
            } finally {
                _isProbingConnections.value = false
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

    private fun restartFleetPollingLoop(hosts: List<ComputerHost>, intervalSec: Int, paused: Boolean) {
        fleetPollingJob?.cancel()
        if (paused || hosts.isEmpty()) return
        val fleetIntervalMs = (intervalSec.coerceAtLeast(2) * 2L).coerceAtLeast(5L) * 1000L
        fleetPollingJob = viewModelScope.launch {
            while (isActive) {
                pollFleetSnapshotsInternal(hosts)
                delay(fleetIntervalMs)
            }
        }
    }

    private suspend fun pollFleetSnapshotsInternal(hosts: List<ComputerHost>) {
        val currentActiveId = activeHost.value.id
        val otherHosts = hosts.filter { it.id != currentActiveId }
        if (otherHosts.isEmpty()) return
        coroutineScope {
            otherHosts.map { host ->
                async { repository.pollHost(host) }
            }.awaitAll()
        }
    }

    fun refreshNow() {
        viewModelScope.launch {
            pollOnceInternal(activeHost.value)
            pollFleetSnapshotsInternal(allHosts.value)
            val prefs = preferences.value
            if (prefs.terminalHubPushEnabled && prefs.terminalHubBaseUrl.isNotBlank()) {
                triggerTerminalHubPushInternal(
                    baseUrl = prefs.terminalHubBaseUrl,
                    pushToken = prefs.terminalHubPushToken,
                    force = false,
                )
            }
        }
    }

    private fun triggerTerminalHubPushInternal(baseUrl: String, pushToken: String, force: Boolean) {
        val now = System.currentTimeMillis()
        if (!force && (now - lastTerminalHubPushMs) < 10_000L) return
        lastTerminalHubPushMs = now
        viewModelScope.launch {
            terminalHubPushSender.pushNow(baseUrl, pushToken)
        }
    }

    fun saveTerminalHubPushConfig(enabled: Boolean, baseUrl: String, pushToken: String) {
        val cleanUrl = baseUrl.trim()
        val cleanToken = pushToken.trim()
        viewModelScope.launch {
            repository.setTerminalHubPushConfig(enabled, cleanUrl, cleanToken)
            TerminalHubPushScheduler.syncSchedule(getApplication(), enabled, cleanUrl)
            if (enabled && cleanUrl.isNotBlank()) {
                triggerTerminalHubPushInternal(cleanUrl, cleanToken, force = true)
            }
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
        localHost: String = "",
        tailscaleHost: String = "",
        routeMode: RouteMode = RouteMode.AUTO_LOCAL_FIRST,
        sshUser: String = "",
        sshPort: Int = 22,
        webAppUrl: String = "",
        platform: DevicePlatform = DevicePlatform.UNKNOWN,
        selectImmediately: Boolean = true,
    ) {
        val id = existingId ?: UUID.randomUUID().toString()
        val cleanLocal = localHost.trim()
        val cleanTailscale = tailscaleHost.trim()
        val effectiveHost = hostAddress.trim().ifBlank {
            cleanLocal.ifBlank { cleanTailscale }
        }
        val existing = existingId?.let { targetId -> remoteHosts.value.firstOrNull { it.id == targetId } }
        val host = ComputerHost(
            id = id,
            name = name.trim().ifBlank { effectiveHost },
            host = effectiveHost,
            port = port.coerceIn(1, 65535),
            useHttps = useHttps,
            protocol = protocol,
            apiToken = apiToken.trim(),
            isLocal = false,
            lastSeenEpochMs = existing?.lastSeenEpochMs ?: 0L,
            lastKnownOs = existing?.lastKnownOs ?: "",
            lastKnownCpu = existing?.lastKnownCpu ?: "",
            localHost = cleanLocal.ifBlank { if (cleanTailscale.isBlank()) effectiveHost else "" },
            tailscaleHost = cleanTailscale,
            routeMode = routeMode,
            sshUser = sshUser.trim(),
            sshPort = sshPort.coerceIn(1, 65535),
            webAppUrl = webAppUrl.trim(),
            platform = platform,
        )
        viewModelScope.launch {
            repository.saveHost(host)
            if (selectImmediately) {
                repository.setActiveHostId(id)
            }
        }
    }

    fun updateHostRouteMode(hostId: String, routeMode: RouteMode) {
        viewModelScope.launch {
            repository.updateHostRouteMode(hostId, routeMode)
            val updated = remoteHosts.value.firstOrNull { it.id == hostId }?.copy(routeMode = routeMode)
            if (updated != null) {
                repository.probeHostStatus(updated)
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
        localHost: String = "",
        tailscaleHost: String = "",
        routeMode: RouteMode = RouteMode.AUTO_LOCAL_FIRST,
    ) {
        val cleanLocal = localHost.trim()
        val cleanTailscale = tailscaleHost.trim()
        val effectiveHost = hostAddress.trim().ifBlank { cleanLocal.ifBlank { cleanTailscale } }
        val tempHost = ComputerHost(
            id = "probe",
            name = effectiveHost,
            host = effectiveHost,
            port = port.coerceIn(1, 65535),
            useHttps = useHttps,
            protocol = protocol,
            apiToken = apiToken.trim(),
            localHost = cleanLocal,
            tailscaleHost = cleanTailscale,
            routeMode = routeMode,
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
