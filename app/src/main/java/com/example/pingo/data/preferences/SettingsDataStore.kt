package com.example.pingo.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.pingo.domain.model.AppThemeMode
import com.example.pingo.domain.model.PingConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.pingoDataStore: DataStore<Preferences> by preferencesDataStore(name = "pingo_settings")

/**
 * تنظیمات ظاهری و پایش پس‌زمینه برنامه
 */
data class AppPreferences(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val periodicMonitorEnabled: Boolean = false
)

/**
 * مدیریت ذخیره‌سازی تنظیمات آخرین پینگ و تنظیمات برنامه با DataStore Preferences
 */
class SettingsDataStore(private val context: Context) {

    private object Keys {
        val LAST_HOST = stringPreferencesKey("last_host")
        val PACKET_COUNT = intPreferencesKey("packet_count")
        val PACKET_SIZE = intPreferencesKey("packet_size")
        val INTERVAL_SEC = floatPreferencesKey("interval_seconds")
        val TIMEOUT_SEC = intPreferencesKey("timeout_seconds")
        val RUN_IN_BACKGROUND = booleanPreferencesKey("run_in_background")
        val SHOW_IN_STATUS_BAR = booleanPreferencesKey("show_in_status_bar")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val PERIODIC_MONITOR = booleanPreferencesKey("periodic_monitor")
    }

    /**
     * جریان تنظیمات آخرین پینگ ذخیره‌شده برای بازیابی خودکار در اجرای بعدی
     */
    val pingConfigFlow: Flow<PingConfig> = context.pingoDataStore.data.map { prefs ->
        PingConfig(
            host = prefs[Keys.LAST_HOST] ?: "8.8.8.8",
            packetCount = (prefs[Keys.PACKET_COUNT] ?: 4).coerceIn(1, 100),
            packetSizeBytes = (prefs[Keys.PACKET_SIZE] ?: 56).coerceIn(32, 65500),
            intervalSeconds = (prefs[Keys.INTERVAL_SEC] ?: 1.0f).coerceIn(0.2f, 5.0f),
            timeoutSeconds = (prefs[Keys.TIMEOUT_SEC] ?: 5).coerceIn(1, 30),
            runInBackground = prefs[Keys.RUN_IN_BACKGROUND] ?: false,
            showInStatusBar = prefs[Keys.SHOW_IN_STATUS_BAR] ?: true
        )
    }

    /**
     * جریان تنظیمات ظاهری و پایش پس‌زمینه
     */
    val appPreferencesFlow: Flow<AppPreferences> = context.pingoDataStore.data.map { prefs ->
        val themeStr = prefs[Keys.THEME_MODE] ?: AppThemeMode.SYSTEM.name
        AppPreferences(
            themeMode = runCatching { AppThemeMode.valueOf(themeStr) }.getOrDefault(AppThemeMode.SYSTEM),
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: true,
            periodicMonitorEnabled = prefs[Keys.PERIODIC_MONITOR] ?: false
        )
    }

    suspend fun savePingConfig(config: PingConfig) {
        context.pingoDataStore.edit { prefs ->
            prefs[Keys.LAST_HOST] = config.host
            prefs[Keys.PACKET_COUNT] = config.packetCount.coerceIn(1, 100)
            prefs[Keys.PACKET_SIZE] = config.packetSizeBytes.coerceIn(32, 65500)
            prefs[Keys.INTERVAL_SEC] = config.intervalSeconds.coerceIn(0.2f, 5.0f)
            prefs[Keys.TIMEOUT_SEC] = config.timeoutSeconds.coerceIn(1, 30)
            prefs[Keys.RUN_IN_BACKGROUND] = config.runInBackground
            prefs[Keys.SHOW_IN_STATUS_BAR] = config.showInStatusBar
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.pingoDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.pingoDataStore.edit { prefs ->
            prefs[Keys.DYNAMIC_COLOR] = enabled
        }
    }

    suspend fun setPeriodicMonitorEnabled(enabled: Boolean) {
        context.pingoDataStore.edit { prefs ->
            prefs[Keys.PERIODIC_MONITOR] = enabled
        }
    }
}
