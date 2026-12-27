package com.example.model

enum class TelemetryProtocol(
    val displayName: String,
    val defaultPort: Int,
    val shortBadge: String,
    val description: String,
) {
    AUTO(
        displayName = "Auto-Detect",
        defaultPort = 8765,
        shortBadge = "AUTO",
        description = "Probes RigPulse Agent, Glances, LibreHardwareMonitor, and Netdata",
    ),
    RIGPULSE_AGENT(
        displayName = "RigPulse Agent",
        defaultPort = 8765,
        shortBadge = "AGENT",
        description = "Lightweight Python 3 script for Windows, macOS & Linux (/stats)",
    ),
    LIBRE_HARDWARE_MONITOR(
        displayName = "LibreHardwareMonitor",
        defaultPort = 8085,
        shortBadge = "LHM",
        description = "Windows hardware sensor web server (/data.json)",
    ),
    GLANCES(
        displayName = "Glances API",
        defaultPort = 61208,
        shortBadge = "GLANCES",
        description = "Cross-platform system monitor REST API (/api/4/all)",
    ),
    NETDATA(
        displayName = "Netdata API",
        defaultPort = 19999,
        shortBadge = "NETDATA",
        description = "High-resolution Linux/macOS telemetry server (/api/v1)",
    );

    companion object {
        fun fromName(value: String): TelemetryProtocol =
            entries.firstOrNull { it.name == value } ?: AUTO
    }
}

enum class TempUnit(val symbol: String) {
    CELSIUS("°C"),
    FAHRENHEIT("°F");

    fun format(celsius: Float?): String {
        if (celsius == null || celsius.isNaN()) return "--"
        val converted = if (this == CELSIUS) celsius else (celsius * 9f / 5f) + 32f
        return String.format("%.1f%s", converted, symbol)
    }

    companion object {
        fun fromName(value: String): TempUnit =
            entries.firstOrNull { it.name == value } ?: CELSIUS
    }
}

enum class ThemeMode(val label: String) {
    DARK("Tokyo Storm"),
    LIGHT("Lab Light"),
    SYSTEM("System");

    companion object {
        fun fromName(value: String): ThemeMode =
            entries.firstOrNull { it.name == value } ?: DARK
    }
}

enum class RouteMode(val label: String, val shortLabel: String) {
    AUTO_LOCAL_FIRST("Auto (Local first)", "Auto"),
    LOCAL_ONLY("Local Only", "Local"),
    TAILSCALE_ONLY("Tailscale Only", "Tailscale");

    companion object {
        fun fromName(value: String): RouteMode =
            entries.firstOrNull { it.name == value } ?: AUTO_LOCAL_FIRST
    }
}

enum class ActiveRoute(val label: String) {
    LAN("LAN"),
    TAILSCALE("Tailscale"),
    LOCAL_DEVICE("Local");
}

enum class RemoteDesktopProtocol(val displayName: String, val defaultPort: Int) {
    NONE("None", 0),
    VNC("VNC", 5900),
    RDP("RDP", 3389);

    companion object {
        fun fromName(value: String): RemoteDesktopProtocol =
            entries.firstOrNull { it.name == value } ?: NONE
    }
}

enum class DevicePlatform(val displayName: String) {
    UNKNOWN("Auto"),
    WINDOWS("Windows"),
    MACOS("macOS"),
    LINUX("Linux"),
    ANDROID("Android");

    companion object {
        fun fromName(value: String): DevicePlatform =
            entries.firstOrNull { it.name == value } ?: UNKNOWN
    }
}

data class HostConnectionStatus(
    val isOnline: Boolean = false,
    val activeRoute: ActiveRoute? = null,
    val resolvedHost: String? = null,
    val latencyMs: Long? = null,
    val checkedAtMs: Long = 0L,
)

data class ComputerHost(
    val id: String,
    val name: String,
    val host: String,
    val port: Int,
    val useHttps: Boolean = false,
    val protocol: TelemetryProtocol = TelemetryProtocol.AUTO,
    val apiToken: String = "",
    val isLocal: Boolean = false,
    val lastSeenEpochMs: Long = 0L,
    val lastKnownOs: String = "",
    val lastKnownCpu: String = "",
    val localHost: String = "",
    val tailscaleHost: String = "",
    val routeMode: RouteMode = RouteMode.AUTO_LOCAL_FIRST,
    val sshUser: String = "",
    val sshPort: Int = 22,
    val remoteDesktopProtocol: RemoteDesktopProtocol = RemoteDesktopProtocol.NONE,
    val remoteDesktopPort: Int? = null,
    val webAppUrl: String = "",
    val platform: DevicePlatform = DevicePlatform.UNKNOWN,
) {
    val effectiveLocalHost: String
        get() = localHost.trim().ifBlank {
            if (tailscaleHost.isBlank()) host.trim() else ""
        }

    val effectiveTailscaleHost: String
        get() = tailscaleHost.trim()

    val resolvedPlatform: DevicePlatform
        get() {
            if (isLocal) return DevicePlatform.ANDROID
            if (platform != DevicePlatform.UNKNOWN) return platform
            val os = lastKnownOs.lowercase()
            return when {
                os.contains("mac") || os.contains("darwin") || os.contains("os x") -> DevicePlatform.MACOS
                os.contains("win") -> DevicePlatform.WINDOWS
                os.contains("android") -> DevicePlatform.ANDROID
                os.contains("linux") || os.contains("ubuntu") || os.contains("debian") || os.contains("fedora") || os.contains("arch") -> DevicePlatform.LINUX
                else -> DevicePlatform.UNKNOWN
            }
        }

    val primaryDisplayHost: String
        get() = when {
            isLocal -> "localhost"
            routeMode == RouteMode.TAILSCALE_ONLY && effectiveTailscaleHost.isNotBlank() -> effectiveTailscaleHost
            effectiveLocalHost.isNotBlank() -> effectiveLocalHost
            effectiveTailscaleHost.isNotBlank() -> effectiveTailscaleHost
            else -> host.trim()
        }

    val endpointLabel: String
        get() = if (isLocal) "On-device sensors" else "${if (useHttps) "https" else "http"}://$primaryDisplayHost:$port"

    companion object {
        const val LOCAL_HOST_ID = "local_device"

        fun localDevice(): ComputerHost = ComputerHost(
            id = LOCAL_HOST_ID,
            name = "This Device",
            host = "localhost",
            port = 0,
            isLocal = true,
            platform = DevicePlatform.ANDROID,
        )
    }
}

