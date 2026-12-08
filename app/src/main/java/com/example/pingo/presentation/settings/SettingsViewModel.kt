package com.example.pingo.presentation.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.pingo.data.preferences.AppPreferences
import com.example.pingo.data.repository.PingRepository
import com.example.pingo.domain.model.AppThemeMode
import com.example.pingo.service.ScheduledPingWorker
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel صفحه تنظیمات برنامه (پوسته، رنگ پویا Material You، و پایش دوره‌ای)
 */
class SettingsViewModel(
    private val appContext: Context,
    private val repository: PingRepository
) : ViewModel() {

    val appPreferences: StateFlow<AppPreferences> = repository.appPreferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppPreferences()
    )

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            repository.setDynamicColor(enabled)
        }
    }

    fun setPeriodicMonitorEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setPeriodicMonitorEnabled(enabled)
            if (enabled) {
                ScheduledPingWorker.schedule(appContext)
            } else {
                ScheduledPingWorker.cancel(appContext)
            }
        }
    }

    class Factory(
        private val appContext: Context,
        private val repository: PingRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(appContext, repository) as T
        }
    }
}
