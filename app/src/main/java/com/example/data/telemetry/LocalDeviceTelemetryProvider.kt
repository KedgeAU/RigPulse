package com.example.data.telemetry

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.display.DisplayManager
import android.net.TrafficStats
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.os.SystemClock
import android.view.Display
import com.example.model.ComputerHost
import com.example.model.CpuStats
import com.example.model.GpuStats
import com.example.model.MemoryStats
import com.example.model.NetworkStats
import com.example.model.SensorReading
import com.example.model.StorageVolume
import com.example.model.SystemSpecInfo
import com.example.model.SystemTelemetrySnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.Inet4Address
import java.net.NetworkInterface
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Reads genuine real-time hardware telemetry from the Android device itself
 * via Android framework APIs and Linux procfs/sysfs interfaces.
 */
class LocalDeviceTelemetryProvider(private val context: Context) {

    private var prevCpuTotal: Long = -1L
    private var prevCpuIdle: Long = -1L
    private var prevRxBytes: Long = -1L
    private var prevTxBytes: Long = -1L
    private var prevNetSampleMs: Long = 0L

    private val cachedCpuModel: String by lazy { detectCpuModel() }

    suspend fun sample(): SystemTelemetrySnapshot = withContext(Dispatchers.IO) {
        val startNs = System.nanoTime()
        val nowMs = System.currentTimeMillis()

        val cpu = readCpuStats()
        val memory = readMemoryStats()
        val storage = readStorageVolumes()
        val network = readNetworkStats(nowMs)
        val batteryAndSensors = readBatteryAndThermalSensors()
        val displayInfo = readDisplaySummary()

        val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)

        val gpuOrThermal = GpuStats(
            name = detectGpuOrSocRenderer(),
            usagePercent = batteryAndSensors.thermalHeadroomPercent,
            temperatureC = batteryAndSensors.batteryTempC,
            powerWatts = batteryAndSensors.powerWatts,
        )

