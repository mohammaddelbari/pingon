package com.example.pingo.data.repository

import android.content.Context
import com.example.R
import com.example.pingo.data.local.PingDao
import com.example.pingo.data.local.toDomain
import com.example.pingo.data.local.toEntity
import com.example.pingo.data.network.NetworkInfoProvider
import com.example.pingo.data.preferences.AppPreferences
import com.example.pingo.data.preferences.SettingsDataStore
import com.example.pingo.domain.model.ActivePingState
import com.example.pingo.domain.model.AppThemeMode
import com.example.pingo.domain.model.HostStatSummary
import com.example.pingo.domain.model.HostTrendPoint
import com.example.pingo.domain.model.NetworkInfo
import com.example.pingo.domain.model.PingConfig
import com.example.pingo.domain.model.PingPacketResult
import com.example.pingo.domain.model.PingSession
import com.example.pingo.domain.model.PingSessionWithResults
import com.example.pingo.domain.usecase.ComputePingStatsUseCase
import com.example.pingo.domain.usecase.ExecutePingUseCase
import com.example.pingo.domain.usecase.PingErrorType
import com.example.pingo.domain.usecase.PingExecutionEvent
import com.example.pingo.notification.NotificationHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * مخزن مرکزی (Repository) برنامه پینگو:
 * هماهنگ‌کننده پایگاه داده Room، تنظیمات DataStore، موتور اجرای پینگ،
 * پایش شبکه و وضعیت زنده مشترک بین UI و سرویس پیش‌زمینه
 */
