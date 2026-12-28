package com.example.wear.data

import android.content.Context
import android.net.Uri
import com.example.wear.model.WearFleetContract
import com.example.wear.model.WearFleetSnapshot
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

/**
 * Lightweight local cache for the latest phone-synced fleet snapshot so
 * both the Wear Compose app and Wear Tile render instantaneously.
 */
object WearFleetStore {
    private const val PREFS_NAME = "rigpulse_wear_fleet_cache"
    private const val KEY_JSON = "latest_fleet_json"
    private const val KEY_SELECTED_TILE_DEVICE_ID = "selected_tile_device_id"

    private val _snapshot = MutableStateFlow(WearFleetSnapshot())
    val snapshot: StateFlow<WearFleetSnapshot> = _snapshot.asStateFlow()

    fun load(context: Context): WearFleetSnapshot {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_JSON, null)
        val parsed = WearFleetContract.parseSnapshotJson(raw)
        if (parsed.updatedAtMs >= _snapshot.value.updatedAtMs) {
            _snapshot.value = parsed
        }
        return _snapshot.value
    }

    fun saveRawJson(context: Context, rawJson: String): WearFleetSnapshot {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_JSON, rawJson).apply()
        val parsed = WearFleetContract.parseSnapshotJson(rawJson)
        _snapshot.value = parsed
        return parsed
    }

    fun loadSelectedTileDeviceId(context: Context): String? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_SELECTED_TILE_DEVICE_ID, null)
    }

    fun saveSelectedTileDeviceId(context: Context, deviceId: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_SELECTED_TILE_DEVICE_ID, deviceId).apply()
    }
}

/**
 * Manages live Wearable DataClient listening and MessageClient refresh pings
 * between the watch and the tethered phone. No direct network calls on watch.
 */
class WearFleetSyncClient(private val context: Context) : DataClient.OnDataChangedListener {

    private val appContext = context.applicationContext

    fun startListening() {
        WearFleetStore.load(appContext)
        runCatching {
            Wearable.getDataClient(appContext).addListener(this)
        }
    }

    fun stopListening() {
        runCatching {
            Wearable.getDataClient(appContext).removeListener(this)
        }
    }

    suspend fun pullCachedDataItem() {
        runCatching {
            val uri = Uri.Builder()
                .scheme("wear")
                .path(WearFleetContract.FLEET_SNAPSHOT_PATH)
                .build()
            val buffer = Wearable.getDataClient(appContext).getDataItems(uri).await()
            try {
                for (item in buffer) {
                    val json = DataMapItem.fromDataItem(item)
                        .dataMap
                        .getString(WearFleetContract.KEY_PAYLOAD_JSON)
                    if (!json.isNullOrBlank()) {
                        WearFleetStore.saveRawJson(appContext, json)
                    }
                }
            } finally {
                buffer.release()
            }
        }
    }

    suspend fun requestPhoneRefresh(): Boolean = runCatching {
        val nodes = Wearable.getNodeClient(appContext).connectedNodes.await()
        if (nodes.isEmpty()) return@runCatching false
        val messageClient = Wearable.getMessageClient(appContext)
        nodes.forEach { node ->
            messageClient.sendMessage(
                node.id,
                WearFleetContract.REQUEST_REFRESH_PATH,
                ByteArray(0),
            ).await()
        }
        true
    }.getOrDefault(false)

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        try {
            for (event in dataEvents) {
                if (event.type == DataEvent.TYPE_CHANGED &&
                    event.dataItem.uri.path == WearFleetContract.FLEET_SNAPSHOT_PATH
                ) {
                    val json = DataMapItem.fromDataItem(event.dataItem)
                        .dataMap
                        .getString(WearFleetContract.KEY_PAYLOAD_JSON)
                    if (!json.isNullOrBlank()) {
                        WearFleetStore.saveRawJson(appContext, json)
                    }
                }
            }
        } finally {
            dataEvents.release()
        }
    }
}
