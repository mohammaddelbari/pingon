package com.example.pingo.service

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.PingoApplication
import com.example.pingo.domain.model.PingPacketResult
import com.example.pingo.domain.usecase.PingExecutionEvent
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * کارگر پس‌زمینه WorkManager برای پایش دوره‌ای سلامت اتصال شبکه
 * در صورت قطع شبکه یا اتلاف بیش از ۵۰٪ بسته‌ها، اعلان هشدار برای کاربر ارسال می‌کند.
 */
class ScheduledPingWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        private const val UNIQUE_WORK_NAME = "pingo_periodic_network_monitor"

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
                .build()

            val request = PeriodicWorkRequestBuilder<ScheduledPingWorker>(
                15, TimeUnit.MINUTES
            ).setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }

    override suspend fun doWork(): Result {
        val app = applicationContext as? PingoApplication ?: return Result.success()
        val container = app.container
        val notificationHelper = container.notificationHelper

        if (!container.networkInfoProvider.isNetworkConnected()) {
            notificationHelper.showDisconnectAlert()
            return Result.success()
        }

        val lastConfig = container.settingsDataStore.pingConfigFlow.first()
        val targetHost = lastConfig.host.ifBlank { "8.8.8.8" }
        val quickConfig = lastConfig.copy(packetCount = 4, intervalSeconds = 0.5f, timeoutSeconds = 4)

        val packets = mutableListOf<PingPacketResult>()
        container.executePingUseCase(
            sanitizedHost = targetHost,
            config = quickConfig,
            hasNetworkConnection = true
        ).collect { event ->
            if (event is PingExecutionEvent.PacketReceived) {
                packets.add(event.packet)
            }
        }

        if (packets.isNotEmpty()) {
            val stats = container.computePingStatsUseCase(packets)
            if (stats.packetLossPercent > 50.0) {
                notificationHelper.showHighPacketLossAlert(
                    host = targetHost,
                    lossPercent = stats.packetLossPercent
                )
            }
        }

        return Result.success()
    }
}
