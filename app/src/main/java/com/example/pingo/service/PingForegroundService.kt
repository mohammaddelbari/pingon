package com.example.pingo.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.PingoApplication
import com.example.pingo.domain.model.PingConfig
import com.example.pingo.notification.NotificationHelper

/**
 * سرویس پیش‌زمینه (Foreground Service) برای اجرای پایدار پینگ در پس‌زمینه
 * دارای اعلان زنده در نوار وضعیت و دکمه «توقف» مستقیم در اعلان
 */
class PingForegroundService : Service() {

    companion object {
        const val ACTION_START_PING = "com.example.pingo.action.START_PING"
        const val ACTION_STOP_PING = "com.example.pingo.action.STOP_PING"

        const val EXTRA_HOST = "extra_host"
        const val EXTRA_PACKET_COUNT = "extra_packet_count"
        const val EXTRA_PACKET_SIZE = "extra_packet_size"
        const val EXTRA_INTERVAL = "extra_interval"
        const val EXTRA_TIMEOUT = "extra_timeout"
        const val EXTRA_SHOW_STATUS_BAR = "extra_show_status_bar"

        fun start(context: Context, host: String, config: PingConfig) {
            val intent = Intent(context, PingForegroundService::class.java).apply {
                action = ACTION_START_PING
                putExtra(EXTRA_HOST, host)
                putExtra(EXTRA_PACKET_COUNT, config.packetCount)
                putExtra(EXTRA_PACKET_SIZE, config.packetSizeBytes)
                putExtra(EXTRA_INTERVAL, config.intervalSeconds)
                putExtra(EXTRA_TIMEOUT, config.timeoutSeconds)
                putExtra(EXTRA_SHOW_STATUS_BAR, config.showInStatusBar)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, PingForegroundService::class.java).apply {
                action = ACTION_STOP_PING
            }
            runCatching { context.startService(intent) }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val appContainer = (application as PingoApplication).container
        val repository = appContainer.pingRepository
        val notificationHelper = appContainer.notificationHelper

        when (intent?.action) {
            ACTION_STOP_PING -> {
                repository.stopPingExecution()
                stopForegroundCompat()
                stopSelf()
            }

            ACTION_START_PING -> {
                val host = intent.getStringExtra(EXTRA_HOST).orEmpty()
                if (host.isBlank()) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                val config = PingConfig(
                    host = host,
                    packetCount = intent.getIntExtra(EXTRA_PACKET_COUNT, 4),
                    packetSizeBytes = intent.getIntExtra(EXTRA_PACKET_SIZE, 56),
                    intervalSeconds = intent.getFloatExtra(EXTRA_INTERVAL, 1.0f),
                    timeoutSeconds = intent.getIntExtra(EXTRA_TIMEOUT, 5),
                    runInBackground = true,
                    showInStatusBar = intent.getBooleanExtra(EXTRA_SHOW_STATUS_BAR, true)
                )

                val initialNotification = notificationHelper.buildOngoingNotification(
                    host = host,
                    avgMs = null,
                    sent = 0,
                    total = config.packetCount
                )

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ServiceCompat.startForeground(
                        this,
                        NotificationHelper.NOTIF_ID_ONGOING,
                        initialNotification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                    )
                } else {
                    startForeground(NotificationHelper.NOTIF_ID_ONGOING, initialNotification)
                }

                repository.startPingExecution(
                    sanitizedHost = host,
                    config = config,
                    onProgressNotification = { targetHost, avgMs, sent, total ->
                        notificationHelper.updateOngoingNotification(targetHost, avgMs, sent, total)
                    },
                    onFinished = {
                        stopForegroundCompat()
                        stopSelf()
                    }
                )
            }
        }
        return START_NOT_STICKY
    }

    private fun stopForegroundCompat() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    }
}
