package com.example.data.repository

import com.example.data.local.ComputerHostDao
import com.example.data.local.ComputerHostEntity
import com.example.data.local.PreferencesRepository
import com.example.data.local.TelemetrySampleDao
import com.example.data.local.TelemetrySampleEntity
import com.example.data.telemetry.LocalDeviceTelemetryProvider
import com.example.data.telemetry.RemotePcTelemetryClient
import com.example.model.AppPreferences
import com.example.model.ComputerHost
import com.example.model.ConnectionTestState
import com.example.model.HistoryPoint
import com.example.model.SystemTelemetrySnapshot
import com.example.model.TelemetryProtocol
import com.example.model.TempUnit
import com.example.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RigPulseRepository(
    private val hostDao: ComputerHostDao,
    private val sampleDao: TelemetrySampleDao,
    private val preferencesRepository: PreferencesRepository,
    private val localProvider: LocalDeviceTelemetryProvider,
    private val remoteClient: RemotePcTelemetryClient,
) {
    val preferences: Flow<AppPreferences> = preferencesRepository.preferencesFlow

    val savedRemoteHosts: Flow<List<ComputerHost>> =
        hostDao.observeAllHosts().map { list -> list.map { it.toDomain() } }

    fun observeHistory(hostId: String, limit: Int = 50): Flow<List<HistoryPoint>> =
        sampleDao.observeRecentSamples(hostId, limit).map { rows ->
            rows.asReversed().map { it.toDomain() }
        }

    suspend fun pollHost(host: ComputerHost): Result<SystemTelemetrySnapshot> {
        val result = if (host.isLocal) {
            runCatching { localProvider.sample() }
        } else {
            remoteClient.fetchTelemetry(host)
        }

        result.onSuccess { snapshot ->
            sampleDao.insertSample(
                TelemetrySampleEntity(
                    hostId = snapshot.hostId,
                    timestampMs = snapshot.timestampMs,
                    cpuPercent = snapshot.cpu.usagePercent,
                    ramPercent = snapshot.memory.usagePercent,
                    gpuPercent = snapshot.gpu?.usagePercent,
                    cpuTempC = snapshot.cpu.temperatureC ?: snapshot.gpu?.temperatureC,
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
        return result
    }

    suspend fun testConnection(host: ComputerHost): ConnectionTestState =
        remoteClient.testConnection(host)

    suspend fun saveHost(host: ComputerHost) {
        hostDao.upsertHost(ComputerHostEntity.fromDomain(host))
    }

    suspend fun deleteHost(hostId: String) {
        hostDao.deleteHostById(hostId)
        sampleDao.clearForHost(hostId)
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
}
