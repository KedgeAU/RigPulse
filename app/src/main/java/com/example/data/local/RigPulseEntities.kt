package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.model.ComputerHost
import com.example.model.DevicePlatform
import com.example.model.HistoryPoint
import com.example.model.RemoteDesktopProtocol
import com.example.model.RouteMode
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
    @ColumnInfo(defaultValue = "") val localHost: String = "",
    @ColumnInfo(defaultValue = "") val tailscaleHost: String = "",
    @ColumnInfo(defaultValue = "AUTO_LOCAL_FIRST") val routeMode: String = RouteMode.AUTO_LOCAL_FIRST.name,
    @ColumnInfo(defaultValue = "") val sshUser: String = "",
    @ColumnInfo(defaultValue = "22") val sshPort: Int = 22,
    @ColumnInfo(defaultValue = "NONE") val remoteDesktopProtocol: String = RemoteDesktopProtocol.NONE.name,
    val remoteDesktopPort: Int? = null,
    @ColumnInfo(defaultValue = "") val webAppUrl: String = "",
    @ColumnInfo(defaultValue = "UNKNOWN") val platform: String = DevicePlatform.UNKNOWN.name,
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
        localHost = localHost,
        tailscaleHost = tailscaleHost,
        routeMode = RouteMode.fromName(routeMode),
        sshUser = sshUser,
        sshPort = sshPort,
        remoteDesktopProtocol = RemoteDesktopProtocol.fromName(remoteDesktopProtocol),
        remoteDesktopPort = remoteDesktopPort,
        webAppUrl = webAppUrl,
        platform = DevicePlatform.fromName(platform),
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
            localHost = domain.localHost,
            tailscaleHost = domain.tailscaleHost,
            routeMode = domain.routeMode.name,
            sshUser = domain.sshUser,
            sshPort = domain.sshPort,
            remoteDesktopProtocol = domain.remoteDesktopProtocol.name,
            remoteDesktopPort = domain.remoteDesktopPort,
            webAppUrl = domain.webAppUrl,
            platform = domain.platform.name,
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
