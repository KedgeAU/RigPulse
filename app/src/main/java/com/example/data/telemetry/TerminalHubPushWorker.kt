package com.example.data.telemetry

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.PreferencesRepository
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class TerminalHubPushWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val prefs = runCatching {
            PreferencesRepository(applicationContext).preferencesFlow.first()
        }.getOrNull() ?: return Result.success()

        if (!prefs.terminalHubPushEnabled || prefs.terminalHubBaseUrl.isBlank()) {
            return Result.success()
        }

        TerminalHubPushSender(applicationContext).pushNow(
            baseUrl = prefs.terminalHubBaseUrl,
            pushToken = prefs.terminalHubPushToken,
        )
        // Silent failure when offline/off-tailnet so WorkManager does not drain battery retrying
        return Result.success()
    }
}

object TerminalHubPushScheduler {
    private const val UNIQUE_PERIODIC_WORK_NAME = "terminal_hub_pixel_push_periodic"

    fun syncSchedule(context: Context, enabled: Boolean, baseUrl: String) {
        val workManager = runCatching { WorkManager.getInstance(context.applicationContext) }.getOrNull()
            ?: return

        val endpointValid = TerminalHubPushSender.buildEndpointUrl(baseUrl) != null
        if (!enabled || !endpointValid) {
            workManager.cancelUniqueWork(UNIQUE_PERIODIC_WORK_NAME)
            return
        }

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val periodicRequest = PeriodicWorkRequestBuilder<TerminalHubPushWorker>(
            15,
            TimeUnit.MINUTES,
        )
            .setConstraints(constraints)
            .build()

        workManager.enqueueUniquePeriodicWork(
            UNIQUE_PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            periodicRequest,
        )
    }
}
