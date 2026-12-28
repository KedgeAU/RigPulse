package com.example.data.wear

import com.example.data.local.PreferencesRepository
import com.example.data.local.RigPulseDatabase
import com.example.data.repository.RigPulseRepository
import com.example.data.telemetry.LocalDeviceTelemetryProvider
import com.example.data.telemetry.RemotePcTelemetryClient
import com.example.model.ComputerHost
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Handles manual refresh pings from the tethered Wear OS companion app
 * and immediately pushes a fresh fleet snapshot back over DataClient.
 */
class PhoneWearRefreshListenerService : WearableListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onMessageReceived(messageEvent: MessageEvent) {
        if (messageEvent.path != WearFleetSyncPublisher.REQUEST_REFRESH_PATH) {
            super.onMessageReceived(messageEvent)
            return
        }

        serviceScope.launch {
            runCatching {
                val appContext = applicationContext
                val db = RigPulseDatabase.getInstance(appContext)
                val repository = RigPulseRepository(
                    hostDao = db.computerHostDao(),
                    sampleDao = db.telemetrySampleDao(),
                    preferencesRepository = PreferencesRepository(appContext),
                    localProvider = LocalDeviceTelemetryProvider(appContext),
                    remoteClient = RemotePcTelemetryClient(),
                )
                val remoteHosts = repository.savedRemoteHosts.first()
                val allHosts = listOf(ComputerHost.localDevice()) + remoteHosts

                coroutineScope {
                    allHosts.map { host ->
                        async { repository.pollHost(host) }
                    }.awaitAll()
                }

                WearFleetSyncPublisher(appContext).publishFleetSnapshot(
                    hosts = allHosts,
                    statuses = repository.hostStatuses.value,
                    snapshots = repository.latestSnapshots.value,
                )
            }
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
