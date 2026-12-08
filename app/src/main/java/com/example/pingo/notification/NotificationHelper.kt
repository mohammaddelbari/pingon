package com.example.pingo.notification

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.pingo.service.PingForegroundService
import com.example.pingo.util.PersianUtils

/**
 * مدیریت کامل اعلان‌های برنامه پینگو با سه کانال مجزا:
 * ۱) کانال اجرای پینگ در پس‌زمینه (Ongoing)
 * ۲) کانال تکمیل پینگ (Completion)
 * ۳) کانال هشدارهای شبکه (قطع اتصال و اتلاف بالای ۵۰٪)
 */
class NotificationHelper(private val context: Context) {

    companion object {
        const val CHANNEL_ONGOING = "pingo_channel_ongoing"
        const val CHANNEL_COMPLETE = "pingo_channel_complete"
        const val CHANNEL_ALERTS = "pingo_channel_alerts"

        const val NOTIF_ID_ONGOING = 1001
        const val NOTIF_ID_COMPLETE = 1002
        const val NOTIF_ID_ALERT_DISCONNECT = 1003
        const val NOTIF_ID_ALERT_HIGH_LOSS = 1004

        const val EXTRA_OPEN_SESSION_ID = "extra_open_session_id"
        const val EXTRA_OPEN_RESULTS_TAB = "extra_open_results_tab"
    }

    /**
     * ایجاد کانال‌های مجزا برای اندروید ۸ (API 26) و بالاتر
     */
    fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val ongoingChannel = NotificationChannel(
            CHANNEL_ONGOING,
            context.getString(R.string.notif_channel_ongoing_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.notif_channel_ongoing_desc)
            setShowBadge(false)
        }

        val completeChannel = NotificationChannel(
            CHANNEL_COMPLETE,
            context.getString(R.string.notif_channel_complete_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notif_channel_complete_desc)
        }

        val alertChannel = NotificationChannel(
            CHANNEL_ALERTS,
            context.getString(R.string.notif_channel_alert_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notif_channel_alert_desc)
            enableVibration(true)
        }

        manager.createNotificationChannels(listOf(ongoingChannel, completeChannel, alertChannel))
    }

    /**
     * بررسی مجوز ارسال اعلان در اندروید ۱۳ و بالاتر
     */
    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    /**
     * ساخت اعلان دائمی (Ongoing) هنگام اجرای پینگ در پس‌زمینه یا نوار وضعیت
     */
    fun buildOngoingNotification(
        host: String,
        avgMs: Double?,
        sent: Int,
        total: Int
    ): Notification {
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_RESULTS_TAB, true)
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            101,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(context, PingForegroundService::class.java).apply {
            action = PingForegroundService.ACTION_STOP_PING
        }
        val stopPendingIntent = PendingIntent.getService(
            context,
            102,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentText = if (avgMs != null) {
            context.getString(
                R.string.notif_ongoing_text,
                host,
                PersianUtils.formatDecimal(avgMs, 1)
            )
        } else {
            context.getString(R.string.notif_ongoing_starting, host)
        }

        return NotificationCompat.Builder(context, CHANNEL_ONGOING)
            .setSmallIcon(R.drawable.ic_notification_pingo)
            .setContentTitle(context.getString(R.string.notif_ongoing_title))
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(total.coerceAtLeast(1), sent.coerceAtMost(total), total <= 0)
            .setContentIntent(openPendingIntent)
            .addAction(
                android.R.drawable.ic_media_pause,
                context.getString(R.string.ping_stop),
                stopPendingIntent
            )
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    /**
     * به‌روزرسانی اعلان در حال اجرا در نوار وضعیت
     */
    fun updateOngoingNotification(host: String, avgMs: Double?, sent: Int, total: Int) {
        if (!hasNotificationPermission()) return
        val notification = buildOngoingNotification(host, avgMs, sent, total)
        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_ONGOING, notification)
        }
    }

    /**
     * حذف اعلان در حال اجرا
     */
    fun cancelOngoingNotification() {
        runCatching {
            NotificationManagerCompat.from(context).cancel(NOTIF_ID_ONGOING)
        }
    }

    /**
     * نمایش اعلان تکمیل پینگ با قابلیت باز کردن مستقیم صفحه نتایج
     */
    fun showCompletionNotification(
        host: String,
        received: Int,
        sent: Int,
        sessionId: Long?
    ) {
        if (!hasNotificationPermission()) return

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_RESULTS_TAB, true)
            if (sessionId != null) {
                putExtra(EXTRA_OPEN_SESSION_ID, sessionId)
            }
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            201,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val summary = context.getString(
            R.string.notif_complete_text,
            PersianUtils.formatInt(received),
            PersianUtils.formatInt(sent)
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_COMPLETE)
            .setSmallIcon(R.drawable.ic_notification_pingo)
            .setContentTitle("${context.getString(R.string.notif_complete_title)} ($host)")
            .setContentText(summary)
            .setAutoCancel(true)
            .setContentIntent(openPendingIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_COMPLETE, notification)
        }
    }

    /**
     * اعلان هشدار قطع اتصال شبکه
     */
    fun showDisconnectAlert() {
        if (!hasNotificationPermission()) return

        val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_notification_pingo)
            .setContentTitle(context.getString(R.string.notif_alert_disconnect_title))
            .setContentText(context.getString(R.string.notif_alert_disconnect_text))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_ALERT_DISCONNECT, notification)
        }
    }

    /**
     * اعلان هشدار اتلاف بیش از ۵۰ درصد بسته‌ها
     */
    fun showHighPacketLossAlert(host: String, lossPercent: Double) {
        if (!hasNotificationPermission()) return

        val text = context.getString(
            R.string.notif_alert_high_loss_text,
            host,
            PersianUtils.formatDecimal(lossPercent, 0)
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_notification_pingo)
            .setContentTitle(context.getString(R.string.notif_alert_high_loss_title))
            .setContentText(text)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_ALERT_HIGH_LOSS, notification)
        }
    }
}
