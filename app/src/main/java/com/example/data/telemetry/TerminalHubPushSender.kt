package com.example.data.telemetry

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.math.round

data class PixelTelemetryPayload(
    val batteryPct: Double?,
    val charging: Boolean?,
    val tempC: Double?,
    val ramUsedGb: Double?,
    val ramTotalGb: Double?,
    val uptimeS: Long?,
    val osVersion: String?,
)

/**
 * Lightweight telemetry pusher that collects on-device Android metrics and POSTs
 * them to Terminal Hub's /api/fleet/pixel endpoint with short timeouts and silent
 * failure handling when offline or off-tailnet.
 */
class TerminalHubPushSender(
    private val context: Context,
    private val client: OkHttpClient = defaultClient,
) {

    fun collectLocalPayload(): PixelTelemetryPayload {
        val batteryIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()

        var batteryPct: Double? = null
        var charging: Boolean? = null
        var tempC: Double? = null

        if (batteryIntent != null) {
            val level = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            if (level >= 0 && scale > 0) {
                batteryPct = roundTo1(((level.toDouble() / scale.toDouble()) * 100.0).coerceIn(0.0, 100.0))
            }

            val status = batteryIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val plugged = batteryIntent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
            charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL ||
                plugged != 0

            val tempTenths = batteryIntent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
            if (tempTenths != Int.MIN_VALUE && tempTenths > -200 && tempTenths < 1200) {
                tempC = roundTo1(tempTenths / 10.0)
            }
        }

        var ramUsedGb: Double? = null
        var ramTotalGb: Double? = null
        runCatching {
            val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            if (activityManager != null) {
                val memInfo = ActivityManager.MemoryInfo()
                activityManager.getMemoryInfo(memInfo)
                if (memInfo.totalMem > 0L) {
                    val totalGb = memInfo.totalMem.toDouble() / BYTES_PER_GIB
                    val usedBytes = (memInfo.totalMem - memInfo.availMem).coerceAtLeast(0L)
                    val usedGb = usedBytes.toDouble() / BYTES_PER_GIB
                    ramTotalGb = roundTo2(totalGb)
                    ramUsedGb = roundTo2(usedGb)
                }
            }
        }

        val uptimeS = runCatching { (SystemClock.elapsedRealtime() / 1000L).coerceAtLeast(0L) }.getOrNull()
        val release = Build.VERSION.RELEASE?.trim().orEmpty()
        val osVersion = if (release.isNotEmpty()) "Android $release" else "Android"

        return PixelTelemetryPayload(
            batteryPct = batteryPct,
            charging = charging,
            tempC = tempC,
            ramUsedGb = ramUsedGb,
            ramTotalGb = ramTotalGb,
            uptimeS = uptimeS,
            osVersion = osVersion,
        )
    }

    suspend fun pushNow(baseUrl: String, pushToken: String = ""): Boolean = withContext(Dispatchers.IO) {
        val endpoint = buildEndpointUrl(baseUrl) ?: return@withContext false
        val payload = collectLocalPayload()
        val bodyJson = buildPayloadJson(payload)

        runCatching {
            val requestBuilder = Request.Builder()
                .url(endpoint)
                .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
                .header("Accept", "application/json")

            val trimmedToken = pushToken.trim()
            if (trimmedToken.isNotEmpty()) {
                requestBuilder.header("X-Push-Token", trimmedToken)
            }

            client.newCall(requestBuilder.build()).execute().use { response ->
                response.isSuccessful
            }
        }.getOrDefault(false)
    }

    companion object {
        private const val BYTES_PER_GIB = 1024.0 * 1024.0 * 1024.0
        private const val PIXEL_ENDPOINT_SUFFIX = "/api/fleet/pixel"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        private val defaultClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(4, TimeUnit.SECONDS)
                .readTimeout(4, TimeUnit.SECONDS)
                .writeTimeout(4, TimeUnit.SECONDS)
                .callTimeout(6, TimeUnit.SECONDS)
                .retryOnConnectionFailure(false)
                .build()
        }

        fun buildEndpointUrl(baseUrl: String): String? {
            val trimmed = baseUrl.trim().trimEnd('/')
            if (trimmed.isEmpty()) return null
            if (!trimmed.startsWith("http://", ignoreCase = true) &&
                !trimmed.startsWith("https://", ignoreCase = true)
            ) {
                return null
            }
            return if (trimmed.endsWith(PIXEL_ENDPOINT_SUFFIX, ignoreCase = true)) {
                trimmed
            } else {
                "$trimmed$PIXEL_ENDPOINT_SUFFIX"
            }
        }

        fun buildPayloadJson(payload: PixelTelemetryPayload): String {
            val json = JSONObject()
            payload.batteryPct?.let { json.put("battery_pct", it) }
            payload.charging?.let { json.put("charging", it) }
            payload.tempC?.let { json.put("temp_c", it) }
            payload.ramUsedGb?.let { json.put("ram_used_gb", it) }
            payload.ramTotalGb?.let { json.put("ram_total_gb", it) }
            payload.uptimeS?.let { json.put("uptime_s", it) }
            payload.osVersion?.let { json.put("os_version", it) }
            return json.toString()
        }

        private fun roundTo1(value: Double): Double = round(value * 10.0) / 10.0
        private fun roundTo2(value: Double): Double = round(value * 100.0) / 100.0
    }
}
