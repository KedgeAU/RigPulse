package com.example.data.repository

import com.example.data.local.ComputerHostDao
import com.example.data.local.ComputerHostEntity
import com.example.data.local.PreferencesRepository
import com.example.data.local.TelemetrySampleDao
import com.example.data.local.TelemetrySampleEntity
import com.example.data.telemetry.HostRouteResolver
import com.example.data.telemetry.LocalDeviceTelemetryProvider
import com.example.data.telemetry.RemotePcTelemetryClient
import com.example.model.ActiveRoute
import com.example.model.AppPreferences
import com.example.model.ComputerHost
import com.example.model.ConnectionTestState
import com.example.model.HistoryPoint
import com.example.model.HostConnectionStatus
import com.example.model.RouteMode
import com.example.model.SystemTelemetrySnapshot
import com.example.model.TelemetryProtocol
import com.example.model.TempUnit
import com.example.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.io.IOException

class RigPulseRepository(
    private val hostDao: ComputerHostDao,
    private val sampleDao: TelemetrySampleDao,
    private val preferencesRepository: PreferencesRepository,
    private val localProvider: LocalDeviceTelemetryProvider,
    private val remoteClient: RemotePcTelemetryClient,
    private val routeResolver: HostRouteResolver = HostRouteResolver(),
) {
    val preferences: Flow<AppPreferences> = preferencesRepository.preferencesFlow

    val savedRemoteHosts: Flow<List<ComputerHost>> =
        hostDao.observeAllHosts().map { list -> list.map { it.toDomain() } }

    private val _hostStatuses = MutableStateFlow(
        mapOf(
            ComputerHost.LOCAL_HOST_ID to HostConnectionStatus(
                isOnline = true,
                activeRoute = ActiveRoute.LOCAL_DEVICE,
                resolvedHost = "localhost",
            ),
        ),
    )
    val hostStatuses: StateFlow<Map<String, HostConnectionStatus>> = _hostStatuses.asStateFlow()

    private val _latestSnapshots = MutableStateFlow<Map<String, SystemTelemetrySnapshot>>(emptyMap())
    val latestSnapshots: StateFlow<Map<String, SystemTelemetrySnapshot>> = _latestSnapshots.asStateFlow()

    fun observeHistory(hostId: String, limit: Int = 50): Flow<List<HistoryPoint>> =
        sampleDao.observeRecentSamples(hostId, limit).map { rows ->
            rows.asReversed().map { it.toDomain() }
        }

    suspend fun pollHost(host: ComputerHost): Result<SystemTelemetrySnapshot> {
        if (host.isLocal) {
            val result = runCatching { localProvider.sample() }
            result.onSuccess { snapshot ->
                recordSampleAndMetadata(host, snapshot)
                _latestSnapshots.update { current -> current + (host.id to snapshot) }
                updateHostStatus(
                    hostId = host.id,
                    status = HostConnectionStatus(
                        isOnline = true,
                        activeRoute = ActiveRoute.LOCAL_DEVICE,
                        resolvedHost = "localhost",
                        latencyMs = snapshot.latencyMs,
                        checkedAtMs = snapshot.timestampMs,
                    ),
                )
            }
            return result
        }

        val resolved = routeResolver.resolve(host)
            ?: return Result.failure<SystemTelemetrySnapshot>(
                IOException("No ${host.routeMode.label} address configured for ${host.name}"),
            ).also {
                updateHostStatus(
                    hostId = host.id,
                    status = HostConnectionStatus(
                        isOnline = false,
                        activeRoute = null,
                        resolvedHost = null,
                        checkedAtMs = System.currentTimeMillis(),
                    ),
                )
            }

        var activeRoute = resolved.activeRoute
        var activeAddress = resolved.hostAddress
        var result = remoteClient.fetchTelemetry(host.copy(host = activeAddress))

        if (result.isFailure) {
            val fallback = routeResolver.fallbackHostFor(host, activeRoute)
            if (fallback != null && fallback.hostAddress != activeAddress) {
                val fallbackResult = remoteClient.fetchTelemetry(host.copy(host = fallback.hostAddress))
                if (fallbackResult.isSuccess) {
                    activeRoute = fallback.activeRoute
                    activeAddress = fallback.hostAddress
                    result = fallbackResult
                }
            }
        }

        result.fold(
            onSuccess = { snapshot ->
                recordSampleAndMetadata(host, snapshot)
                _latestSnapshots.update { current -> current + (host.id to snapshot) }
                updateHostStatus(
                    hostId = host.id,
                    status = HostConnectionStatus(
                        isOnline = true,
                        activeRoute = activeRoute,
                        resolvedHost = activeAddress,
                        latencyMs = snapshot.latencyMs,
                        checkedAtMs = snapshot.timestampMs,
                    ),
                )
            },
            onFailure = {
                updateHostStatus(
                    hostId = host.id,
                    status = HostConnectionStatus(
                        isOnline = false,
                        activeRoute = activeRoute,
                        resolvedHost = activeAddress,
                        checkedAtMs = System.currentTimeMillis(),
                    ),
                )
            },
        )
        return result
    }

    suspend fun probeHostStatus(host: ComputerHost): HostConnectionStatus {
        val now = System.currentTimeMillis()
        if (host.isLocal) {
            val status = HostConnectionStatus(
                isOnline = true,
                activeRoute = ActiveRoute.LOCAL_DEVICE,
                resolvedHost = "localhost",
                checkedAtMs = now,
            )
            updateHostStatus(host.id, status)
            return status
        }

        val resolved = routeResolver.resolve(host)
        val status = if (resolved == null) {
            HostConnectionStatus(
                isOnline = false,
                activeRoute = null,
                resolvedHost = null,
                checkedAtMs = now,
            )
        } else {
            HostConnectionStatus(
                isOnline = resolved.isReachable,
                activeRoute = resolved.activeRoute,
                resolvedHost = resolved.hostAddress,
                checkedAtMs = now,
            )
        }
        updateHostStatus(host.id, status)
        return status
    }

    private suspend fun recordSampleAndMetadata(host: ComputerHost, snapshot: SystemTelemetrySnapshot) {
        sampleDao.insertSample(
            TelemetrySampleEntity(
                hostId = snapshot.hostId,
                timestampMs = snapshot.timestampMs,
                cpuPercent = snapshot.cpu.usagePercent,
                ramPercent = snapshot.memory.usagePercent,
                gpuPercent = snapshot.gpu?.usagePercent,
                cpuTempC = snapshot.cpuTempC ?: snapshot.cpu.temperatureC,
                batteryTempC = snapshot.batteryTempC,
                netRxKbps = (snapshot.network?.rxBytesPerSec ?: 0L) / 1024f,
                netTxKbps = (snapshot.network?.txBytesPerSec ?: 0L) / 1024f,
            ),
        )
        sampleDao.trimHistoryForHost(snapshot.hostId, keepCount = 120)

        if (!host.isLocal) {
            val shouldPinRigPulseAgent =
                host.protocol == TelemetryProtocol.AUTO &&
                    snapshot.specs.detectedProtocol.contains("RigPulse", ignoreCase = true)
            if (shouldPinRigPulseAgent) {
                hostDao.updateHostMetadataAndPinProtocol(
                    id = host.id,
                    lastSeen = snapshot.timestampMs,
                    osName = snapshot.specs.osName,
                    cpuModel = snapshot.cpu.modelName,
                    protocol = TelemetryProtocol.RIGPULSE_AGENT.name,
                )
            } else {
                hostDao.updateHostMetadata(
                    id = host.id,
                    lastSeen = snapshot.timestampMs,
                    osName = snapshot.specs.osName,
                    cpuModel = snapshot.cpu.modelName,
                )
            }
        }
    }

    private fun updateHostStatus(hostId: String, status: HostConnectionStatus) {
        _hostStatuses.update { current -> current + (hostId to status) }
    }

    suspend fun testConnection(host: ComputerHost): ConnectionTestState {
        val resolved = routeResolver.resolve(host)
            ?: return ConnectionTestState.Failure(
                reason = "No ${host.routeMode.label} address configured",
            )
        val primary = remoteClient.testConnection(host.copy(host = resolved.hostAddress))
        if (primary is ConnectionTestState.Success) return primary
        val fallback = routeResolver.fallbackHostFor(host, resolved.activeRoute)
        if (fallback != null && fallback.hostAddress != resolved.hostAddress) {
            val secondary = remoteClient.testConnection(host.copy(host = fallback.hostAddress))
            if (secondary is ConnectionTestState.Success) return secondary
        }
        return primary
    }

    suspend fun saveHost(host: ComputerHost) {
        hostDao.upsertHost(ComputerHostEntity.fromDomain(host))
    }

    suspend fun updateHostRouteMode(hostId: String, routeMode: RouteMode) {
        hostDao.updateRouteMode(hostId, routeMode.name)
    }

    suspend fun deleteHost(hostId: String) {
        hostDao.deleteHostById(hostId)
        sampleDao.clearForHost(hostId)
        _hostStatuses.update { current -> current - hostId }
        _latestSnapshots.update { current -> current - hostId }
    }

    suspend fun clearAllHistory() {
        sampleDao.clearAll()
    }

    suspend fun setActiveHostId(hostId: String) = preferencesRepository.setActiveHostId(hostId)
    suspend fun setRefreshInterval(seconds: Int) = preferencesRepository.setRefreshInterval(seconds)
    suspend fun setTempUnit(unit: TempUnit) = preferencesRepository.setTempUnit(unit)
    suspend fun setThemeMode(mode: ThemeMode) = preferencesRepository.setThemeMode(mode)
    suspend fun setCpuAlertThreshold(percent: Int) = preferencesRepository.setCpuAlertThreshold(percent)
    suspend fun setRamAlertThreshold(percent: Int) = preferencesRepository.setRamAlertThreshold(percent)
    suspend fun setTempAlertThreshold(celsius: Int) = preferencesRepository.setTempAlertThreshold(celsius)
    suspend fun setTerminalHubPushConfig(enabled: Boolean, baseUrl: String, pushToken: String) =
        preferencesRepository.setTerminalHubPushConfig(enabled, baseUrl, pushToken)
}
