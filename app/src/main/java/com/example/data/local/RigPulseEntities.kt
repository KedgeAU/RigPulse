package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.model.ComputerHost
import com.example.model.HistoryPoint
import com.example.model.TelemetryProtocol

@Entity(tableName = "computer_hosts")
data class ComputerHostEntity(
    @PrimaryKey val id: String,
    val name: String,
    val host: String,
    val port: Int,
    val useHttps: Boolean,
    val protocol: String,
    val apiToken: String,
    val lastSeenEpochMs: Long,
    val lastKnownOs: String,
    val lastKnownCpu: String,
) {
    fun toDomain(): ComputerHost = ComputerHost(
        id = id,
        name = name,
        host = host,
        port = port,
        useHttps = useHttps,
        protocol = TelemetryProtocol.fromName(protocol),
        apiToken = apiToken,
        isLocal = false,
        lastSeenEpochMs = lastSeenEpochMs,
        lastKnownOs = lastKnownOs,
        lastKnownCpu = lastKnownCpu,
    )

    companion object {
        fun fromDomain(domain: ComputerHost): ComputerHostEntity = ComputerHostEntity(
            id = domain.id,
            name = domain.name,
            host = domain.host,
            port = domain.port,
            useHttps = domain.useHttps,
            protocol = domain.protocol.name,
            apiToken = domain.apiToken,
            lastSeenEpochMs = domain.lastSeenEpochMs,
            lastKnownOs = domain.lastKnownOs,
            lastKnownCpu = domain.lastKnownCpu,
        )
    }
}

@Entity(
    tableName = "telemetry_samples",
    indices = [Index(value = ["hostId", "timestampMs"])],
)
data class TelemetrySampleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val hostId: String,
    val timestampMs: Long,
    val cpuPercent: Float,
    val ramPercent: Float,
    val gpuPercent: Float?,
    val cpuTempC: Float?,
    val netRxKbps: Float,
    val netTxKbps: Float,
) {
    fun toDomain(): HistoryPoint = HistoryPoint(
        timestampMs = timestampMs,
        cpuPercent = cpuPercent,
        ramPercent = ramPercent,
        gpuPercent = gpuPercent,
        cpuTempC = cpuTempC,
        netRxKbps = netRxKbps,
        netTxKbps = netTxKbps,
    )
}
