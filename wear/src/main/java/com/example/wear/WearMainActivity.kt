package com.example.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.wear.data.WearFleetStore
import com.example.wear.data.WearFleetSyncClient
import com.example.wear.ui.WearRigPulseApp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class WearMainActivity : ComponentActivity() {

    private lateinit var syncClient: WearFleetSyncClient
    private var isRefreshing by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        syncClient = WearFleetSyncClient(this)
        WearFleetStore.load(this)

        setContent {
            val snapshot by WearFleetStore.snapshot.collectAsStateWithLifecycle()
            val scope = rememberCoroutineScope()

            WearRigPulseApp(
                snapshot = snapshot,
                isRefreshing = isRefreshing,
                onRequestRefresh = {
                    if (!isRefreshing) {
                        scope.launch {
                            isRefreshing = true
                            syncClient.requestPhoneRefresh()
                            delay(900L)
                            syncClient.pullCachedDataItem()
                            isRefreshing = false
                        }
                    }
                },
            )
        }
    }

    override fun onResume() {
        super.onResume()
        syncClient.startListening()
        lifecycleScope.launch {
            syncClient.pullCachedDataItem()
        }
    }

    override fun onPause() {
        syncClient.stopListening()
        super.onPause()
    }
}
