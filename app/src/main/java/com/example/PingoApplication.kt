package com.example

import android.app.Application
import com.example.pingo.di.AppContainer

/**
 * کلاس اصلی Application برنامه پینگو
 * مسئول مقداردهی AppContainer و ساخت کانال‌های اعلان در زمان شروع برنامه
 */
class PingoApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notificationHelper.createNotificationChannels()
    }
}
