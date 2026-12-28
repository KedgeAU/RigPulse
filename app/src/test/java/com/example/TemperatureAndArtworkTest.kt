package com.example

import com.example.data.telemetry.RemotePcTelemetryClient
import com.example.model.ComputerHost
import com.example.model.DevicePlatform
import com.example.model.TempUnit
import com.example.ui.components.resolveDeviceArtworkRes
import com.example.util.TelemetryFormatters
import com.example.util.TempSeverity
import com.example.util.TempSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TemperatureAndArtworkTest {

    private val client = RemotePcTelemetryClient()
    private val sampleHost = ComputerHost(
        id = "host-1",
        name = "Workstation",
        host = "192.0.2.10",
        port = 8765,
    )

    @Test
    fun `parseRigPulseAgentJson decodes cpuTempC and batteryTempC when present`() {
        val payload = """
            {
              "system": { "hostname": "dev-box", "os": "macOS 15", "arch": "arm64" },
              "cpu": { "model": "Apple Silicon", "usage_percent": 18.5, "physical_cores": 10, "logical_cores": 10, "temp_c": 52.4 },
              "memory": { "used_bytes": 8589934592, "total_bytes": 17179869184, "available_bytes": 8589934592 },
              "battery": { "temp_c": 31.2 }
            }
        """.trimIndent()

        val snapshot = client.parseRigPulseAgentJson(sampleHost, payload, latencyMs = 12L)

        assertEquals(52.4f, snapshot.cpuTempC!!, 0.01f)
        assertEquals(52.4f, snapshot.cpu.temperatureC!!, 0.01f)
        assertEquals(31.2f, snapshot.batteryTempC!!, 0.01f)
    }

    @Test
    fun `parseRigPulseAgentJson decodes older payloads without temps cleanly`() {
        val legacyPayload = """
            {
              "system": { "hostname": "legacy-box", "os": "Linux", "arch": "x86_64" },
              "cpu": { "model": "Generic CPU", "usage_percent": 8.0, "physical_cores": 4, "logical_cores": 8 },
              "memory": { "used_bytes": 4294967296, "total_bytes": 17179869184, "available_bytes": 12884901888 }
            }
        """.trimIndent()

        val snapshot = client.parseRigPulseAgentJson(sampleHost, legacyPayload, latencyMs = 9L)

        assertNull(snapshot.cpuTempC)
        assertNull(snapshot.cpu.temperatureC)
        assertNull(snapshot.batteryTempC)
        assertEquals(8.0f, snapshot.cpu.usagePercent, 0.01f)
    }

    @Test
    fun `resolveTemperature applies CPU thresholds and prefers CPU over battery`() {
        val cool = TelemetryFormatters.resolveTemperature(cpuTempC = 59.9f, batteryTempC = 45.0f, tempUnit = TempUnit.CELSIUS)
        assertEquals(TempSource.CPU, cool.source)
        assertEquals(TempSeverity.HEALTHY, cool.severity)
        assertEquals("59.9°C", cool.formatted)
        assertEquals("CPU TEMP", cool.label)

        val warm = TelemetryFormatters.resolveTemperature(cpuTempC = 60.0f, batteryTempC = null)
        assertEquals(TempSeverity.WARNING, warm.severity)

        val warmUpper = TelemetryFormatters.resolveTemperature(cpuTempC = 80.0f, batteryTempC = null)
        assertEquals(TempSeverity.WARNING, warmUpper.severity)

        val hot = TelemetryFormatters.resolveTemperature(cpuTempC = 80.1f, batteryTempC = null)
        assertEquals(TempSeverity.CRITICAL, hot.severity)
    }

    @Test
    fun `resolveTemperature falls back to battery thresholds then em dash`() {
        val coolBat = TelemetryFormatters.resolveTemperature(cpuTempC = null, batteryTempC = 34.9f)
        assertEquals(TempSource.BATTERY, coolBat.source)
        assertEquals(TempSeverity.HEALTHY, coolBat.severity)
        assertEquals("34.9°C", coolBat.formatted)
        assertEquals("BATT TEMP", coolBat.label)

        val warmBat = TelemetryFormatters.resolveTemperature(cpuTempC = null, batteryTempC = 35.0f)
        assertEquals(TempSeverity.WARNING, warmBat.severity)

        val warmBatUpper = TelemetryFormatters.resolveTemperature(cpuTempC = null, batteryTempC = 42.0f)
        assertEquals(TempSeverity.WARNING, warmBatUpper.severity)

        val hotBat = TelemetryFormatters.resolveTemperature(cpuTempC = null, batteryTempC = 42.1f)
        assertEquals(TempSeverity.CRITICAL, hotBat.severity)

        val none = TelemetryFormatters.resolveTemperature(cpuTempC = null, batteryTempC = null)
        assertEquals(TempSource.NONE, none.source)
        assertEquals(TempSeverity.NONE, none.severity)
        assertEquals("—", none.formatted)
        assertEquals("TEMP", none.label)
    }

    @Test
    fun `free CPU and free RAM formatters handle values and nulls`() {
        assertEquals("92%", TelemetryFormatters.formatFreeCpuPercent(8.0f))
        assertEquals("—", TelemetryFormatters.formatFreeCpuPercent(null))
        assertEquals("8.0 GB", TelemetryFormatters.formatFreeRam(8L * 1024L * 1024L * 1024L))
        assertEquals("—", TelemetryFormatters.formatFreeRam(null))
    }

    @Test
    fun `resolveDeviceArtworkRes maps macOS Windows Android and returns null for Linux fallback`() {
        val mac = sampleHost.copy(name = "Studio Box", platform = DevicePlatform.MACOS)
        val win = sampleHost.copy(name = "Tablet", platform = DevicePlatform.WINDOWS)
        val local = ComputerHost.localDevice()
        val linux = sampleHost.copy(name = "Home Server", platform = DevicePlatform.LINUX, lastKnownOs = "Ubuntu 24.04")

        assertEquals(R.drawable.device_macmini, resolveDeviceArtworkRes(mac))
        assertEquals(R.drawable.device_surface, resolveDeviceArtworkRes(win))
        assertEquals(R.drawable.device_pixel, resolveDeviceArtworkRes(local))
        assertNull(resolveDeviceArtworkRes(linux))
    }
}
