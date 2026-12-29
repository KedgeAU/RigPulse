package com.example

import com.example.data.telemetry.PixelTelemetryPayload
import com.example.data.telemetry.TerminalHubPushSender
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TerminalHubPushSenderTest {

    @Test
    fun buildEndpointUrl_normalizesBaseUrlAndRejectsInvalid() {
        assertEquals(
            "http://example.local:8080/api/fleet/pixel",
            TerminalHubPushSender.buildEndpointUrl("http://example.local:8080"),
        )
        assertEquals(
            "https://hub.example.com/api/fleet/pixel",
            TerminalHubPushSender.buildEndpointUrl("  https://hub.example.com/  "),
        )
        assertEquals(
            "http://example.local:8080/api/fleet/pixel",
            TerminalHubPushSender.buildEndpointUrl("http://example.local:8080/api/fleet/pixel/"),
        )
        assertNull(TerminalHubPushSender.buildEndpointUrl(""))
        assertNull(TerminalHubPushSender.buildEndpointUrl("   "))
        assertNull(TerminalHubPushSender.buildEndpointUrl("example.local:8080"))
    }

    @Test
    fun buildPayloadJson_serializesExpectedSchemaFields() {
        val payload = PixelTelemetryPayload(
            batteryPct = 84.5,
            charging = true,
            tempC = 31.2,
            ramUsedGb = 9.45,
            ramTotalGb = 15.2,
            uptimeS = 184200L,
            osVersion = "Android 17",
        )

        val json = JSONObject(TerminalHubPushSender.buildPayloadJson(payload))
        assertEquals(84.5, json.getDouble("battery_pct"), 0.001)
        assertEquals(true, json.getBoolean("charging"))
        assertEquals(31.2, json.getDouble("temp_c"), 0.001)
        assertEquals(9.45, json.getDouble("ram_used_gb"), 0.001)
        assertEquals(15.2, json.getDouble("ram_total_gb"), 0.001)
        assertEquals(184200L, json.getLong("uptime_s"))
        assertEquals("Android 17", json.getString("os_version"))
    }
}