        val specs = SystemSpecInfo(
            hostname = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}",
            osName = "Android ${Build.VERSION.RELEASE}",
            osVersion = "API ${Build.VERSION.SDK_INT} (${Build.ID})",
            kernelVersion = System.getProperty("os.version") ?: "Linux",
            architecture = Build.SUPPORTED_ABIS.firstOrNull() ?: System.getProperty("os.arch") ?: "arm64",
            motherboard = "${Build.BOARD} / ${Build.HARDWARE}",
            uptimeSeconds = SystemClock.elapsedRealtime() / 1000L,
            displaySummary = displayInfo,
            detectedProtocol = "On-Device Linux/Android API",
        )

        SystemTelemetrySnapshot(
            hostId = ComputerHost.LOCAL_HOST_ID,
            timestampMs = nowMs,
            latencyMs = latencyMs,
            specs = specs,
            cpu = cpu,
            memory = memory,
            gpu = gpuOrThermal,
            storage = storage,
            network = network,
            sensors = batteryAndSensors.sensors,
            topProcesses = emptyList(),
            cpuTempC = cpu.temperatureC,
            batteryTempC = batteryAndSensors.batteryTempC,
        )
    }

    private fun readCpuStats(): CpuStats {
        val coreCount = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val perCoreFreqRatios = mutableListOf<Float>()
        var currentFreqSumKhz = 0L
        var currentFreqCount = 0
        var maxFreqKhz = 0L

        for (i in 0 until coreCount) {
            val cur = readLongFromFile("/sys/devices/system/cpu/cpu$i/cpufreq/scaling_cur_freq")
            val max = readLongFromFile("/sys/devices/system/cpu/cpu$i/cpufreq/cpuinfo_max_freq")
            if (cur != null && cur > 0L) {
                currentFreqSumKhz += cur
                currentFreqCount++
            }
            if (max != null && max > maxFreqKhz) {
                maxFreqKhz = max
            }
            if (cur != null && max != null && max > 0L) {
                perCoreFreqRatios.add(((cur.toFloat() / max.toFloat()) * 100f).coerceIn(5f, 100f))
            }
        }

        val procUsage = readProcStatCpuUsage()
        val resolvedUsage = when {
            procUsage != null -> procUsage
            perCoreFreqRatios.isNotEmpty() -> perCoreFreqRatios.average().toFloat()
            else -> readLoadAveragePercent(coreCount)
        }

        val currentClockMhz = if (currentFreqCount > 0) {
            (currentFreqSumKhz.toFloat() / currentFreqCount) / 1000f
        } else null
        val maxClockMhz = if (maxFreqKhz > 0L) maxFreqKhz.toFloat() / 1000f else null
        val cpuTempC = readCpuThermalZoneC()

        return CpuStats(
            modelName = cachedCpuModel,
            usagePercent = resolvedUsage.coerceIn(0f, 100f),
            physicalCores = coreCount,
            logicalCores = coreCount,
            currentClockMhz = currentClockMhz,
            maxClockMhz = maxClockMhz,
            temperatureC = cpuTempC,
            perCoreUsage = perCoreFreqRatios,
            architecture = Build.SUPPORTED_ABIS.joinToString(", "),
        )
    }

    private fun readProcStatCpuUsage(): Float? {
        return try {
            val file = File("/proc/stat")
            if (!file.canRead()) return null
            val firstLine = file.useLines { it.firstOrNull() } ?: return null
            if (!firstLine.startsWith("cpu ")) return null
            val parts = firstLine.trim().split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
            if (parts.size < 4) return null
            val idle = parts[3] + (parts.getOrNull(4) ?: 0L)
            val total = parts.sum()
            val usage = if (prevCpuTotal >= 0L && total > prevCpuTotal) {
                val deltaTotal = total - prevCpuTotal
                val deltaIdle = (idle - prevCpuIdle).coerceAtLeast(0L)
                ((deltaTotal - deltaIdle).toFloat() / deltaTotal.toFloat()) * 100f
            } else {
                null
            }
            prevCpuTotal = total
            prevCpuIdle = idle
            usage
        } catch (_: Throwable) {
            null
        }
    }

    private fun readLoadAveragePercent(cores: Int): Float {
        return try {
            val text = File("/proc/loadavg").readText().trim()
            val load1m = text.split(" ").firstOrNull()?.toFloatOrNull() ?: return 0f
            ((load1m / cores.toFloat()) * 100f).coerceIn(0f, 100f)
        } catch (_: Throwable) {
            0f
        }
    }

    private fun readCpuThermalZoneC(): Float? {
        return try {
            val thermalDir = File("/sys/class/thermal")
            if (!thermalDir.exists() || !thermalDir.canRead()) return null
            val zones = thermalDir.listFiles { f -> f.name.startsWith("thermal_zone") } ?: return null
            var fallbackTemp: Float? = null
            for (zone in zones) {
                val type = runCatching { File(zone, "type").readText().trim().lowercase() }.getOrNull() ?: ""
                val rawTemp = readLongFromFile(File(zone, "temp").absolutePath) ?: continue
                val tempC = if (rawTemp > 1000L) rawTemp / 1000f else rawTemp.toFloat()
                if (tempC in 5f..125f) {
                    if (type.contains("cpu") || type.contains("soc") || type.contains("tsens")) {
                        return tempC
                    }
                    if (fallbackTemp == null) fallbackTemp = tempC
                }
            }
            fallbackTemp
        } catch (_: Throwable) {
            null
        }
    }

    private fun readMemoryStats(): MemoryStats {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)

        var totalBytes = memInfo.totalMem
        var availBytes = memInfo.availMem
        var swapTotal = 0L
        var swapFree = 0L

        runCatching {
            val file = File("/proc/meminfo")
            if (file.canRead()) {
                file.forEachLine { line ->
                    when {
                        line.startsWith("MemTotal:") && totalBytes <= 0L ->
                            totalBytes = parseMemInfoKb(line) * 1024L
                        line.startsWith("MemAvailable:") && availBytes <= 0L ->
                            availBytes = parseMemInfoKb(line) * 1024L
                        line.startsWith("SwapTotal:") ->
                            swapTotal = parseMemInfoKb(line) * 1024L
                        line.startsWith("SwapFree:") ->
                            swapFree = parseMemInfoKb(line) * 1024L
                    }
                }
            }
        }

        val usedBytes = (totalBytes - availBytes).coerceAtLeast(0L)
        val swapUsed = (swapTotal - swapFree).coerceAtLeast(0L)

        return MemoryStats(
            usedBytes = usedBytes,
            totalBytes = totalBytes,
            availableBytes = availBytes,
            swapUsedBytes = swapUsed,
            swapTotalBytes = swapTotal,
        )
    }

    private fun readStorageVolumes(): List<StorageVolume> {
        val volumes = mutableListOf<StorageVolume>()
        runCatching {
            val dataDir = Environment.getDataDirectory()
            val stat = StatFs(dataDir.path)
            val total = stat.totalBytes
            val free = stat.availableBytes
            volumes.add(
                StorageVolume(
                    name = "Internal Storage",
                    mountPoint = dataDir.path,
                    fileSystem = "ext4 / f2fs",
                    usedBytes = (total - free).coerceAtLeast(0L),
                    totalBytes = total,
                ),
            )
        }
        runCatching {
            val rootDir = Environment.getRootDirectory()
            val stat = StatFs(rootDir.path)
            val total = stat.totalBytes
            val free = stat.availableBytes
            if (total > 0L) {
                volumes.add(
                    StorageVolume(
                        name = "System Partition",
                        mountPoint = rootDir.path,
                        fileSystem = "ro-system",
                        usedBytes = (total - free).coerceAtLeast(0L),
                        totalBytes = total,
                    ),
                )
            }
        }
        return volumes
    }

    private fun readNetworkStats(nowMs: Long): NetworkStats {
        val rxTotal = TrafficStats.getTotalRxBytes().let { if (it == TrafficStats.UNSUPPORTED.toLong()) 0L else it }
        val txTotal = TrafficStats.getTotalTxBytes().let { if (it == TrafficStats.UNSUPPORTED.toLong()) 0L else it }

        var rxRate = 0L
        var txRate = 0L
        if (prevNetSampleMs > 0L && nowMs > prevNetSampleMs) {
            val elapsedSec = (nowMs - prevNetSampleMs) / 1000.0
            if (elapsedSec > 0.1) {
                rxRate = max(0L, ((rxTotal - prevRxBytes) / elapsedSec).toLong())
                txRate = max(0L, ((txTotal - prevTxBytes) / elapsedSec).toLong())
            }
        }
        prevRxBytes = rxTotal
        prevTxBytes = txTotal
        prevNetSampleMs = nowMs

        val (ifaceName, ipAddr) = findLocalIpAddress()
        return NetworkStats(
            interfaceName = ifaceName,
            ipAddress = ipAddr,
            rxBytesPerSec = rxRate,
            txBytesPerSec = txRate,
        )
    }

    private data class BatteryThermalBundle(
        val batteryTempC: Float?,
        val powerWatts: Float?,
        val thermalHeadroomPercent: Float?,
        val sensors: List<SensorReading>,
    )

    private fun readBatteryAndThermalSensors(): BatteryThermalBundle {
        val sensors = mutableListOf<SensorReading>()
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        var batteryTempC: Float? = null
        var powerWatts: Float? = null

        if (batteryIntent != null) {
            val level = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
            val pct = if (level >= 0) (level * 100f / scale).roundToInt() else -1
            val tempTenths = batteryIntent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1)
            if (tempTenths > 0) {
                batteryTempC = tempTenths / 10f
                sensors.add(
                    SensorReading(
                        label = "Battery Temperature",
                        value = String.format("%.1f °C", batteryTempC),
                        category = "Thermal",
                        isWarning = batteryTempC >= 43f,
                    ),
                )
            }
            val voltageMv = batteryIntent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1)
            if (voltageMv > 0) {
                sensors.add(
                    SensorReading(
                        label = "Battery Voltage",
                        value = String.format("%.2f V", voltageMv / 1000f),
                        category = "Power",
                    ),
                )
            }
            val statusInt = batteryIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val statusLabel = when (statusInt) {
                BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
                BatteryManager.BATTERY_STATUS_FULL -> "Full"
                BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
                BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not Charging"
                else -> "Unknown"
            }
            if (pct >= 0) {
                sensors.add(
                    SensorReading(
                        label = "Battery Level",
                        value = "$pct% ($statusLabel)",
                        category = "Power",
                        isWarning = pct <= 15,
                    ),
                )
            }

            val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            val currentUa = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
            if (currentUa != null && currentUa != Int.MIN_VALUE && voltageMv > 0) {
                val watts = kotlin.math.abs((currentUa / 1_000_000f) * (voltageMv / 1000f))
                if (watts in 0.05f..150f) {
                    powerWatts = watts
                    sensors.add(
                        SensorReading(
                            label = "System Power Draw",
                            value = String.format("%.2f W", watts),
                            category = "Power",
                        ),
                    )
                }
            }
        }

        var thermalHeadroomPct: Float? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            if (pm != null) {
                val thermalStatus = pm.currentThermalStatus
                val statusName = when (thermalStatus) {
                    PowerManager.THERMAL_STATUS_NONE -> "Nominal"
                    PowerManager.THERMAL_STATUS_LIGHT -> "Light"
                    PowerManager.THERMAL_STATUS_MODERATE -> "Moderate"
                    PowerManager.THERMAL_STATUS_SEVERE -> "Severe"
                    PowerManager.THERMAL_STATUS_CRITICAL -> "Critical"
                    PowerManager.THERMAL_STATUS_EMERGENCY -> "Emergency"
                    PowerManager.THERMAL_STATUS_SHUTDOWN -> "Shutdown"
                    else -> "Normal"
                }
                sensors.add(
                    SensorReading(
                        label = "Thermal Status",
                        value = statusName,
                        category = "Thermal",
                        isWarning = thermalStatus >= PowerManager.THERMAL_STATUS_MODERATE,
                    ),
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val headroom = runCatching { pm.getThermalHeadroom(10) }.getOrNull()
                    if (headroom != null && !headroom.isNaN() && headroom >= 0f) {
                        thermalHeadroomPct = (headroom * 100f).coerceIn(0f, 100f)
                        sensors.add(
                            SensorReading(
                                label = "Thermal Load Index",
                                value = "${thermalHeadroomPct.roundToInt()}%",
                                category = "Thermal",
                                isWarning = thermalHeadroomPct >= 80f,
                            ),
                        )
                    }
                }
            }
        }

        return BatteryThermalBundle(
            batteryTempC = batteryTempC,
            powerWatts = powerWatts,
            thermalHeadroomPercent = thermalHeadroomPct,
            sensors = sensors,
        )
    }

    private fun detectCpuModel(): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val soc = Build.SOC_MODEL
            val socMfg = Build.SOC_MANUFACTURER
            if (!soc.isNullOrBlank() && soc != Build.UNKNOWN) {
                return if (!socMfg.isNullOrBlank() && socMfg != Build.UNKNOWN) "$socMfg $soc" else soc
            }
        }
        runCatching {
            val cpuInfo = File("/proc/cpuinfo")
            if (cpuInfo.canRead()) {
                val lines = cpuInfo.readLines()
                val model = lines.firstOrNull { it.startsWith("model name", ignoreCase = true) || it.startsWith("Hardware", ignoreCase = true) }
                    ?.substringAfter(":")
                    ?.trim()
                if (!model.isNullOrBlank()) return model
            }
        }
        return "${Build.HARDWARE.uppercase()} (${Build.SUPPORTED_ABIS.firstOrNull() ?: "CPU"})"
    }

    private fun detectGpuOrSocRenderer(): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && Build.SOC_MODEL != Build.UNKNOWN) {
            "${Build.SOC_MODEL} Integrated GPU / Thermal"
        } else {
            "${Build.HARDWARE.uppercase()} Thermal & Power Subsystem"
        }
    }

    private fun readDisplaySummary(): String {
        return runCatching {
            val dm = context.getSystemService(DisplayManager::class.java)
            val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
            val mode = display?.mode
            if (mode != null) {
                "${mode.physicalWidth}×${mode.physicalHeight} @ ${mode.refreshRate.roundToInt()} Hz"
            } else {
                val metrics = context.resources.displayMetrics
                "${metrics.widthPixels}×${metrics.heightPixels}"
            }
        }.getOrDefault("Standard Display")
    }

    private fun findLocalIpAddress(): Pair<String, String> {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return "net0" to "Offline"
            for (iface in interfaces.toList()) {
                if (!iface.isUp || iface.isLoopback) continue
                for (addr in iface.inetAddresses.toList()) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        return iface.name to (addr.hostAddress ?: "")
                    }
                }
            }
            "net0" to "No LAN IP"
        }.getOrDefault("net0" to "Unavailable")
    }

    private fun readLongFromFile(path: String): Long? =
        runCatching { File(path).readText().trim().toLongOrNull() }.getOrNull()

    private fun parseMemInfoKb(line: String): Long =
        line.substringAfter(":").trim().split(Regex("\\s+")).firstOrNull()?.toLongOrNull() ?: 0L
}
