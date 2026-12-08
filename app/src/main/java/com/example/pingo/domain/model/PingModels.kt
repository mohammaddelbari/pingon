package com.example.pingo.domain.model

/**
 * تنظیمات اجرای یک جلسه پینگ
 */
data class PingConfig(
    val host: String = "8.8.8.8",
    val packetCount: Int = 4,
    val packetSizeBytes: Int = 56,
    val intervalSeconds: Float = 1.0f,
    val timeoutSeconds: Int = 5,
    val runInBackground: Boolean = false,
    val showInStatusBar: Boolean = true
)

/**
 * وضعیت هر بسته پینگ ارسال‌شده
 */
enum class PacketStatus {
    SUCCESS,
    TIMEOUT,
    FAILED
}

/**
 * سطح کیفیت تأخیر بسته برای رنگ‌بندی رابط کاربری
 */
enum class LatencyQuality {
    FAST,     // سبز (< 80 ms)
    MEDIUM,   // زرد (80 - 180 ms)
    SLOW      // قرمز (> 180 ms یا ناموفق)
}

/**
 * نتیجه یک بسته پینگ منفرد
 */
data class PingPacketResult(
    val sequenceNumber: Int,
    val responseTimeMs: Double?,
    val ttl: Int?,
    val status: PacketStatus,
    val resolvedIp: String = "",
    val timestampMillis: Long = System.currentTimeMillis()
) {
    val quality: LatencyQuality
        get() = when {
            status != PacketStatus.SUCCESS || responseTimeMs == null -> LatencyQuality.SLOW
            responseTimeMs < 80.0 -> LatencyQuality.FAST
            responseTimeMs <= 180.0 -> LatencyQuality.MEDIUM
            else -> LatencyQuality.SLOW
        }
}

/**
 * آمار خلاصه یک جلسه پینگ
 */
data class PingStatistics(
    val sent: Int = 0,
    val received: Int = 0,
    val lost: Int = 0,
    val packetLossPercent: Double = 0.0,
    val avgTimeMs: Double? = null,
    val minTimeMs: Double? = null,
    val maxTimeMs: Double? = null,
    val jitterMs: Double? = null
)

/**
 * مدل دامنه یک جلسه پینگ ذخیره‌شده
 */
data class PingSession(
    val id: Long = 0,
    val targetHost: String,
    val resolvedIp: String,
    val timestampMillis: Long,
    val packetCount: Int,
    val packetSizeBytes: Int,
    val intervalSeconds: Float,
    val timeoutSeconds: Int,
    val sentCount: Int,
    val receivedCount: Int,
    val lostCount: Int,
    val packetLossPercent: Double,
    val avgTimeMs: Double?,
    val minTimeMs: Double?,
    val maxTimeMs: Double?,
    val jitterMs: Double?
)

/**
 * جلسه پینگ به همراه فهرست کامل نتایج بسته‌های آن
 */
data class PingSessionWithResults(
    val session: PingSession,
    val results: List<PingPacketResult>
)

/**
 * آمار تجمعی برای هر میزبان جهت نمایش در تب آمار میزبان‌ها و مقایسه
 */
data class HostStatSummary(
    val host: String,
    val totalTests: Int,
    val overallAvgMs: Double?,
    val bestTimeMs: Double?,
    val worstTimeMs: Double?,
    val avgLossPercent: Double,
    val trendPoints: List<HostTrendPoint>
)

/**
 * یک نقطه زمانی در نمودار روند تأخیر یک میزبان
 */
data class HostTrendPoint(
    val timestampMillis: Long,
    val avgTimeMs: Double,
    val lossPercent: Double
)

/**
 * نوع اتصال شبکه دستگاه
 */
enum class NetworkType {
    WIFI,
    MOBILE,
    ETHERNET,
    VPN,
    NONE
}

/**
 * وضعیت فعلی اتصال شبکه
 */
enum class ConnectionStatus {
    CONNECTED,
    LIMITED,
    DISCONNECTED
}

/**
 * خلاصه کامل اطلاعات شبکه دستگاه
 */
data class NetworkInfo(
    val networkType: NetworkType = NetworkType.NONE,
    val connectionStatus: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val ssid: String? = null,
    val ipv4Address: String? = null,
    val ipv6Address: String? = null,
    val gatewayAddress: String? = null,
    val dnsServers: List<String> = emptyList(),
    val wifiSignalDbm: Int? = null,
    val wifiSignalLevel: Int = 0, // 0 تا 4
    val linkSpeedMbps: Int? = null,
    val lastUpdatedMillis: Long = System.currentTimeMillis()
)

/**
 * حالت پوسته برنامه
 */
enum class AppThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

/**
 * وضعیت زنده اجرای پینگ (مشترک میان سرویس پس‌زمینه و ViewModel)
 */
data class ActivePingState(
    val isRunning: Boolean = false,
    val targetHost: String = "",
    val resolvedIp: String = "",
    val totalPackets: Int = 0,
    val packets: List<PingPacketResult> = emptyList(),
    val statistics: PingStatistics = PingStatistics(),
    val errorMessage: String? = null,
    val lastCompletedSessionId: Long? = null
)
