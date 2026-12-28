package com.example.data.telemetry

import com.example.model.ComputerHost
import com.example.model.ConnectionTestState
import com.example.model.CpuStats
import com.example.model.GpuStats
import com.example.model.MemoryStats
import com.example.model.NetworkStats
import com.example.model.ProcessInfo
import com.example.model.SensorReading
import com.example.model.StorageVolume
import com.example.model.SystemSpecInfo
import com.example.model.SystemTelemetrySnapshot
import com.example.model.TelemetryProtocol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Real LAN HTTP/HTTPS client supporting:
 * 1. RigPulse Companion Agent (/stats)
 * 2. LibreHardwareMonitor / OpenHardwareMonitor Web Server (/data.json)
 * 3. Glances REST API (/api/4/all and /api/3/all)
 * 4. Netdata REST API (/api/v1/info & /api/v1/data)
 */
class RemotePcTelemetryClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .writeTimeout(4, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build(),
) {

    suspend fun fetchTelemetry(host: ComputerHost): Result<SystemTelemetrySnapshot> =
        withContext(Dispatchers.IO) {
            runCatching {
                when (host.protocol) {
                    TelemetryProtocol.RIGPULSE_AGENT -> fetchRigPulseAgent(host)
                    TelemetryProtocol.LIBRE_HARDWARE_MONITOR -> fetchLibreHardwareMonitor(host)
                    TelemetryProtocol.GLANCES -> fetchGlances(host)
                    TelemetryProtocol.NETDATA -> fetchNetdata(host)
                    TelemetryProtocol.AUTO -> fetchAutoDetect(host)
                }
            }
        }

    suspend fun testConnection(host: ComputerHost): ConnectionTestState =
        withContext(Dispatchers.IO) {
            val result = fetchTelemetry(host)
            result.fold(
                onSuccess = { snapshot ->
                    val detected = when {
                        snapshot.specs.detectedProtocol.contains("RigPulse", ignoreCase = true) ->
                            TelemetryProtocol.RIGPULSE_AGENT
                        snapshot.specs.detectedProtocol.contains("Libre", ignoreCase = true) ->
                            TelemetryProtocol.LIBRE_HARDWARE_MONITOR
                        snapshot.specs.detectedProtocol.contains("Glances", ignoreCase = true) ->
                            TelemetryProtocol.GLANCES
                        snapshot.specs.detectedProtocol.contains("Netdata", ignoreCase = true) ->
                            TelemetryProtocol.NETDATA
                        else -> host.protocol
                    }
                    ConnectionTestState.Success(
                        detectedProtocol = detected,
                        hostname = snapshot.specs.hostname,
                        osSummary = snapshot.specs.osName,
                        latencyMs = snapshot.latencyMs,
                    )
                },
                onFailure = { err ->
                    ConnectionTestState.Failure(
                        reason = err.message ?: "Unable to connect to ${host.host}:${host.port}",
                    )
                },
            )
        }

    private fun baseUrl(host: ComputerHost): String {
        val scheme = if (host.useHttps) "https" else "http"
        val cleanHost = host.host.trim()
            .removePrefix("http://")
            .removePrefix("https://")
            .trimEnd('/')
        return "$scheme://$cleanHost:${host.port}"
    }

    private fun executeGet(host: ComputerHost, path: String): Pair<String, Long> {
        val url = "${baseUrl(host)}$path"
        val builder = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
        if (host.apiToken.isNotBlank()) {
            builder.header("Authorization", "Bearer ${host.apiToken.trim()}")
        }
        val startNs = System.nanoTime()
        httpClient.newCall(builder.build()).execute().use { response ->
            val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code} from $path")
            }
            val body = response.body?.string() ?: throw IOException("Empty response body")
            return body to latencyMs
        }
    }

    private fun fetchAutoDetect(host: ComputerHost): SystemTelemetrySnapshot {
        val order = when (host.port) {
            8085 -> listOf(
                TelemetryProtocol.LIBRE_HARDWARE_MONITOR,
                TelemetryProtocol.RIGPULSE_AGENT,
                TelemetryProtocol.GLANCES,
                TelemetryProtocol.NETDATA,
            )
            61208 -> listOf(
                TelemetryProtocol.GLANCES,
                TelemetryProtocol.RIGPULSE_AGENT,
                TelemetryProtocol.LIBRE_HARDWARE_MONITOR,
                TelemetryProtocol.NETDATA,
            )
            19999 -> listOf(
                TelemetryProtocol.NETDATA,
                TelemetryProtocol.RIGPULSE_AGENT,
                TelemetryProtocol.GLANCES,
                TelemetryProtocol.LIBRE_HARDWARE_MONITOR,
            )
            else -> listOf(
                TelemetryProtocol.RIGPULSE_AGENT,
                TelemetryProtocol.GLANCES,
                TelemetryProtocol.LIBRE_HARDWARE_MONITOR,
                TelemetryProtocol.NETDATA,
            )
        }

        val errors = mutableListOf<String>()
        for (protocol in order) {
            try {
                return when (protocol) {
                    TelemetryProtocol.RIGPULSE_AGENT -> fetchRigPulseAgent(host)
                    TelemetryProtocol.LIBRE_HARDWARE_MONITOR -> fetchLibreHardwareMonitor(host)
                    TelemetryProtocol.GLANCES -> fetchGlances(host)
                    TelemetryProtocol.NETDATA -> fetchNetdata(host)
                    TelemetryProtocol.AUTO -> continue
                }
            } catch (e: Throwable) {
                errors.add("${protocol.shortBadge}: ${e.message}")
            }
        }
        throw IOException("No supported telemetry server found at ${baseUrl(host)}. ${errors.firstOrNull().orEmpty()}")
    }

    // -------------------------------------------------------------------------
    // 1. RigPulse Python Companion Agent (/stats)
    // -------------------------------------------------------------------------
    private fun fetchRigPulseAgent(host: ComputerHost): SystemTelemetrySnapshot {
        val (body, latencyMs) = executeGet(host, "/stats")
        return parseRigPulseAgentJson(host = host, body = body, latencyMs = latencyMs)
    }

    internal fun parseRigPulseAgentJson(
        host: ComputerHost,
        body: String,
        latencyMs: Long = 1L,
    ): SystemTelemetrySnapshot {
        val root = JSONObject(body)
        val sys = root.optJSONObject("system") ?: JSONObject()
        val cpuObj = root.optJSONObject("cpu") ?: JSONObject()
        val memObj = root.optJSONObject("memory") ?: JSONObject()
        val batteryObj = root.optJSONObject("battery")

        val perCore = mutableListOf<Float>()
        val perCoreArr = cpuObj.optJSONArray("per_core")
        if (perCoreArr != null) {
            for (i in 0 until perCoreArr.length()) {
                perCore.add(perCoreArr.optDouble(i, 0.0).toFloat().coerceIn(0f, 100f))
            }
        }

        val cpuTempC = cpuObj.optNullableFloat("temp_c")
            ?: root.optNullableFloat("cpuTempC")
            ?: root.optNullableFloat("cpu_temp_c")
        val batteryTempC = batteryObj?.optNullableFloat("temp_c")
            ?: root.optNullableFloat("batteryTempC")
            ?: root.optNullableFloat("battery_temp_c")

        val cpu = CpuStats(
            modelName = cpuObj.optString("model", "Unknown CPU"),
            usagePercent = cpuObj.optDouble("usage_percent", 0.0).toFloat().coerceIn(0f, 100f),
            physicalCores = cpuObj.optInt("physical_cores", perCore.size.coerceAtLeast(1)),
            logicalCores = cpuObj.optInt("logical_cores", perCore.size.coerceAtLeast(1)),
            currentClockMhz = cpuObj.optNullableFloat("freq_mhz"),
            maxClockMhz = cpuObj.optNullableFloat("max_freq_mhz"),
            temperatureC = cpuTempC,
            powerWatts = cpuObj.optNullableFloat("power_watts"),
            perCoreUsage = perCore,
            architecture = sys.optString("arch", ""),
        )

        val memory = MemoryStats(
            usedBytes = memObj.optLong("used_bytes", 0L),
            totalBytes = memObj.optLong("total_bytes", 0L),
            availableBytes = memObj.optLong("available_bytes", 0L),
            swapUsedBytes = memObj.optLong("swap_used_bytes", 0L),
            swapTotalBytes = memObj.optLong("swap_total_bytes", 0L),
        )

        val gpuObj = root.optJSONObject("gpu")
        val gpu = if (gpuObj != null && gpuObj.optString("name").isNotBlank()) {
            GpuStats(
                name = gpuObj.optString("name"),
                usagePercent = gpuObj.optNullableFloat("usage_percent"),
                temperatureC = gpuObj.optNullableFloat("temp_c"),
                vramUsedBytes = gpuObj.optNullableLong("vram_used_bytes"),
                vramTotalBytes = gpuObj.optNullableLong("vram_total_bytes"),
                coreClockMhz = gpuObj.optNullableFloat("clock_mhz"),
                fanRpm = gpuObj.optNullableInt("fan_rpm"),
                powerWatts = gpuObj.optNullableFloat("power_watts"),
            )
        } else null

        val storage = mutableListOf<StorageVolume>()
        val disksArr = root.optJSONArray("disks")
        if (disksArr != null) {
            for (i in 0 until disksArr.length()) {
                val d = disksArr.optJSONObject(i) ?: continue
                val total = d.optLong("total_bytes", 0L)
                if (total <= 0L) continue
                storage.add(
                    StorageVolume(
                        name = d.optString("name", d.optString("mount", "Disk $i")),
                        mountPoint = d.optString("mount", "/"),
                        fileSystem = d.optString("fstype", ""),
                        usedBytes = d.optLong("used_bytes", 0L),
                        totalBytes = total,
                        temperatureC = d.optNullableFloat("temp_c"),
                    ),
                )
            }
        }

        val netObj = root.optJSONObject("network")
        val network = if (netObj != null) {
            NetworkStats(
                interfaceName = netObj.optString("interface", "LAN"),
                ipAddress = netObj.optString("ip", host.host),
                rxBytesPerSec = netObj.optLong("rx_bytes_per_sec", 0L),
                txBytesPerSec = netObj.optLong("tx_bytes_per_sec", 0L),
                linkSpeedMbps = netObj.optNullableInt("speed_mbps"),
            )
        } else null

        val sensors = mutableListOf<SensorReading>()
        val sensorsArr = root.optJSONArray("sensors")
        if (sensorsArr != null) {
            for (i in 0 until sensorsArr.length()) {
                val s = sensorsArr.optJSONObject(i) ?: continue
                sensors.add(
                    SensorReading(
                        label = s.optString("label", "Sensor"),
                        value = s.optString("value", "--"),
                        category = s.optString("category", "Hardware"),
                        isWarning = s.optBoolean("warning", false),
                    ),
                )
            }
        }

        val processes = mutableListOf<ProcessInfo>()
        val procArr = root.optJSONArray("processes")
        if (procArr != null) {
            for (i in 0 until procArr.length()) {
                val p = procArr.optJSONObject(i) ?: continue
                processes.add(
                    ProcessInfo(
                        pid = p.optInt("pid", 0),
                        name = p.optString("name", "process"),
                        cpuPercent = p.optDouble("cpu_percent", 0.0).toFloat(),
                        memoryPercent = p.optDouble("mem_percent", 0.0).toFloat(),
                        memoryBytes = p.optNullableLong("mem_bytes"),
                    ),
                )
            }
        }

        val specs = SystemSpecInfo(
            hostname = sys.optString("hostname", host.name),
            osName = sys.optString("os", "Desktop OS"),
            osVersion = sys.optString("os_version", ""),
            kernelVersion = sys.optString("kernel", ""),
            architecture = sys.optString("arch", ""),
            motherboard = sys.optString("motherboard", ""),
            uptimeSeconds = sys.optLong("uptime_sec", 0L),
            detectedProtocol = "RigPulse Agent",
        )

        return SystemTelemetrySnapshot(
            hostId = host.id,
            latencyMs = latencyMs,
            specs = specs,
            cpu = cpu,
            memory = memory,
            gpu = gpu,
            storage = storage,
            network = network,
            sensors = sensors,
            topProcesses = processes,
            cpuTempC = cpuTempC,
            batteryTempC = batteryTempC,
        )
    }

    // -------------------------------------------------------------------------
    // 2. Glances REST API (/api/4/all or /api/3/all)
    // -------------------------------------------------------------------------
    private fun fetchGlances(host: ComputerHost): SystemTelemetrySnapshot {
        val (body, latencyMs) = try {
            executeGet(host, "/api/4/all")
        } catch (_: Throwable) {
            executeGet(host, "/api/3/all")
        }
        val root = JSONObject(body)
        val sys = root.optJSONObject("system") ?: JSONObject()
        val cpuObj = root.optJSONObject("cpu") ?: JSONObject()
        val quicklook = root.optJSONObject("quicklook") ?: JSONObject()
        val memObj = root.optJSONObject("mem") ?: JSONObject()
        val swapObj = root.optJSONObject("memswap") ?: JSONObject()

        val perCore = mutableListOf<Float>()
        val perCpuArr = root.optJSONArray("percpu")
        if (perCpuArr != null) {
            for (i in 0 until perCpuArr.length()) {
                val core = perCpuArr.optJSONObject(i) ?: continue
                perCore.add(core.optDouble("total", 0.0).toFloat().coerceIn(0f, 100f))
            }
        }

        val sensors = mutableListOf<SensorReading>()
        var cpuTempC: Float? = null
        var batteryTempC: Float? = null
        val sensorsArr = root.optJSONArray("sensors")
        if (sensorsArr != null) {
            for (i in 0 until sensorsArr.length()) {
                val s = sensorsArr.optJSONObject(i) ?: continue
                val label = s.optString("label", "Sensor")
                val value = s.optDouble("value", Double.NaN)
                val unit = s.optString("unit", "")
                if (!value.isNaN()) {
                    if (cpuTempC == null && (label.contains("cpu", true) || label.contains("package", true) || label.contains("core", true)) && unit.contains("C", true)) {
                        cpuTempC = value.toFloat()
                    }
                    if (batteryTempC == null && label.contains("batt", true) && unit.contains("C", true)) {
                        batteryTempC = value.toFloat()
                    }
                    val formatted = if (unit.isNotBlank()) String.format("%.1f %s", value, unit) else String.format("%.1f", value)
                    sensors.add(
                        SensorReading(
                            label = label,
                            value = formatted,
                            category = s.optString("type", "Sensor").replaceFirstChar { it.uppercase() },
                            isWarning = s.optString("status").equals("CRITICAL", true) || s.optString("status").equals("WARNING", true),
                        ),
                    )
                }
            }
        }

        val cpu = CpuStats(
            modelName = quicklook.optString("cpu_name").ifBlank { "System Processor" },
            usagePercent = cpuObj.optDouble("total", quicklook.optDouble("cpu", 0.0)).toFloat().coerceIn(0f, 100f),
            physicalCores = cpuObj.optInt("cpucore", perCore.size.coerceAtLeast(1)),
            logicalCores = perCore.size.coerceAtLeast(cpuObj.optInt("cpucore", 1)),
            currentClockMhz = quicklook.optNullableFloat("cpu_hz_current")?.let { if (it > 10_000f) it / 1_000_000f else it },
            maxClockMhz = quicklook.optNullableFloat("cpu_hz")?.let { if (it > 10_000f) it / 1_000_000f else it },
            temperatureC = cpuTempC,
            perCoreUsage = perCore,
            architecture = sys.optString("os_version", ""),
        )

        val memory = MemoryStats(
            usedBytes = memObj.optLong("used", 0L),
            totalBytes = memObj.optLong("total", 0L),
            availableBytes = memObj.optLong("available", memObj.optLong("free", 0L)),
            swapUsedBytes = swapObj.optLong("used", 0L),
            swapTotalBytes = swapObj.optLong("total", 0L),
        )

        var gpu: GpuStats? = null
        val gpuArr = root.optJSONArray("gpu")
        if (gpuArr != null && gpuArr.length() > 0) {
            val g = gpuArr.optJSONObject(0)
            if (g != null) {
                gpu = GpuStats(
                    name = g.optString("name", "GPU"),
                    usagePercent = g.optNullableFloat("proc"),
                    temperatureC = g.optNullableFloat("temperature"),
                    fanRpm = g.optNullableInt("fan_speed"),
                )
            }
        }

        val storage = mutableListOf<StorageVolume>()
        val fsArr = root.optJSONArray("fs")
        if (fsArr != null) {
            for (i in 0 until fsArr.length()) {
                val fs = fsArr.optJSONObject(i) ?: continue
                val size = fs.optLong("size", 0L)
                if (size <= 0L) continue
                storage.add(
                    StorageVolume(
                        name = fs.optString("device_name", fs.optString("mnt_point", "Volume")),
                        mountPoint = fs.optString("mnt_point", "/"),
                        fileSystem = fs.optString("fs_type", ""),
                        usedBytes = fs.optLong("used", 0L),
                        totalBytes = size,
                    ),
                )
            }
        }

        var network: NetworkStats? = null
        val netArr = root.optJSONArray("network")
        if (netArr != null) {
            var rxSum = 0L
            var txSum = 0L
            var primaryIface = "LAN"
            for (i in 0 until netArr.length()) {
                val n = netArr.optJSONObject(i) ?: continue
                val iface = n.optString("interface_name", "")
                if (iface.equals("lo", true) || iface.startsWith("Loopback", true)) continue
                if (primaryIface == "LAN" && iface.isNotBlank()) primaryIface = iface
                rxSum += n.optLong("bytes_recv_rate_per_sec", n.optLong("rx", 0L))
                txSum += n.optLong("bytes_sent_rate_per_sec", n.optLong("tx", 0L))
            }
            network = NetworkStats(
                interfaceName = primaryIface,
                ipAddress = host.host,
                rxBytesPerSec = rxSum,
                txBytesPerSec = txSum,
            )
        }

        val processes = mutableListOf<ProcessInfo>()
        val procArr = root.optJSONArray("processlist")
        if (procArr != null) {
            val sorted = (0 until procArr.length())
                .mapNotNull { procArr.optJSONObject(it) }
                .sortedByDescending { it.optDouble("cpu_percent", 0.0) }
                .take(8)
            for (p in sorted) {
                processes.add(
                    ProcessInfo(
                        pid = p.optInt("pid", 0),
                        name = p.optString("name", "process"),
                        cpuPercent = p.optDouble("cpu_percent", 0.0).toFloat(),
                        memoryPercent = p.optDouble("memory_percent", 0.0).toFloat(),
                    ),
                )
            }
        }

        val specs = SystemSpecInfo(
            hostname = sys.optString("hostname", host.name),
            osName = listOf(sys.optString("linux_distro"), sys.optString("os_name"))
                .firstOrNull { it.isNotBlank() } ?: "Linux / PC",
            osVersion = sys.optString("os_version", ""),
            kernelVersion = sys.optString("hr_name", ""),
            architecture = sys.optString("platform", ""),
            uptimeSeconds = parseGlancesUptime(root.optString("uptime", "")),
            detectedProtocol = "Glances API",
        )

        return SystemTelemetrySnapshot(
            hostId = host.id,
            latencyMs = latencyMs,
            specs = specs,
            cpu = cpu,
            memory = memory,
            gpu = gpu,
            storage = storage,
            network = network,
            sensors = sensors.take(16),
            topProcesses = processes,
            cpuTempC = cpuTempC,
            batteryTempC = batteryTempC,
        )
    }

    // -------------------------------------------------------------------------
    // 3. LibreHardwareMonitor / OpenHardwareMonitor Web Server (/data.json)
    // -------------------------------------------------------------------------
    private fun fetchLibreHardwareMonitor(host: ComputerHost): SystemTelemetrySnapshot {
        val (body, latencyMs) = executeGet(host, "/data.json")
        val root = JSONObject(body)

        var hostname = host.name
        var motherboard = ""
        var cpuName = "Processor"
        var cpuTotalLoad = 0f
        var cpuTempC: Float? = null
        var cpuClockMhz: Float? = null
        var cpuPowerW: Float? = null
        val cpuCoreLoads = mutableListOf<Float>()

        var memUsedGb: Double? = null
        var memAvailGb: Double? = null
        var memLoadPct: Float? = null

        var gpuName = ""
        var gpuLoadPct: Float? = null
        var gpuTempC: Float? = null
        var gpuVramUsedMb: Double? = null
        var gpuVramTotalMb: Double? = null
        var gpuClockMhz: Float? = null
        var gpuFanRpm: Int? = null
        var gpuPowerW: Float? = null

        var netRxBps = 0L
        var netTxBps = 0L
        var netName = "Network"

        val sensors = mutableListOf<SensorReading>()
        val storageList = mutableListOf<StorageVolume>()

        fun walk(node: JSONObject, section: String, hardwareName: String) {
            val text = node.optString("Text", "")
            val valueStr = node.optString("Value", "")
            val img = node.optString("ImageURL", "").lowercase()
            val children = node.optJSONArray("Children")

            var nextSection = section
            var nextHw = hardwareName

            when {
                img.contains("computer") && text.isNotBlank() -> hostname = text
                img.contains("mainboard") -> {
                    nextSection = "board"
                    motherboard = text
                    nextHw = text
                }
                img.contains("cpu") -> {
                    nextSection = "cpu"
                    cpuName = text
                    nextHw = text
                }
                img.contains("ram") -> {
                    nextSection = "ram"
                    nextHw = text
                }
                img.contains("nvidia") || img.contains("ati") || img.contains("intel") && text.contains("Graphics", true) -> {
                    nextSection = "gpu"
                    if (gpuName.isBlank()) gpuName = text
                    nextHw = text
                }
                img.contains("hdd") -> {
                    nextSection = "hdd"
                    nextHw = text
                }
                img.contains("nic") -> {
                    nextSection = "nic"
                    nextHw = text
                }
            }

            if (valueStr.isNotBlank() && valueStr != "Value") {
                val numeric = extractFirstNumber(valueStr)
                when (nextSection) {
                    "cpu" -> {
                        when {
                            text.equals("CPU Total", true) && valueStr.contains("%") && numeric != null ->
                                cpuTotalLoad = numeric.toFloat()
                            text.startsWith("CPU Core #", true) && valueStr.contains("%") && numeric != null ->
                                cpuCoreLoads.add(numeric.toFloat())
                            (text.contains("Package", true) || text.contains("Tctl", true) || text.contains("Core Average", true)) && valueStr.contains("°C") && numeric != null ->
                                if (cpuTempC == null) cpuTempC = numeric.toFloat()
                            valueStr.contains("MHz") && numeric != null ->
                                if (cpuClockMhz == null || numeric.toFloat() > cpuClockMhz!!) cpuClockMhz = numeric.toFloat()
                            text.contains("Package", true) && valueStr.contains("W") && numeric != null ->
                                cpuPowerW = numeric.toFloat()
                        }
                        if (valueStr.contains("°C") || valueStr.contains("W")) {
                            sensors.add(SensorReading("$nextHw • $text", valueStr, "CPU", valueStr.contains("°C") && (numeric ?: 0.0) >= 85.0))
                        }
                    }
                    "ram" -> {
                        when {
                            text.equals("Memory Used", true) && numeric != null -> memUsedGb = numeric
                            text.equals("Memory Available", true) && numeric != null -> memAvailGb = numeric
                            text.equals("Memory", true) && valueStr.contains("%") && numeric != null -> memLoadPct = numeric.toFloat()
                        }
                    }
                    "gpu" -> {
                        when {
                            text.contains("GPU Core", true) && valueStr.contains("%") && numeric != null -> gpuLoadPct = numeric.toFloat()
                            text.contains("GPU Core", true) && valueStr.contains("°C") && numeric != null -> gpuTempC = numeric.toFloat()
                            text.contains("GPU Core", true) && valueStr.contains("MHz") && numeric != null -> gpuClockMhz = numeric.toFloat()
                            text.contains("GPU Memory Used", true) && numeric != null -> gpuVramUsedMb = numeric
                            text.contains("GPU Memory Total", true) && numeric != null -> gpuVramTotalMb = numeric
                            valueStr.contains("RPM") && numeric != null -> if (gpuFanRpm == null) gpuFanRpm = numeric.toInt()
                            text.contains("GPU Package", true) && valueStr.contains("W") && numeric != null -> gpuPowerW = numeric.toFloat()
                        }
                        if (valueStr.contains("°C") || valueStr.contains("RPM") || valueStr.contains("W")) {
                            sensors.add(SensorReading("$nextHw • $text", valueStr, "GPU", valueStr.contains("°C") && (numeric ?: 0.0) >= 85.0))
                        }
                    }
                    "hdd" -> {
                        if (text.contains("Used Space", true) && valueStr.contains("%") && numeric != null) {
                            val pct = numeric.toFloat().coerceIn(0f, 100f)
                            storageList.add(
                                StorageVolume(
                                    name = nextHw,
                                    mountPoint = "Drive",
                                    usedBytes = (pct * 1_000_000_000L).toLong(),
                                    totalBytes = 100_000_000_000L,
                                ),
                            )
                        } else if (valueStr.contains("°C") && numeric != null) {
                            sensors.add(SensorReading("$nextHw Temp", valueStr, "Storage", numeric >= 60.0))
                        }
                    }
                    "nic" -> {
                        if (text.contains("Download Speed", true) && numeric != null) {
                            netName = nextHw
                            netRxBps += parseSpeedToBytesPerSec(valueStr, numeric)
                        } else if (text.contains("Upload Speed", true) && numeric != null) {
                            netTxBps += parseSpeedToBytesPerSec(valueStr, numeric)
                        }
                    }
                    "board" -> {
                        if (valueStr.contains("RPM") || valueStr.contains("°C") || valueStr.contains("V")) {
                            sensors.add(SensorReading(text, valueStr, "Motherboard"))
                        }
                    }
                }
            }

            if (children != null) {
                for (i in 0 until children.length()) {
                    val child = children.optJSONObject(i) ?: continue
                    walk(child, nextSection, nextHw)
                }
            }
        }

        walk(root, "", "")

        val gb = 1024L * 1024L * 1024L
        val usedBytes = ((memUsedGb ?: 0.0) * gb).toLong()
        val availBytes = ((memAvailGb ?: 0.0) * gb).toLong()
        val totalBytes = if (usedBytes + availBytes > 0L) {
            usedBytes + availBytes
        } else if (memLoadPct != null) {
            16L * gb
        } else 0L

        val finalUsed = if (usedBytes > 0L) usedBytes else ((memLoadPct ?: 0f) / 100f * totalBytes).toLong()

        val gpu = if (gpuName.isNotBlank()) {
            GpuStats(
                name = gpuName,
                usagePercent = gpuLoadPct,
                temperatureC = gpuTempC,
                vramUsedBytes = gpuVramUsedMb?.let { (it * 1024 * 1024).toLong() },
                vramTotalBytes = gpuVramTotalMb?.let { (it * 1024 * 1024).toLong() },
                coreClockMhz = gpuClockMhz,
                fanRpm = gpuFanRpm,
                powerWatts = gpuPowerW,
            )
        } else null

        val specs = SystemSpecInfo(
            hostname = hostname,
            osName = "Windows PC (LibreHardwareMonitor)",
            osVersion = "",
            kernelVersion = "",
            architecture = "x86_64",
            motherboard = motherboard,
            detectedProtocol = "LibreHardwareMonitor",
        )

        return SystemTelemetrySnapshot(
            hostId = host.id,
            latencyMs = latencyMs,
            specs = specs,
            cpu = CpuStats(
                modelName = cpuName,
                usagePercent = cpuTotalLoad.coerceIn(0f, 100f),
                physicalCores = cpuCoreLoads.size.coerceAtLeast(1),
                logicalCores = cpuCoreLoads.size.coerceAtLeast(1),
                currentClockMhz = cpuClockMhz,
                temperatureC = cpuTempC,
                powerWatts = cpuPowerW,
                perCoreUsage = cpuCoreLoads,
                architecture = "x86_64",
            ),
            memory = MemoryStats(
                usedBytes = finalUsed,
                totalBytes = totalBytes,
                availableBytes = (totalBytes - finalUsed).coerceAtLeast(0L),
            ),
            gpu = gpu,
            storage = storageList,
            network = NetworkStats(
                interfaceName = netName,
                ipAddress = host.host,
                rxBytesPerSec = netRxBps,
                txBytesPerSec = netTxBps,
            ),
            sensors = sensors.take(18),
        )
    }

    // -------------------------------------------------------------------------
    // 4. Netdata REST API (/api/v1/info & /api/v1/data)
    // -------------------------------------------------------------------------
    private fun fetchNetdata(host: ComputerHost): SystemTelemetrySnapshot {
        val (infoBody, latencyMs) = executeGet(host, "/api/v1/info")
        val info = JSONObject(infoBody)
        val cores = info.optString("cores_total", "1").toIntOrNull() ?: 1
        val ramTotalBytes = info.optString("ram_total", "0").toLongOrNull() ?: 0L

        var cpuUsage = 0f
        runCatching {
            val (cpuBody, _) = executeGet(host, "/api/v1/data?chart=system.cpu&after=-2&points=1&format=json")
            val cpuJson = JSONObject(cpuBody)
            val dataArr = cpuJson.optJSONArray("data")?.optJSONArray(0)
            if (dataArr != null) {
                var sum = 0.0
                for (i in 1 until dataArr.length()) {
                    sum += dataArr.optDouble(i, 0.0)
                }
                cpuUsage = sum.toFloat().coerceIn(0f, 100f)
            }
        }

        var ramUsedBytes = 0L
        runCatching {
            val (ramBody, _) = executeGet(host, "/api/v1/data?chart=system.ram&after=-2&points=1&format=json")
            val ramJson = JSONObject(ramBody)
            val labels = ramJson.optJSONArray("labels")
            val row = ramJson.optJSONArray("data")?.optJSONArray(0)
            if (labels != null && row != null) {
                for (i in 1 until labels.length()) {
                    if (labels.optString(i).equals("used", true)) {
                        ramUsedBytes = (row.optDouble(i, 0.0) * 1024.0 * 1024.0).toLong()
                    }
                }
            }
        }

        var rxBps = 0L
        var txBps = 0L
        runCatching {
            val (netBody, _) = executeGet(host, "/api/v1/data?chart=system.net&after=-2&points=1&format=json")
            val netJson = JSONObject(netBody)
            val labels = netJson.optJSONArray("labels")
            val row = netJson.optJSONArray("data")?.optJSONArray(0)
            if (labels != null && row != null) {
                for (i in 1 until labels.length()) {
                    val label = labels.optString(i).lowercase()
                    val kbps = abs(row.optDouble(i, 0.0))
                    val bps = (kbps * 1000.0 / 8.0).toLong()
                    if (label.contains("received") || label.contains("in")) rxBps = bps
                    if (label.contains("sent") || label.contains("out")) txBps = bps
                }
            }
        }

        val specs = SystemSpecInfo(
            hostname = info.optString("mirrored_hosts").takeIf { it.isNotBlank() } ?: host.name,
            osName = "${info.optString("os_name", "Linux")} ${info.optString("os_version", "")}".trim(),
            osVersion = info.optString("version", ""),
            kernelVersion = info.optString("kernel_version", ""),
            architecture = info.optString("architecture", ""),
            detectedProtocol = "Netdata API",
        )

        return SystemTelemetrySnapshot(
            hostId = host.id,
            latencyMs = latencyMs,
            specs = specs,
            cpu = CpuStats(
                modelName = "${cores}-Core ${info.optString("architecture", "Processor")}",
                usagePercent = cpuUsage,
                physicalCores = cores,
                logicalCores = cores,
                architecture = info.optString("architecture", ""),
            ),
            memory = MemoryStats(
                usedBytes = ramUsedBytes,
                totalBytes = ramTotalBytes,
                availableBytes = (ramTotalBytes - ramUsedBytes).coerceAtLeast(0L),
            ),
            network = NetworkStats(
                interfaceName = "system.net",
                ipAddress = host.host,
                rxBytesPerSec = rxBps,
                txBytesPerSec = txBps,
            ),
        )
    }

    private fun extractFirstNumber(raw: String): Double? {
        val match = Regex("-?\\d+(?:[.,]\\d+)?").find(raw) ?: return null
        return match.value.replace(',', '.').toDoubleOrNull()
    }

    private fun parseSpeedToBytesPerSec(raw: String, value: Double): Long {
        val lower = raw.lowercase()
        return when {
            lower.contains("gb/s") -> (value * 1024 * 1024 * 1024).toLong()
            lower.contains("mb/s") -> (value * 1024 * 1024).toLong()
            lower.contains("kb/s") -> (value * 1024).toLong()
            else -> value.toLong()
        }
    }

    private fun parseGlancesUptime(raw: String): Long {
        // Formats like "2 days, 4:15:30" or "04:15:30"
        return runCatching {
            var total = 0L
            val dayMatch = Regex("(\\d+)\\s+day").find(raw)
            if (dayMatch != null) total += dayMatch.groupValues[1].toLong() * 86400L
            val timePart = raw.substringAfter(",", raw).trim()
            val hms = timePart.split(":").mapNotNull { it.trim().toLongOrNull() }
            if (hms.size == 3) {
                total += hms[0] * 3600L + hms[1] * 60L + hms[2]
            }
            total
        }.getOrDefault(0L)
    }

    private fun JSONObject.optNullableFloat(key: String): Float? =
        if (!has(key) || isNull(key)) null else optDouble(key, Double.NaN).takeIf { !it.isNaN() }?.toFloat()

    private fun JSONObject.optNullableLong(key: String): Long? =
        if (!has(key) || isNull(key)) null else optLong(key)

    private fun JSONObject.optNullableInt(key: String): Int? =
        if (!has(key) || isNull(key)) null else optInt(key)
}
