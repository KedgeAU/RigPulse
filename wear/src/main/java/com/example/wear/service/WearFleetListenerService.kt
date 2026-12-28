package com.example.wear.service

import androidx.wear.tiles.TileService
import com.example.wear.data.WearFleetStore
import com.example.wear.model.WearFleetContract
import com.example.wear.tile.RigPulseTileService
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.WearableListenerService

/**
 * Receives fleet snapshots pushed from the phone over Wearable Data Layer
 * even when the watch app is not in the foreground, and refreshes the Tile.
 */
class WearFleetListenerService : WearableListenerService() {

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        var updated = false
        try {
            for (event in dataEvents) {
                if (event.type == DataEvent.TYPE_CHANGED &&
                    event.dataItem.uri.path == WearFleetContract.FLEET_SNAPSHOT_PATH
                ) {
                    val json = DataMapItem.fromDataItem(event.dataItem)
                        .dataMap
                        .getString(WearFleetContract.KEY_PAYLOAD_JSON)
                    if (!json.isNullOrBlank()) {
                        WearFleetStore.saveRawJson(applicationContext, json)
                        updated = true
                    }
                }
            }
        } finally {
            dataEvents.release()
        }

        if (updated) {
            runCatching {
                TileService.getUpdater(applicationContext)
                    .requestUpdate(RigPulseTileService::class.java)
            }
        }
    }
}
