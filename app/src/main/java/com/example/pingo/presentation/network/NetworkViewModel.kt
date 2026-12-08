package com.example.pingo.presentation.network

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.pingo.data.preferences.AppPreferences
import com.example.pingo.data.repository.PingRepository
import com.example.pingo.domain.model.NetworkInfo
import com.example.pingo.service.ScheduledPingWorker
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel صفحه اطلاعات شبکه:
 * شنود زنده تغییرات شبکه، به‌روزرسانی دستی و مدیریت پایش دوره‌ای WorkManager
 */
class NetworkViewModel(
    private val appContext: Context,
    private val repository: PingRepository
) : ViewModel() {

    val networkInfo: StateFlow<NetworkInfo> = repository.networkInfoFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = repository.currentNetworkInfo.value
    )

    val appPreferences: StateFlow<AppPreferences> = repository.appPreferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppPreferences()
    )

    fun refresh() {
        repository.refreshNetworkInfo()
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
            return NetworkViewModel(appContext, repository) as T
        }
    }
}
