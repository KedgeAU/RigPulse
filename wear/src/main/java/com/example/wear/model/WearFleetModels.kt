package com.example.wear.model

import org.json.JSONObject
import java.util.Locale

enum class WearTempSeverity {
    COOL,
    WARM,
    HOT,
    NONE,
}

data class WearDeviceSummary(
    val id: String,
    val name: String,
    val osLabel: String,
    val online: Boolean,
    val freeRamGb: Double?,
    val freeCpuPct: Int?,
    val tempC: Double?,
    val tempLabel: String?,
    val updatedAtMs: Long,
)

data class WearFleetSnapshot(
    val updatedAtMs: Long = 0L,
    val devices: List<WearDeviceSummary> = emptyList(),
    val theme: String = "tokyo_storm",
) {
    val isBasalt: Boolean get() = theme.equals("basalt", ignoreCase = true)
}

object WearFleetContract {
    const val FLEET_SNAPSHOT_PATH = "/rigpulse/fleet_snapshot"
    const val REQUEST_REFRESH_PATH = "/rigpulse/request_refresh"
    const val KEY_PAYLOAD_JSON = "payload_json"
    const val EM_DASH = "—"

    fun parseSnapshotJson(rawJson: String?): WearFleetSnapshot {
        if (rawJson.isNullOrBlank()) return WearFleetSnapshot()
        return runCatching {
            val root = JSONObject(rawJson)
            val updatedAtMs = root.optLong("updatedAtMs", 0L)
            val theme = root.optString("theme", "tokyo_storm").ifBlank { "tokyo_storm" }
            val arr = root.optJSONArray("devices")
            val devices = mutableListOf<WearDeviceSummary>()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    devices.add(
                        WearDeviceSummary(
                            id = obj.optString("id", "device_$i"),
                            name = obj.optString("name", "Device"),
                            osLabel = obj.optString("osLabel", "Host"),
                            online = obj.optBoolean("online", false),
                            freeRamGb = obj.optNullableDouble("freeRamGb"),
                            freeCpuPct = obj.optNullableInt("freeCpuPct"),
                            tempC = obj.optNullableDouble("tempC"),
                            tempLabel = obj.optNullableString("tempLabel"),
                            updatedAtMs = obj.optLong("updatedAtMs", updatedAtMs),
                        ),
                    )
                }
            }
            WearFleetSnapshot(updatedAtMs = updatedAtMs, devices = devices, theme = theme)
        }.getOrDefault(WearFleetSnapshot())
    }

    /**
     * Thresholds matching RigPulse phone app:
     * - CPU: <60°C cool, 60–80°C warm, >80°C hot
     * - BATT: <35°C cool, 35–42°C warm, >42°C hot
     */
    fun classifyTempSeverity(tempC: Double?, tempLabel: String?): WearTempSeverity {
        if (tempC == null || tempC.isNaN() || tempC.isInfinite()) return WearTempSeverity.NONE
        val isBattery = tempLabel.equals("BATT", ignoreCase = true)
        return if (isBattery) {
            when {
                tempC < 35.0 -> WearTempSeverity.COOL
                tempC <= 42.0 -> WearTempSeverity.WARM
                else -> WearTempSeverity.HOT
            }
        } else {
            when {
                tempC < 60.0 -> WearTempSeverity.COOL
                tempC <= 80.0 -> WearTempSeverity.WARM
                else -> WearTempSeverity.HOT
            }
        }
    }

    fun formatFreeRam(freeRamGb: Double?): String {
        if (freeRamGb == null || freeRamGb.isNaN() || freeRamGb < 0.0) return EM_DASH
        return String.format(Locale.US, "%.1f GB", freeRamGb)
    }

    fun formatFreeCpu(freeCpuPct: Int?): String {
        if (freeCpuPct == null) return EM_DASH
        return "${freeCpuPct.coerceIn(0, 100)}%"
    }

    fun formatTemp(tempC: Double?): String {
        if (tempC == null || tempC.isNaN() || tempC.isInfinite()) return EM_DASH
        return String.format(Locale.US, "%.1f°C", tempC)
    }

    fun formatTempCaption(tempLabel: String?): String = when {
        tempLabel.equals("CPU", ignoreCase = true) -> "CPU TEMP"
        tempLabel.equals("BATT", ignoreCase = true) -> "BATT TEMP"
        else -> "TEMP"
    }

    fun shortTileDeviceName(name: String, osLabel: String = ""): String {
        val lower = "$name $osLabel".lowercase()
        return when {
            lower.contains("mac") -> "Mac Mini"
            lower.contains("surface") -> "Surface"
            lower.contains("pixel") -> "Pixel"
            else -> name.trim().substringBefore(" ").ifBlank { "Device" }
        }
    }

    fun defaultTileDeviceIndex(devices: List<WearDeviceSummary>): Int {
        if (devices.isEmpty()) return 0
        val macIdx = devices.indexOfFirst {
            it.name.contains("mac", ignoreCase = true) || it.osLabel.equals("macOS", ignoreCase = true)
        }
        return if (macIdx >= 0) macIdx else 0
    }

    private fun JSONObject.optNullableDouble(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        val v = optDouble(key, Double.NaN)
        return if (v.isNaN() || v.isInfinite()) null else v
    }

    private fun JSONObject.optNullableInt(key: String): Int? {
        if (!has(key) || isNull(key)) return null
        return optInt(key)
    }

    private fun JSONObject.optNullableString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).takeIf { it.isNotBlank() }
    }
}
