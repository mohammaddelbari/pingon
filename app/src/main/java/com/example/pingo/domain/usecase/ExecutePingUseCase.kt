package com.example.pingo.domain.usecase

import com.example.pingo.domain.model.PacketStatus
import com.example.pingo.domain.model.PingConfig
import com.example.pingo.domain.model.PingPacketResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Inet6Address
import java.net.InetAddress
import java.net.UnknownHostException
import kotlin.math.roundToLong

/**
 * رویدادهای منتشرشده هنگام اجرای زنده پینگ
 */
sealed class PingExecutionEvent {
    data class HostResolved(val resolvedIp: String, val isIpv6: Boolean) : PingExecutionEvent()
    data class PacketReceived(val packet: PingPacketResult) : PingExecutionEvent()
    data class Error(val errorType: PingErrorType) : PingExecutionEvent()
}

/**
 * انواع خطاهای ممکن در اجرای پینگ
 */
enum class PingErrorType {
    NO_INTERNET,
    DNS_FAILURE,
    UNKNOWN
}

/**
 * موتور اجرای پینگ روی Dispatchers.IO با پشتیبانی از IPv4 و IPv6:
 * ابتدا از دستور سیستمی ping / ping6 (برای دریافت دقیق TTL و RTT) استفاده می‌کند
 * و در صورت عدم دسترسی یا محدودیت سیستمی، به‌صورت خودکار به InetAddress.isReachable() تکیه می‌کند.
 * قابلیت توقف فوری از طریق لغو کوروتین (Coroutine Cancellation) را دارد.
 */
class ExecutePingUseCase {

    private val ttlRegex = Regex("ttl=(\\d+)", RegexOption.IGNORE_CASE)
    private val timeRegex = Regex("time=([\\d.]+)\\s*ms", RegexOption.IGNORE_CASE)

    operator fun invoke(
        sanitizedHost: String,
        config: PingConfig,
        hasNetworkConnection: Boolean
    ): Flow<PingExecutionEvent> = flow {
        if (!hasNetworkConnection) {
            emit(PingExecutionEvent.Error(PingErrorType.NO_INTERNET))
            return@flow
        }

        // ترجمه نام دامنه به آدرس IP (پشتیبانی از IPv4 و IPv6)
        val inetAddress: InetAddress = try {
            InetAddress.getByName(sanitizedHost)
        } catch (_: UnknownHostException) {
            emit(PingExecutionEvent.Error(PingErrorType.DNS_FAILURE))
            return@flow
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emit(PingExecutionEvent.Error(PingErrorType.UNKNOWN))
            return@flow
        }

        val resolvedIp = inetAddress.hostAddress ?: sanitizedHost
        val isIpv6 = inetAddress is Inet6Address
        emit(PingExecutionEvent.HostResolved(resolvedIp = resolvedIp, isIpv6 = isIpv6))

        val intervalMs = (config.intervalSeconds * 1000f).roundToLong().coerceAtLeast(200L)
        val timeoutSec = config.timeoutSeconds.coerceIn(1, 30)
        // محدودیت امنیتی اندازه بسته برای جلوگیری از خطای بافر سیستم
        val packetSize = config.packetSizeBytes.coerceIn(32, 65500)

        for (seq in 1..config.packetCount) {
            if (!currentCoroutineContext().isActive) break

            val packetResult = executeSinglePacket(
                seq = seq,
                host = resolvedIp,
                inetAddress = inetAddress,
                isIpv6 = isIpv6,
                packetSize = packetSize,
                timeoutSec = timeoutSec
            )

            emit(PingExecutionEvent.PacketReceived(packetResult))

            if (seq < config.packetCount && currentCoroutineContext().isActive) {
                delay(intervalMs)
            }
        }
    }.flowOn(Dispatchers.IO)

    /**
     * ارسال یک بسته پینگ با دستور سیستمی و جایگزینی خودکار با InetAddress.isReachable
     */
    private fun executeSinglePacket(
        seq: Int,
        host: String,
        inetAddress: InetAddress,
        isIpv6: Boolean,
        packetSize: Int,
        timeoutSec: Int
    ): PingPacketResult {
        val systemPingResult = runSystemPingOnce(
            seq = seq,
            host = host,
            isIpv6 = isIpv6,
            packetSize = packetSize,
            timeoutSec = timeoutSec
        )
        if (systemPingResult != null) {
            return systemPingResult
        }

        // روش جایگزین در صورت محدودیت دسترسی به باینری ping در برخی دستگاه‌ها
        return runInetReachableOnce(
            seq = seq,
            inetAddress = inetAddress,
            resolvedIp = host,
            timeoutSec = timeoutSec
        )
    }

