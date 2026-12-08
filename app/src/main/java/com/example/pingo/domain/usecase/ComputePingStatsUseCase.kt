package com.example.pingo.domain.usecase

import com.example.pingo.domain.model.PacketStatus
import com.example.pingo.domain.model.PingPacketResult
import com.example.pingo.domain.model.PingStatistics
import kotlin.math.abs

/**
 * محاسبه دقیق آمار خلاصه پینگ:
 * میانگین، کمینه، بیشینه، تعداد ارسالی/دریافتی/ازدست‌رفته، درصد اتلاف و جیتر (نوسان)
 */
class ComputePingStatsUseCase {

    operator fun invoke(results: List<PingPacketResult>): PingStatistics {
        if (results.isEmpty()) return PingStatistics()

        val sent = results.size
        val successful = results.filter { it.status == PacketStatus.SUCCESS && it.responseTimeMs != null }
        val received = successful.size
        val lost = sent - received
        val lossPercent = if (sent > 0) (lost.toDouble() / sent.toDouble()) * 100.0 else 0.0

        val times = successful.mapNotNull { it.responseTimeMs }
        val avg = if (times.isNotEmpty()) times.average() else null
        val min = times.minOrNull()
        val max = times.maxOrNull()

        // محاسبه جیتر بر اساس میانگین قدرمطلق اختلاف بسته‌های متوالی (RFC 3550 simplified)
        val jitter = if (times.size >= 2) {
            var diffSum = 0.0
            for (i in 1 until times.size) {
                diffSum += abs(times[i] - times[i - 1])
            }
            diffSum / (times.size - 1)
        } else if (times.size == 1) {
            0.0
        } else {
            null
        }

        return PingStatistics(
            sent = sent,
            received = received,
            lost = lost,
            packetLossPercent = lossPercent,
            avgTimeMs = avg,
            minTimeMs = min,
            maxTimeMs = max,
            jitterMs = jitter
        )
    }
}