data class CpuStats(
    val modelName: String,
    val usagePercent: Float,
    val physicalCores: Int,
    val logicalCores: Int,
    val currentClockMhz: Float? = null,
    val maxClockMhz: Float? = null,
    val temperatureC: Float? = null,
    val powerWatts: Float? = null,
    val perCoreUsage: List<Float> = emptyList(),
    val architecture: String = "",
)

data class MemoryStats(
    val usedBytes: Long,
    val totalBytes: Long,
    val availableBytes: Long,
    val swapUsedBytes: Long = 0L,
    val swapTotalBytes: Long = 0L,
) {
    val usagePercent: Float
        get() = if (totalBytes > 0L) ((usedBytes.toDouble() / totalBytes.toDouble()) * 100.0).toFloat().coerceIn(0f, 100f) else 0f

    val swapUsagePercent: Float
        get() = if (swapTotalBytes > 0L) ((swapUsedBytes.toDouble() / swapTotalBytes.toDouble()) * 100.0).toFloat().coerceIn(0f, 100f) else 0f
}

data class GpuStats(
    val name: String,
    val usagePercent: Float? = null,
    val temperatureC: Float? = null,
    val vramUsedBytes: Long? = null,
    val vramTotalBytes: Long? = null,
    val coreClockMhz: Float? = null,
    val fanRpm: Int? = null,
    val powerWatts: Float? = null,
) {
    val vramUsagePercent: Float?
        get() = if (vramUsedBytes != null && vramTotalBytes != null && vramTotalBytes > 0L) {
            ((vramUsedBytes.toDouble() / vramTotalBytes.toDouble()) * 100.0).toFloat().coerceIn(0f, 100f)
        } else null
}

data class StorageVolume(
    val name: String,
    val mountPoint: String,
    val fileSystem: String = "",
    val usedBytes: Long,
    val totalBytes: Long,
    val temperatureC: Float? = null,
) {
    val freeBytes: Long get() = (totalBytes - usedBytes).coerceAtLeast(0L)
    val usagePercent: Float
        get() = if (totalBytes > 0L) ((usedBytes.toDouble() / totalBytes.toDouble()) * 100.0).toFloat().coerceIn(0f, 100f) else 0f
}

data class NetworkStats(
    val interfaceName: String,
    val ipAddress: String = "",
    val rxBytesPerSec: Long = 0L,
    val txBytesPerSec: Long = 0L,
    val linkSpeedMbps: Int? = null,
)

data class SensorReading(
    val label: String,
    val value: String,
    val category: String,
    val isWarning: Boolean = false,
)

data class ProcessInfo(
    val pid: Int,
    val name: String,
    val cpuPercent: Float,
    val memoryPercent: Float,
    val memoryBytes: Long? = null,
)

data class SystemSpecInfo(
    val hostname: String,
    val osName: String,
    val osVersion: String,
    val kernelVersion: String,
    val architecture: String,
    val motherboard: String = "",
    val uptimeSeconds: Long = 0L,
    val displaySummary: String = "",
    val detectedProtocol: String = "",
)

data class SystemTelemetrySnapshot(
    val hostId: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val latencyMs: Long = 0L,
    val specs: SystemSpecInfo,
    val cpu: CpuStats,
    val memory: MemoryStats,
    val gpu: GpuStats? = null,
    val storage: List<StorageVolume> = emptyList(),
    val network: NetworkStats? = null,
    val sensors: List<SensorReading> = emptyList(),
    val topProcesses: List<ProcessInfo> = emptyList(),
)

data class HistoryPoint(
    val timestampMs: Long,
    val cpuPercent: Float,
    val ramPercent: Float,
    val gpuPercent: Float?,
    val cpuTempC: Float?,
    val netRxKbps: Float,
    val netTxKbps: Float,
)

data class AppPreferences(
    val refreshIntervalSec: Int = 2,
    val tempUnit: TempUnit = TempUnit.CELSIUS,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val cpuAlertThreshold: Int = 85,
    val ramAlertThreshold: Int = 85,
    val tempAlertThresholdC: Int = 80,
    val activeHostId: String = ComputerHost.LOCAL_HOST_ID,
)

sealed interface TelemetryUiState {
    data object Loading : TelemetryUiState
    data class Live(
        val snapshot: SystemTelemetrySnapshot,
        val isStale: Boolean = false,
        val lastError: String? = null,
    ) : TelemetryUiState
    data class Error(
        val host: ComputerHost,
        val message: String,
        val details: String = "",
    ) : TelemetryUiState
}

sealed interface ConnectionTestState {
    data object Idle : ConnectionTestState
    data object Testing : ConnectionTestState
    data class Success(
        val detectedProtocol: TelemetryProtocol,
        val hostname: String,
        val osSummary: String,
        val latencyMs: Long,
    ) : ConnectionTestState
    data class Failure(val reason: String) : ConnectionTestState
}
