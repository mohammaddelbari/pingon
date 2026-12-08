package com.example.pingo.presentation.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.pingo.data.repository.PingRepository
import com.example.pingo.domain.model.HostStatSummary
import com.example.pingo.domain.model.PingSession
import com.example.pingo.domain.model.PingSessionWithResults
import com.example.pingo.util.PersianUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class HistoryFilter {
    ALL,
    SUCCESS_ONLY,
    WITH_LOSS,
    TODAY,
    LAST_WEEK
}

/**
 * ViewModel صفحه تاریخچه و آمار میزبان‌ها:
 * مدیریت جستجو، فیلتر بر اساس تاریخ/موفقیت/آدرس، حذف تکی یا کلی،
 * آمار تجمعی میزبان‌ها و مقایسه دو میزبان
 */
class HistoryViewModel(
    private val repository: PingRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _activeFilter = MutableStateFlow(HistoryFilter.ALL)
    val activeFilter: StateFlow<HistoryFilter> = _activeFilter.asStateFlow()

    private val _selectedCompareHostA = MutableStateFlow<String?>(null)
    val selectedCompareHostA: StateFlow<String?> = _selectedCompareHostA.asStateFlow()

    private val _selectedCompareHostB = MutableStateFlow<String?>(null)
    val selectedCompareHostB: StateFlow<String?> = _selectedCompareHostB.asStateFlow()

    val filteredSessions: StateFlow<List<PingSession>> = combine(
        repository.allSessionsFlow,
        _searchQuery,
        _activeFilter
    ) { sessions, query, filter ->
        val trimmed = query.trim().lowercase()
        sessions.filter { session ->
            val matchesFilter = when (filter) {
                HistoryFilter.ALL -> true
                HistoryFilter.SUCCESS_ONLY -> session.packetLossPercent == 0.0 && session.receivedCount > 0
                HistoryFilter.WITH_LOSS -> session.packetLossPercent > 0.0
                HistoryFilter.TODAY -> PersianUtils.isToday(session.timestampMillis)
                HistoryFilter.LAST_WEEK -> PersianUtils.isWithinLastWeek(session.timestampMillis)
            }
            val matchesQuery = if (trimmed.isEmpty()) {
                true
            } else {
                val jalaliDate = PersianUtils.formatJalaliDateTime(session.timestampMillis).lowercase()
                session.targetHost.lowercase().contains(trimmed) ||
                    session.resolvedIp.lowercase().contains(trimmed) ||
                    jalaliDate.contains(trimmed)
            }
            matchesFilter && matchesQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val hostStats: StateFlow<List<HostStatSummary>> = repository.hostStatsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun onFilterSelected(filter: HistoryFilter) {
        _activeFilter.value = filter
    }

    fun onSelectCompareHostA(host: String) {
        _selectedCompareHostA.value = host
    }

    fun onSelectCompareHostB(host: String) {
        _selectedCompareHostB.value = host
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch {
            repository.deleteSession(sessionId)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearAllHistory()
        }
    }

    fun observeSessionDetail(sessionId: Long): Flow<PingSessionWithResults?> =
        repository.getSessionWithResults(sessionId)

    class Factory(
        private val repository: PingRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HistoryViewModel(repository) as T
        }
    }
}
