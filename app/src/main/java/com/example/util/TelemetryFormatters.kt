package com.example.util

import com.example.model.SystemTelemetrySnapshot
import com.example.model.TempUnit
import java.util.Locale
import kotlin.math.roundToInt

enum class TempSource {
    CPU,
    BATTERY,
    NONE,
}

enum class TempSeverity {
    HEALTHY,
    WARNING,
    CRITICAL,
    NONE,
}

data class ResolvedTemperature(
    val celsius: Float?,
    val source: TempSource,
    val severity: TempSeverity,
    val formatted: String,
    val label: String,
)

object TelemetryFormatters {

    const val EM_DASH = "—"

    /**
     * Resolves display temperature preferring CPU temp, then battery temp, else "—".
     * Thresholds (in °C):
     * - CPU: <60 healthy, 60..80 warning, >80 critical
     * - Battery: <35 healthy, 35..42 warning, >42 critical
     */
    fun resolveTemperature(
        cpuTempC: Float?,
        batteryTempC: Float?,
        tempUnit: TempUnit = TempUnit.CELSIUS,
    ): ResolvedTemperature {
        val validCpu = cpuTempC?.takeIf { !it.isNaN() && !it.isInfinite() }
        if (validCpu != null) {
            val severity = when {
                validCpu < 60f -> TempSeverity.HEALTHY
                validCpu <= 80f -> TempSeverity.WARNING
                else -> TempSeverity.CRITICAL
            }
            return ResolvedTemperature(
                celsius = validCpu,
                source = TempSource.CPU,
                severity = severity,
                formatted = tempUnit.format(validCpu),
                label = "CPU TEMP",
            )
        }

        val validBattery = batteryTempC?.takeIf { !it.isNaN() && !it.isInfinite() }
        if (validBattery != null) {
            val severity = when {
                validBattery < 35f -> TempSeverity.HEALTHY
                validBattery <= 42f -> TempSeverity.WARNING
                else -> TempSeverity.CRITICAL
            }
            return ResolvedTemperature(
                celsius = validBattery,
                source = TempSource.BATTERY,
                severity = severity,
                formatted = tempUnit.format(validBattery),
                label = "BATT TEMP",
            )
        }

        return ResolvedTemperature(
            celsius = null,
            source = TempSource.NONE,
            severity = TempSeverity.NONE,
            formatted = EM_DASH,
            label = "TEMP",
        )
    }

    fun formatFreeCpuPercent(cpuUsagePercent: Float?): String {
        val usage = cpuUsagePercent?.takeIf { !it.isNaN() && !it.isInfinite() } ?: return EM_DASH
        val freePct = (100f - usage).coerceIn(0f, 100f).roundToInt()
        return "$freePct%"
    }

    fun formatFreeRam(availableBytes: Long?): String {
        if (availableBytes == null || availableBytes < 0L) return EM_DASH
        return formatBytes(availableBytes)
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        val tb = gb * 1024.0
        return when {
            bytes >= tb -> String.format(Locale.US, "%.2f TB", bytes / tb)
            bytes >= gb -> String.format(Locale.US, "%.1f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.0f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }

    fun formatThroughput(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return "0 KB/s"
        val kb = bytesPerSec / 1024.0
        val mb = kb / 1024.0
        return when {
            mb >= 10.0 -> String.format(Locale.US, "%.1f MB/s", mb)
            mb >= 1.0 -> String.format(Locale.US, "%.2f MB/s", mb)
            else -> String.format(Locale.US, "%.0f KB/s", kb)
        }
    }

    fun formatFrequency(mhz: Float?): String {
        if (mhz == null || mhz <= 0f) return "--"
        return if (mhz >= 1000f) {
            String.format(Locale.US, "%.2f GHz", mhz / 1000f)
        } else {
            String.format(Locale.US, "%.0f MHz", mhz)
        }
    }

    fun formatUptime(seconds: Long): String {
        if (seconds <= 0L) return "--"
        val days = seconds / 86400
        val hours = (seconds % 86400) / 3600
        val mins = (seconds % 3600) / 60
        return when {
            days > 0 -> "${days}d ${hours}h ${mins}m"
            hours > 0 -> "${hours}h ${mins}m"
            else -> "${mins}m"
        }
    }

    fun buildPlainTextSpecSheet(snapshot: SystemTelemetrySnapshot, tempUnit: TempUnit): String {
        val sb = StringBuilder()
        sb.appendLine("=== RigPulse Hardware Spec Sheet ===")
        sb.appendLine("Host: ${snapshot.specs.hostname}")
        sb.appendLine("OS: ${snapshot.specs.osName} ${snapshot.specs.osVersion}".trim())
        if (snapshot.specs.kernelVersion.isNotBlank()) sb.appendLine("Kernel: ${snapshot.specs.kernelVersion}")
        if (snapshot.specs.architecture.isNotBlank()) sb.appendLine("Arch: ${snapshot.specs.architecture}")
        if (snapshot.specs.motherboard.isNotBlank()) sb.appendLine("Board: ${snapshot.specs.motherboard}")
        if (snapshot.specs.uptimeSeconds > 0) sb.appendLine("Uptime: ${formatUptime(snapshot.specs.uptimeSeconds)}")
        sb.appendLine()
        sb.appendLine("[Processor]")
        sb.appendLine("Model: ${snapshot.cpu.modelName}")
        sb.appendLine("Cores: ${snapshot.cpu.physicalCores} physical / ${snapshot.cpu.logicalCores} logical")
        sb.appendLine("Current Load: ${String.format(Locale.US, "%.1f%%", snapshot.cpu.usagePercent)}")
        snapshot.cpu.currentClockMhz?.let { sb.appendLine("Clock: ${formatFrequency(it)}") }
        snapshot.cpu.temperatureC?.let { sb.appendLine("Temperature: ${tempUnit.format(it)}") }
        sb.appendLine()
        sb.appendLine("[Memory]")
        sb.appendLine("RAM: ${formatBytes(snapshot.memory.usedBytes)} / ${formatBytes(snapshot.memory.totalBytes)} (${String.format(Locale.US, "%.1f%%", snapshot.memory.usagePercent)})")
        if (snapshot.memory.swapTotalBytes > 0L) {
            sb.appendLine("Swap: ${formatBytes(snapshot.memory.swapUsedBytes)} / ${formatBytes(snapshot.memory.swapTotalBytes)}")
        }
        snapshot.gpu?.let { gpu ->
            sb.appendLine()
            sb.appendLine("[Graphics / Thermal]")
            sb.appendLine("Name: ${gpu.name}")
            gpu.usagePercent?.let { sb.appendLine("Load: ${String.format(Locale.US, "%.1f%%", it)}") }
            gpu.temperatureC?.let { sb.appendLine("Temp: ${tempUnit.format(it)}") }
            if (gpu.vramTotalBytes != null && gpu.vramUsedBytes != null) {
                sb.appendLine("VRAM: ${formatBytes(gpu.vramUsedBytes)} / ${formatBytes(gpu.vramTotalBytes)}")
            }
        }
        if (snapshot.storage.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("[Storage]")
            snapshot.storage.forEach { vol ->
                sb.appendLine("- ${vol.name} (${vol.mountPoint}): ${formatBytes(vol.usedBytes)} / ${formatBytes(vol.totalBytes)}")
            }
        }
        return sb.toString().trimEnd()
    }
}
