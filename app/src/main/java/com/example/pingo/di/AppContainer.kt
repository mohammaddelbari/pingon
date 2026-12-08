package com.example.pingo.di

import android.content.Context
import com.example.pingo.data.local.PingoDatabase
import com.example.pingo.data.network.NetworkInfoProvider
import com.example.pingo.data.preferences.SettingsDataStore
import com.example.pingo.data.repository.PingRepository
import com.example.pingo.domain.usecase.ComputePingStatsUseCase
import com.example.pingo.domain.usecase.ExecutePingUseCase
import com.example.pingo.notification.NotificationHelper

/**
 * مخزن تزریق وابستگی دستی (Constructor Injection Container)
 * تمامی وابستگی‌های لایه‌های داده، دامنه و سرویس‌ها را به صورت تک‌نمونه مدیریت می‌کند.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: PingoDatabase by lazy { PingoDatabase.create(appContext) }
    val settingsDataStore: SettingsDataStore by lazy { SettingsDataStore(appContext) }
    val networkInfoProvider: NetworkInfoProvider by lazy { NetworkInfoProvider(appContext) }
    val notificationHelper: NotificationHelper by lazy { NotificationHelper(appContext) }
    val executePingUseCase: ExecutePingUseCase by lazy { ExecutePingUseCase() }
    val computePingStatsUseCase: ComputePingStatsUseCase by lazy { ComputePingStatsUseCase() }

    val pingRepository: PingRepository by lazy {
        PingRepository(
            context = appContext,
            pingDao = database.pingDao(),
            settingsDataStore = settingsDataStore,
            networkInfoProvider = networkInfoProvider,
            executePingUseCase = executePingUseCase,
            computePingStatsUseCase = computePingStatsUseCase,
            notificationHelper = notificationHelper
        )
    }
}
