package com.example.wear

import com.example.wear.model.WearFleetContract
import com.example.wear.model.WearTempSeverity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WearFleetContractTest {

    @Test
    fun `parseSnapshotJson decodes synced devices and handles null fields cleanly`() {
        val json = """
            {
              "updatedAtMs": 1700000002000,
              "devices": [
                {
                  "id": "mac-1",
                  "name": "Mac mini",
                  "osLabel": "macOS",
                  "online": true,
                  "freeRamGb": 8.4,
                  "freeCpuPct": 92,
                  "tempC": 52.5,
                  "tempLabel": "CPU",
                  "updatedAtMs": 1700000001000
                },
                {
                  "id": "win-1",
                  "name": "Surface Pro",
                  "osLabel": "Windows",
                  "online": false,
                  "freeRamGb": null,
                  "freeCpuPct": null,
                  "tempC": null,
                  "tempLabel": null,
                  "updatedAtMs": 1700000002000
                }
              ]
            }
        """.trimIndent()

        val snapshot = WearFleetContract.parseSnapshotJson(json)
        assertEquals(1700000002000L, snapshot.updatedAtMs)
        assertEquals(2, snapshot.devices.size)

        val mac = snapshot.devices[0]
        assertEquals("Mac mini", mac.name)
        assertTrue(mac.online)
        assertEquals(8.4, mac.freeRamGb!!, 0.01)
        assertEquals(92, mac.freeCpuPct)
        assertEquals(52.5, mac.tempC!!, 0.01)
        assertEquals("CPU", mac.tempLabel)

        val win = snapshot.devices[1]
        assertFalse(win.online)
        assertNull(win.freeRamGb)
        assertNull(win.freeCpuPct)
        assertNull(win.tempC)
        assertNull(win.tempLabel)
    }

    @Test
    fun `classifyTempSeverity applies CPU and BATT thresholds`() {
        assertEquals(WearTempSeverity.COOL, WearFleetContract.classifyTempSeverity(55.0, "CPU"))
        assertEquals(WearTempSeverity.WARM, WearFleetContract.classifyTempSeverity(65.0, "CPU"))
        assertEquals(WearTempSeverity.HOT, WearFleetContract.classifyTempSeverity(85.0, "CPU"))

        assertEquals(WearTempSeverity.COOL, WearFleetContract.classifyTempSeverity(32.0, "BATT"))
        assertEquals(WearTempSeverity.WARM, WearFleetContract.classifyTempSeverity(38.0, "BATT"))
        assertEquals(WearTempSeverity.HOT, WearFleetContract.classifyTempSeverity(45.0, "BATT"))

        assertEquals(WearTempSeverity.NONE, WearFleetContract.classifyTempSeverity(null, null))
    }

    @Test
    fun `formatters handle values and em dash fallbacks`() {
        assertEquals("8.4 GB", WearFleetContract.formatFreeRam(8.4))
        assertEquals("—", WearFleetContract.formatFreeRam(null))
        assertEquals("92%", WearFleetContract.formatFreeCpu(92))
        assertEquals("—", WearFleetContract.formatFreeCpu(null))
        assertEquals("52.6°C", WearFleetContract.formatTemp(52.6))
        assertEquals("—", WearFleetContract.formatTemp(null))
        assertEquals("CPU TEMP", WearFleetContract.formatTempCaption("CPU"))
        assertEquals("BATT TEMP", WearFleetContract.formatTempCaption("BATT"))
        assertEquals("TEMP", WearFleetContract.formatTempCaption(null))
    }

    @Test
    fun `shortTileDeviceName and defaultTileDeviceIndex prefer Mac Mini`() {
        assertEquals("Pixel", WearFleetContract.shortTileDeviceName("Pixel 10 Pro", "Android"))
        assertEquals("Mac Mini", WearFleetContract.shortTileDeviceName("Mac mini M4", "macOS"))
        assertEquals("Surface", WearFleetContract.shortTileDeviceName("Surface Pro 11", "Windows"))

        val json = """
            {
              "updatedAtMs": 1700000002000,
              "devices": [
                { "id": "local_device", "name": "Pixel 10 Pro", "osLabel": "Android", "online": true },
                { "id": "mac-1", "name": "Mac mini", "osLabel": "macOS", "online": true },
                { "id": "win-1", "name": "Surface Pro", "osLabel": "Windows", "online": true }
              ]
            }
        """.trimIndent()
        val snapshot = WearFleetContract.parseSnapshotJson(json)
        assertEquals(1, WearFleetContract.defaultTileDeviceIndex(snapshot.devices))
    }
}