    /**
     * اجرای تک‌بسته‌ای دستور ping سیستمی اندروید (/system/bin/ping یا ping6)
     */
    private fun runSystemPingOnce(
        seq: Int,
        host: String,
        isIpv6: Boolean,
        packetSize: Int,
        timeoutSec: Int
    ): PingPacketResult? {
        var process: Process? = null
        return try {
            val binary = if (isIpv6) "/system/bin/ping6" else "/system/bin/ping"
            val safeSize = if (isIpv6) packetSize.coerceAtMost(65480) else packetSize.coerceAtMost(65500)
            val command = listOf(
                binary,
                "-c", "1",
                "-W", timeoutSec.toString(),
                "-s", safeSize.toString(),
                host
            )
            val startNanos = System.nanoTime()
            process = ProcessBuilder(command)
                .redirectErrorStream(true)
                .start()

            val outputLines = mutableListOf<String>()
            BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                var line = reader.readLine()
                while (line != null) {
                    outputLines.add(line)
                    line = reader.readLine()
                }
            }

            val exitCode = process.waitFor()
            val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000.0
            val fullOutput = outputLines.joinToString("\n")

            if (exitCode == 0) {
                val parsedTime = timeRegex.find(fullOutput)?.groupValues?.get(1)?.toDoubleOrNull()
                    ?: elapsedMs
                val parsedTtl = ttlRegex.find(fullOutput)?.groupValues?.get(1)?.toIntOrNull()
                PingPacketResult(
                    sequenceNumber = seq,
                    responseTimeMs = parsedTime,
                    ttl = parsedTtl,
                    status = PacketStatus.SUCCESS,
                    resolvedIp = host
                )
            } else {
                // اگر دستور اجرا شده اما پاسخی نیامده (اتلاف بسته یا پایان مهلت)
                val status = if (fullOutput.contains("100% packet loss", ignoreCase = true) ||
                    fullOutput.contains("0 received", ignoreCase = true) ||
                    elapsedMs >= (timeoutSec * 800)
                ) {
                    PacketStatus.TIMEOUT
                } else if (fullOutput.contains("Operation not permitted", ignoreCase = true) ||
                    fullOutput.contains("Permission denied", ignoreCase = true)
                ) {
                    // اگر دسترسی ICMP مسدود است، null برمی‌گردانیم تا به isReachable برود
                    return null
                } else {
                    PacketStatus.FAILED
                }
                PingPacketResult(
                    sequenceNumber = seq,
                    responseTimeMs = null,
                    ttl = null,
                    status = status,
                    resolvedIp = host
                )
            }
        } catch (e: InterruptedException) {
            process?.destroyForcibly()
            throw CancellationException("اجرای پینگ لغو شد", e)
        } catch (_: Exception) {
            // باینری یافت نشد یا خطای سیستمی؛ انتقال به روش جایگزین
            null
        } finally {
            process?.destroy()
        }
    }

    /**
     * روش جایگزین استاندارد جاوا/اندروید با InetAddress.isReachable
     */
    private fun runInetReachableOnce(
        seq: Int,
        inetAddress: InetAddress,
        resolvedIp: String,
        timeoutSec: Int
    ): PingPacketResult {
        return try {
            val startNanos = System.nanoTime()
            val reachable = inetAddress.isReachable(timeoutSec * 1000)
            val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000.0
            if (reachable) {
                PingPacketResult(
                    sequenceNumber = seq,
                    responseTimeMs = elapsedMs,
                    ttl = null,
                    status = PacketStatus.SUCCESS,
                    resolvedIp = resolvedIp
                )
            } else {
                PingPacketResult(
                    sequenceNumber = seq,
                    responseTimeMs = null,
                    ttl = null,
                    status = PacketStatus.TIMEOUT,
                    resolvedIp = resolvedIp
                )
            }
        } catch (_: Exception) {
            PingPacketResult(
                sequenceNumber = seq,
                responseTimeMs = null,
                ttl = null,
                status = PacketStatus.FAILED,
                resolvedIp = resolvedIp
            )
        }
    }
}
