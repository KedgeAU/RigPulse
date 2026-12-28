package com.example

import com.example.data.wear.WearFleetSyncPublisher
import com.example.model.ComputerHost
import com.example.model.CpuStats
import com.example.model.DevicePlatform
import com.example.model.HostConnectionStatus
import com.example.model.MemoryStats
import com.example.model.SystemSpecInfo
import com.example.model.SystemTelemetrySnapshot
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WearFleetSyncPublisherTest {

    @Test
    fun `buildFleetSnapshotJson serializes metrics cleanly without leaking addresses or tokens`() {
        val local = ComputerHost.localDevice()
        val mac = ComputerHost(
            id = "mac-1",
            name = "Mac mini",
            host = "192.0.2.10",
            port = 8765,
            apiToken = "super-secret-token",
            platform = DevicePlatform.MACOS,
        )
        val offlineWin = ComputerHost(
            id = "win-1",
            name = "Surface Pro",
            host = "192.0.2.20",
            port = 8765,
            platform = DevicePlatform.WINDOWS,
        )

        val localSnapshot = SystemTelemetrySnapshot(
            hostId = local.id,
            timestampMs = 1_700_000_000_000L,
            specs = SystemSpecInfo("Phone", "Android", "", "", "arm64"),
            cpu = CpuStats("Tensor", usagePercent = 12f, physicalCores = 8, logicalCores = 8),
            memory = MemoryStats(
                usedBytes = 4L * 1024 * 1024 * 1024,
                totalBytes = 12L * 1024 * 1024 * 1024,
                availableBytes = 8L * 1024 * 1024 * 1024,
            ),
            cpuTempC = null,
            batteryTempC = 33.4f,
        )
        val macSnapshot = SystemTelemetrySnapshot(
            hostId = mac.id,
            timestampMs = 1_700_000_001_000L,
            specs = SystemSpecInfo("Mac", "macOS", "", "", "arm64"),
            cpu = CpuStats("Apple Silicon", usagePercent = 8f, physicalCores = 10, logicalCores = 10, temperatureC = 52.5f),
            memory = MemoryStats(
                usedBytes = 8L * 1024 * 1024 * 1024,
                totalBytes = 16L * 1024 * 1024 * 1024,
                availableBytes = (8.4 * 1024 * 1024 * 1024).toLong(),
            ),
            cpuTempC = 52.5f,
            batteryTempC = null,
        )

        val rawJson = WearFleetSyncPublisher.buildFleetSnapshotJson(
            hosts = listOf(local, mac, offlineWin),
            statuses = mapOf(
                local.id to HostConnectionStatus(isOnline = true),
                mac.id to HostConnectionStatus(isOnline = true),
                offlineWin.id to HostConnectionStatus(isOnline = false),
            ),
            snapshots = mapOf(
                local.id to localSnapshot,
                mac.id to macSnapshot,
            ),
            nowMs = 1_700_000_002_000L,
            localDeviceName = "Pixel 10 Pro",
        )

        // Ensure no host IP or API token leaks into the watch payload
        assertFalse(rawJson.contains("192.0.2.10"))
        assertFalse(rawJson.contains("super-secret-token"))

        val root = JSONObject(rawJson)
        assertEquals(1_700_000_002_000L, root.getLong("updatedAtMs"))
        val devices = root.getJSONArray("devices")
        assertEquals(3, devices.length())

        val d0 = devices.getJSONObject(0)
        assertEquals("Pixel 10 Pro", d0.getString("name"))
        assertEquals("Android", d0.getString("osLabel"))
        assertTrue(d0.getBoolean("online"))
        assertEquals(8.0, d0.getDouble("freeRamGb"), 0.05)
        assertEquals(88, d0.getInt("freeCpuPct"))
        assertEquals(33.4, d0.getDouble("tempC"), 0.05)
        assertEquals("BATT", d0.getString("tempLabel"))

        val d1 = devices.getJSONObject(1)
        assertEquals("Mac mini", d1.getString("name"))
        assertEquals("macOS", d1.getString("osLabel"))
        assertEquals(8.4, d1.getDouble("freeRamGb"), 0.05)
        assertEquals(92, d1.getInt("freeCpuPct"))
        assertEquals(52.5, d1.getDouble("tempC"), 0.05)
        assertEquals("CPU", d1.getString("tempLabel"))

        val d2 = devices.getJSONObject(2)
        assertEquals("Surface Pro", d2.getString("name"))
        assertFalse(d2.getBoolean("online"))
        assertTrue(d2.isNull("freeRamGb"))
        assertTrue(d2.isNull("freeCpuPct"))
        assertTrue(d2.isNull("tempC"))
        assertTrue(d2.isNull("tempLabel"))
    }
}