class PingRepository(
    private val context: Context,
    private val pingDao: PingDao,
    private val settingsDataStore: SettingsDataStore,
    private val networkInfoProvider: NetworkInfoProvider,
    private val executePingUseCase: ExecutePingUseCase,
    private val computePingStatsUseCase: ComputePingStatsUseCase,
    private val notificationHelper: NotificationHelper
) {
    private val repositoryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _activePingState = MutableStateFlow(ActivePingState())
    val activePingState: StateFlow<ActivePingState> = _activePingState.asStateFlow()

    private var currentPingJob: Job? = null

    val pingConfigFlow: Flow<PingConfig> = settingsDataStore.pingConfigFlow
    val appPreferencesFlow: Flow<AppPreferences> = settingsDataStore.appPreferencesFlow
    val networkInfoFlow: Flow<NetworkInfo> = networkInfoProvider.observeNetworkChanges()
    val currentNetworkInfo: StateFlow<NetworkInfo> = networkInfoProvider.networkInfo

    val allSessionsFlow: Flow<List<PingSession>> =
        pingDao.getAllSessions().map { entities -> entities.map { it.toDomain() } }

    /**
     * جریان آمار تجمعی تمامی میزبان‌ها برای تب آمار میزبان‌ها و مقایسه
     */
    val hostStatsFlow: Flow<List<HostStatSummary>> = allSessionsFlow.map { sessions ->
        sessions.groupBy { it.targetHost }.map { (host, hostSessions) ->
            val chronological = hostSessions.sortedBy { it.timestampMillis }
            val validAvgs = chronological.mapNotNull { it.avgTimeMs }
            val validMins = chronological.mapNotNull { it.minTimeMs }
            val validMaxs = chronological.mapNotNull { it.maxTimeMs }
            val avgLoss = chronological.map { it.packetLossPercent }.average()

            val trendPoints = chronological.mapNotNull { s ->
                s.avgTimeMs?.let { avg ->
                    HostTrendPoint(
                        timestampMillis = s.timestampMillis,
                        avgTimeMs = avg,
                        lossPercent = s.packetLossPercent
                    )
                }
            }

            HostStatSummary(
                host = host,
                totalTests = hostSessions.size,
                overallAvgMs = if (validAvgs.isNotEmpty()) validAvgs.average() else null,
                bestTimeMs = validMins.minOrNull(),
                worstTimeMs = validMaxs.maxOrNull(),
                avgLossPercent = if (avgLoss.isNaN()) 0.0 else avgLoss,
                trendPoints = trendPoints
            )
        }.sortedByDescending { it.totalTests }
    }

    fun getSessionWithResults(sessionId: Long): Flow<PingSessionWithResults?> =
        pingDao.getSessionWithResults(sessionId).map { it?.toDomain() }

    suspend fun savePingConfig(config: PingConfig) = settingsDataStore.savePingConfig(config)
    suspend fun setThemeMode(mode: AppThemeMode) = settingsDataStore.setThemeMode(mode)
    suspend fun setDynamicColor(enabled: Boolean) = settingsDataStore.setDynamicColor(enabled)
    suspend fun setPeriodicMonitorEnabled(enabled: Boolean) =
        settingsDataStore.setPeriodicMonitorEnabled(enabled)

    fun refreshNetworkInfo(): NetworkInfo = networkInfoProvider.refresh()
    fun isNetworkConnected(): Boolean = networkInfoProvider.isNetworkConnected()

    suspend fun deleteSession(sessionId: Long) = pingDao.deleteSessionById(sessionId)
    suspend fun clearAllHistory() = pingDao.clearAllSessions()

    fun clearError() {
        _activePingState.update { it.copy(errorMessage = null) }
    }

    /**
     * اجرای کامل جلسه پینگ در مخزن با به‌روزرسانی لحظه‌ای وضعیت، ذخیره خودکار در Room
     * و ارسال اعلان‌های وضعیت، تکمیل و هشدار
     */
    fun startPingExecution(
        sanitizedHost: String,
        config: PingConfig,
        onProgressNotification: ((host: String, avgMs: Double?, sent: Int, total: Int) -> Unit)? = null,
        onFinished: (() -> Unit)? = null
    ) {
        currentPingJob?.cancel()
        val startTimestamp = System.currentTimeMillis()
        val collectedPackets = mutableListOf<PingPacketResult>()
        var resolvedIp = sanitizedHost
        var encounteredError = false

        _activePingState.value = ActivePingState(
            isRunning = true,
            targetHost = sanitizedHost,
            resolvedIp = "",
            totalPackets = config.packetCount,
            packets = emptyList(),
            statistics = computePingStatsUseCase(emptyList()),
            errorMessage = null,
            lastCompletedSessionId = null
        )

        currentPingJob = repositoryScope.launch {
            settingsDataStore.savePingConfig(config.copy(host = sanitizedHost))

            if (config.showInStatusBar) {
                onProgressNotification?.invoke(sanitizedHost, null, 0, config.packetCount)
                    ?: notificationHelper.updateOngoingNotification(
                        host = sanitizedHost,
                        avgMs = null,
                        sent = 0,
                        total = config.packetCount
                    )
            }

            try {
                val connected = networkInfoProvider.isNetworkConnected()
                if (!connected) {
                    encounteredError = true
                    notificationHelper.showDisconnectAlert()
                    _activePingState.update {
                        it.copy(
                            isRunning = false,
                            errorMessage = context.getString(R.string.error_no_internet)
                        )
                    }
                    return@launch
                }

                executePingUseCase(
                    sanitizedHost = sanitizedHost,
                    config = config,
                    hasNetworkConnection = true
                ).collect { event ->
                    when (event) {
                        is PingExecutionEvent.HostResolved -> {
                            resolvedIp = event.resolvedIp
                            _activePingState.update { it.copy(resolvedIp = resolvedIp) }
                        }

                        is PingExecutionEvent.PacketReceived -> {
                            collectedPackets.add(event.packet)
                            val stats = computePingStatsUseCase(collectedPackets)
                            _activePingState.update {
                                it.copy(
                                    packets = collectedPackets.toList(),
                                    statistics = stats
                                )
                            }

                            if (config.showInStatusBar) {
                                onProgressNotification?.invoke(
                                    sanitizedHost,
                                    stats.avgTimeMs,
                                    stats.sent,
                                    config.packetCount
                                ) ?: notificationHelper.updateOngoingNotification(
                                    host = sanitizedHost,
                                    avgMs = stats.avgTimeMs,
                                    sent = stats.sent,
                                    total = config.packetCount
                                )
                            }

                            // بررسی قطع ناگهانی شبکه در حین اجرای پینگ
                            if (!networkInfoProvider.isNetworkConnected()) {
                                notificationHelper.showDisconnectAlert()
                            }
                        }

                        is PingExecutionEvent.Error -> {
                            encounteredError = true
                            val message = when (event.errorType) {
                                PingErrorType.NO_INTERNET -> {
                                    notificationHelper.showDisconnectAlert()
                                    context.getString(R.string.error_no_internet)
                                }
                                PingErrorType.DNS_FAILURE -> context.getString(R.string.error_dns_resolution)
                                PingErrorType.UNKNOWN -> context.getString(R.string.error_unknown)
                            }
                            _activePingState.update {
                                it.copy(
                                    isRunning = false,
                                    errorMessage = message
                                )
                            }
                        }
                    }
                }
            } catch (_: CancellationException) {
                // لغو توسط کاربر؛ بسته‌های ارسال‌شده تا این لحظه ذخیره می‌شوند
            } finally {
                val finalStats = computePingStatsUseCase(collectedPackets)
                var savedSessionId: Long? = null

                // ذخیره خودکار جلسه در Room در صورت ارسال حداقل یک بسته
                if (collectedPackets.isNotEmpty()) {
                    val session = PingSession(
                        targetHost = sanitizedHost,
                        resolvedIp = resolvedIp,
                        timestampMillis = startTimestamp,
                        packetCount = config.packetCount,
                        packetSizeBytes = config.packetSizeBytes,
                        intervalSeconds = config.intervalSeconds,
                        timeoutSeconds = config.timeoutSeconds,
                        sentCount = finalStats.sent,
                        receivedCount = finalStats.received,
                        lostCount = finalStats.lost,
                        packetLossPercent = finalStats.packetLossPercent,
                        avgTimeMs = finalStats.avgTimeMs,
                        minTimeMs = finalStats.minTimeMs,
                        maxTimeMs = finalStats.maxTimeMs,
                        jitterMs = finalStats.jitterMs
                    )
                    savedSessionId = runCatching {
                        pingDao.insertSessionWithResults(
                            session = session.toEntity(),
                            results = collectedPackets.map { it.toEntity(0L) }
                        )
                    }.getOrNull()

                    // هشدار در صورت اتلاف بیش از ۵۰٪ بسته‌ها
                    if (finalStats.packetLossPercent > 50.0) {
                        notificationHelper.showHighPacketLossAlert(
                            host = sanitizedHost,
                            lossPercent = finalStats.packetLossPercent
                        )
                    }

                    // اعلان تکمیل پینگ
                    if (!encounteredError && (config.runInBackground || config.showInStatusBar)) {
                        notificationHelper.showCompletionNotification(
                            host = sanitizedHost,
                            received = finalStats.received,
                            sent = finalStats.sent,
                            sessionId = savedSessionId
                        )
                    }
                }

                if (onProgressNotification == null) {
                    notificationHelper.cancelOngoingNotification()
                }

                _activePingState.update {
                    it.copy(
                        isRunning = false,
                        statistics = finalStats,
                        lastCompletedSessionId = savedSessionId
                    )
                }

                onFinished?.invoke()
            }
        }
    }

    /**
     * توقف فوری پینگ در حال اجرا از طریق لغو کوروتین
     */
    fun stopPingExecution() {
        currentPingJob?.cancel()
        currentPingJob = null
        notificationHelper.cancelOngoingNotification()
        _activePingState.update { it.copy(isRunning = false) }
    }
}
