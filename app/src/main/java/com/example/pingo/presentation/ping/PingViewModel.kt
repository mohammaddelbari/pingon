package com.example.pingo.presentation.ping

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.pingo.data.repository.PingRepository
import com.example.pingo.domain.model.ActivePingState
import com.example.pingo.domain.model.NetworkInfo
import com.example.pingo.domain.model.PingConfig
import com.example.pingo.service.PingForegroundService
import com.example.pingo.util.HostValidator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PingUiState(
    val config: PingConfig = PingConfig(),
    val hostInput: String = "8.8.8.8",
    val validationError: String? = null,
    val isAdvancedExpanded: Boolean = false
)

/**
 * ViewModel صفحه اصلی پینگ:
 * مدیریت ورودی میزبان، تنظیمات پیشرفته، بازیابی آخرین تنظیمات از DataStore،
 * و شروع/توقف پینگ در پیش‌زمینه یا پس‌زمینه
 */
class PingViewModel(
    private val appContext: Context,
    private val repository: PingRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(PingUiState())
    val uiState: StateFlow<PingUiState> = _uiState.asStateFlow()

    val activePingState: StateFlow<ActivePingState> = repository.activePingState

    val networkInfo: StateFlow<NetworkInfo> = repository.networkInfoFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = repository.currentNetworkInfo.value
    )

    init {
        // بازیابی خودکار آخرین تنظیمات پینگ از DataStore هنگام اجرای برنامه
        viewModelScope.launch {
            val savedConfig = repository.pingConfigFlow.first()
            _uiState.update {
                it.copy(
                    config = savedConfig,
                    hostInput = savedConfig.host
                )
            }
        }
    }

    fun onHostChanged(newValue: String) {
        _uiState.update {
            it.copy(
                hostInput = newValue,
                validationError = null,
                config = it.config.copy(host = newValue)
            )
        }
        repository.clearError()
    }

    fun onSelectQuickHost(host: String) {
        onHostChanged(host)
    }

    fun toggleAdvancedExpanded() {
        _uiState.update { it.copy(isAdvancedExpanded = !it.isAdvancedExpanded) }
    }

    fun onPacketCountChanged(count: Int) {
        updateConfig { it.copy(packetCount = count.coerceIn(1, 100)) }
    }

    fun onPacketSizeChanged(sizeBytes: Int) {
        updateConfig { it.copy(packetSizeBytes = sizeBytes.coerceIn(32, 65500)) }
    }

    fun onIntervalChanged(seconds: Float) {
        val rounded = ((seconds * 10).toInt() / 10f).coerceIn(0.2f, 5.0f)
        updateConfig { it.copy(intervalSeconds = rounded) }
    }

    fun onTimeoutChanged(seconds: Int) {
        updateConfig { it.copy(timeoutSeconds = seconds.coerceIn(1, 30)) }
    }

    fun onRunInBackgroundChanged(enabled: Boolean) {
        updateConfig { it.copy(runInBackground = enabled) }
    }

    fun onShowInStatusBarChanged(enabled: Boolean) {
        updateConfig { it.copy(showInStatusBar = enabled) }
    }

    private fun updateConfig(transform: (PingConfig) -> PingConfig) {
        val updated = transform(_uiState.value.config)
        _uiState.update { it.copy(config = updated) }
        viewModelScope.launch {
            repository.savePingConfig(updated)
        }
    }

    fun refreshNetwork() {
        repository.refreshNetworkInfo()
    }

    /**
     * اعتبارسنجی ورودی و شروع اجرای پینگ (از طریق سرویس پس‌زمینه یا اجرای مستقیم در مخزن)
     */
    fun startPing() {
        val rawHost = _uiState.value.hostInput
        when (val validation = HostValidator.validate(rawHost)) {
            HostValidator.ValidationResult.Empty -> {
                _uiState.update {
                    it.copy(validationError = appContext.getString(R.string.error_empty_host))
                }
                return
            }

            HostValidator.ValidationResult.InvalidFormat -> {
                _uiState.update {
                    it.copy(validationError = appContext.getString(R.string.error_invalid_host))
                }
                return
            }

            is HostValidator.ValidationResult.Valid -> {
                _uiState.update {
                    it.copy(
                        validationError = null,
                        hostInput = validation.sanitizedHost,
                        config = it.config.copy(host = validation.sanitizedHost)
                    )
                }

                val currentConfig = _uiState.value.config.copy(host = validation.sanitizedHost)
                if (currentConfig.runInBackground) {
                    PingForegroundService.start(
                        context = appContext,
                        host = validation.sanitizedHost,
                        config = currentConfig
                    )
                } else {
                    repository.startPingExecution(
                        sanitizedHost = validation.sanitizedHost,
                        config = currentConfig
                    )
                }
            }
        }
    }

    /**
     * توقف فوری پینگ در حال اجرا
     */
    fun stopPing() {
        repository.stopPingExecution()
        PingForegroundService.stop(appContext)
    }

    /**
     * بارگذاری یک میزبان از تاریخچه و اجرای مجدد پینگ
     */
    fun repingHost(host: String) {
        onHostChanged(host)
        startPing()
    }

    class Factory(
        private val appContext: Context,
        private val repository: PingRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PingViewModel(appContext, repository) as T
        }
    }
}
