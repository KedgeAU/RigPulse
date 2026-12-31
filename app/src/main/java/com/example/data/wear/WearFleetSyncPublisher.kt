package com.example.data.wear

import android.content.Context
import android.os.Build
import com.example.model.ComputerHost
import com.example.model.DevicePlatform
import com.example.model.HostConnectionStatus
import com.example.model.SystemTelemetrySnapshot
import com.example.util.TelemetryFormatters
import com.example.util.TempSource
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

/**
 * Serializes and publishes compact fleet telemetry snapshots from the phone
 * to tethered Wear OS devices over the Wearable Data Layer API.
 */
class WearFleetSyncPublisher(private val context: Context) {

    suspend fun publishFleetSnapshot(
        hosts: List<ComputerHost>,
        statuses: Map<String, HostConnectionStatus>,
        snapshots: Map<String, SystemTelemetrySnapshot>,
        nowMs: Long = System.currentTimeMillis(),
        themeName: String = "tokyo_storm",
    ): Result<Unit> = runCatching {
        val payloadJson = buildFleetSnapshotJson(
            hosts = hosts,
            statuses = statuses,
            snapshots = snapshots,
            nowMs = nowMs,
            localDeviceName = resolveLocalDeviceName(),
            themeName = themeName,
        )
        val request = PutDataMapRequest.create(FLEET_SNAPSHOT_PATH).apply {
            dataMap.putString(KEY_PAYLOAD_JSON, payloadJson)
            dataMap.putLong(KEY_UPDATED_AT_MS, nowMs)
        }.asPutDataRequest().setUrgent()

        Wearable.getDataClient(context).putDataItem(request).await()
        Unit
    }

    companion object {
        const val FLEET_SNAPSHOT_PATH = "/rigpulse/fleet_snapshot"
        const val REQUEST_REFRESH_PATH = "/rigpulse/request_refresh"
        const val KEY_PAYLOAD_JSON = "payload_json"
        const val KEY_UPDATED_AT_MS = "updated_at_ms"

        private const val BYTES_PER_GB = 1024.0 * 1024.0 * 1024.0

        fun resolveLocalDeviceName(): String {
            val model = Build.MODEL?.trim().orEmpty()
            return if (model.isNotBlank() && !model.equals("unknown", ignoreCase = true)) {
                model
            } else {
                "Pixel 10 Pro"
            }
        }

        /**
         * Builds the compact JSON payload pushed to the watch DataClient.
         * Contains only display-safe fleet metrics (no private IPs, hostnames, or secrets).
         */
        fun buildFleetSnapshotJson(
            hosts: List<ComputerHost>,
            statuses: Map<String, HostConnectionStatus>,
            snapshots: Map<String, SystemTelemetrySnapshot>,
            nowMs: Long = System.currentTimeMillis(),
            localDeviceName: String = "This Device",
            themeName: String = "tokyo_storm",
        ): String {
            val devicesArray = JSONArray()
            hosts.forEach { host ->
                val status = statuses[host.id]
                val snapshot = snapshots[host.id]
                val platform = host.resolvedPlatform
                val osLabel = when {
                    platform != DevicePlatform.UNKNOWN -> platform.displayName
                    snapshot?.specs?.osName?.isNotBlank() == true -> snapshot.specs.osName.substringBefore(" ")
                    else -> "Host"
                }
                val isOnline = if (host.isLocal) true else (status?.isOnline == true || snapshot != null)

                val freeRamGb = snapshot?.memory?.availableBytes
                    ?.takeIf { it >= 0L }
                    ?.let { ((it / BYTES_PER_GB) * 10.0).roundToInt() / 10.0 }

                val freeCpuPct = snapshot?.cpu?.usagePercent
                    ?.takeIf { !it.isNaN() && !it.isInfinite() }
                    ?.let { (100f - it).coerceIn(0f, 100f).roundToInt() }

                val resolvedTemp = TelemetryFormatters.resolveTemperature(
                    cpuTempC = snapshot?.cpuTempC ?: snapshot?.cpu?.temperatureC,
                    batteryTempC = snapshot?.batteryTempC,
                )
                val tempC = resolvedTemp.celsius?.let { (it * 10.0).roundToInt() / 10.0 }
                val tempLabel = when (resolvedTemp.source) {
                    TempSource.CPU -> "CPU"
                    TempSource.BATTERY -> "BATT"
                    TempSource.NONE -> null
                }

                val deviceUpdatedAt = snapshot?.timestampMs
                    ?: status?.checkedAtMs?.takeIf { it > 0L }
                    ?: nowMs

                val item = JSONObject().apply {
                    put("id", host.id)
                    put("name", if (host.isLocal) localDeviceName else host.name)
                    put("osLabel", osLabel)
                    put("online", isOnline)
                    put("freeRamGb", freeRamGb ?: JSONObject.NULL)
                    put("freeCpuPct", freeCpuPct ?: JSONObject.NULL)
                    put("tempC", tempC ?: JSONObject.NULL)
                    put("tempLabel", tempLabel ?: JSONObject.NULL)
                    put("updatedAtMs", deviceUpdatedAt)
                }
                devicesArray.put(item)
            }

            return JSONObject().apply {
                put("updatedAtMs", nowMs)
                put("theme", themeName)
                put("devices", devicesArray)
            }.toString()
        }
    }
}
