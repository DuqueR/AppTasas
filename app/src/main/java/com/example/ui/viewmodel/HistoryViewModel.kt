package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.HistoryOperation
import com.example.data.repository.HistoryRepository
import com.example.domain.MoneyFormatter
import com.example.domain.model.OperationType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class HistoryDatePreset(val label: String) {
    ALL("Todo"),
    TODAY("Hoy"),
    LAST_7_DAYS("7 días"),
    LAST_30_DAYS("30 días"),
    CUSTOM("Rango")
}

data class HistoryDayGroup(
    val dayKey: String,
    val title: String,
    val operations: List<HistoryOperation>
)

data class HistoryUiState(
    val operations: List<HistoryOperation> = emptyList(),
    val groupedOperations: List<HistoryDayGroup> = emptyList(),
    val totalAllOperationsCount: Int = 0,
    val conversionsCount: Int = 0,
    val scansCount: Int = 0,
    val changeCount: Int = 0,
    val selectedFilter: OperationType? = null,
    val selectedDatePreset: HistoryDatePreset = HistoryDatePreset.ALL,
    val customStartMillis: Long? = null,
    val customEndMillis: Long? = null,
    val activeDateRangeLabel: String = "Todo el historial",
    val preferences: UserPreferences = UserPreferences()
)

class HistoryViewModel(
    private val historyRepository: HistoryRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _selectedFilter = MutableStateFlow<OperationType?>(null)
    private val _datePreset = MutableStateFlow(HistoryDatePreset.ALL)
    private val _customRange = MutableStateFlow<Pair<Long?, Long?>>(null to null)

    val uiState: StateFlow<HistoryUiState> = combine(
        historyRepository.allOperations,
        _selectedFilter,
        _datePreset,
        _customRange,
        preferencesRepository.preferencesFlow
    ) { allOps, typeFilter, preset, customRange, prefs ->
        val (startBound, endBound) = resolveDateBounds(preset, customRange.first, customRange.second)

        val dateFiltered = allOps.filter { op ->
            val afterStart = startBound == null || op.timestampMillis >= startBound
            val beforeEnd = endBound == null || op.timestampMillis <= endBound
            afterStart && beforeEnd
        }

        val finalFiltered = if (typeFilter == null) {
            dateFiltered
        } else {
            dateFiltered.filter { it.type == typeFilter }
        }

        val groups = buildDayGroups(finalFiltered)
        val rangeLabel = formatRangeLabel(preset, customRange.first, customRange.second)

        HistoryUiState(
            operations = finalFiltered,
            groupedOperations = groups,
            totalAllOperationsCount = allOps.size,
            conversionsCount = dateFiltered.count { it.type == OperationType.CONVERSION },
            scansCount = dateFiltered.count { it.type == OperationType.OCR_SCAN },
            changeCount = dateFiltered.count { it.type == OperationType.CHANGE_CALC },
            selectedFilter = typeFilter,
            selectedDatePreset = preset,
            customStartMillis = customRange.first,
            customEndMillis = customRange.second,
            activeDateRangeLabel = rangeLabel,
            preferences = prefs
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HistoryUiState()
    )

    fun setFilter(type: OperationType?) {
        _selectedFilter.value = type
    }

    fun selectDatePreset(preset: HistoryDatePreset) {
        _datePreset.value = preset
        if (preset != HistoryDatePreset.CUSTOM) {
            _customRange.value = null to null
        }
    }

    fun setCustomDateRange(startUtcMillis: Long?, endUtcMillis: Long?) {
        if (startUtcMillis == null && endUtcMillis == null) {
            _datePreset.value = HistoryDatePreset.ALL
            _customRange.value = null to null
            return
        }
        val normalizedStart = startUtcMillis ?: endUtcMillis
        val normalizedEnd = endUtcMillis ?: startUtcMillis
        _customRange.value = normalizedStart to normalizedEnd
        _datePreset.value = HistoryDatePreset.CUSTOM
    }

    fun resetFilters() {
        _selectedFilter.value = null
        _datePreset.value = HistoryDatePreset.ALL
        _customRange.value = null to null
    }

    fun deleteOperation(id: Long) {
        viewModelScope.launch {
            historyRepository.deleteOperation(id)
        }
    }

    fun clearAll() {
        viewModelScope.launch {
            historyRepository.clearAll()
        }
    }

    fun buildShareText(op: HistoryOperation): String {
        val prefs = uiState.value.preferences
        val rateText = MoneyFormatter.formatNumber(op.rateUsed, prefs.numberFormatStyle, prefs.decimalPlaces)
        val typeTag = if (op.isManualRate) "Tasa manual" else op.rateSourceLabel
        return buildString {
            appendLine("Calculadora Venezuela")
            appendLine()
            appendLine(op.summaryText)
            appendLine("Tasa usada: $rateText ($typeTag)")
            append("Fecha: ${MoneyFormatter.formatTimestamp(op.timestampMillis)}")
        }
    }

    private fun resolveDateBounds(
        preset: HistoryDatePreset,
        customStartUtc: Long?,
        customEndUtc: Long?
    ): Pair<Long?, Long?> {
        val nowCal = Calendar.getInstance()
        return when (preset) {
            HistoryDatePreset.ALL -> null to null
            HistoryDatePreset.TODAY -> {
                val start = startOfLocalDay(nowCal.timeInMillis)
                start to null
            }
            HistoryDatePreset.LAST_7_DAYS -> {
                val startCal = Calendar.getInstance().apply {
                    add(Calendar.DAY_OF_YEAR, -6)
                }
                startOfLocalDay(startCal.timeInMillis) to null
            }
            HistoryDatePreset.LAST_30_DAYS -> {
                val startCal = Calendar.getInstance().apply {
                    add(Calendar.DAY_OF_YEAR, -29)
                }
                startOfLocalDay(startCal.timeInMillis) to null
            }
            HistoryDatePreset.CUSTOM -> {
                val startLocal = customStartUtc?.let { utcDateToLocalDayStart(it) }
                val endLocal = (customEndUtc ?: customStartUtc)?.let { utcDateToLocalDayEnd(it) }
                startLocal to endLocal
            }
        }
    }

    private fun startOfLocalDay(epochMillis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = epochMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    /**
     * Material 3 DateRangePicker returns midnight UTC timestamps; convert date components
     * into the user's local start/end of day so filtering matches calendar days accurately.
     */
    private fun utcDateToLocalDayStart(utcMillis: Long): Long {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMillis }
        return Calendar.getInstance().apply {
            set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun utcDateToLocalDayEnd(utcMillis: Long): Long {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMillis }
        return Calendar.getInstance().apply {
            set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), 23, 59, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
    }

    private fun formatRangeLabel(
        preset: HistoryDatePreset,
        customStartUtc: Long?,
        customEndUtc: Long?
    ): String {
        return when (preset) {
            HistoryDatePreset.ALL -> "Todo el historial"
            HistoryDatePreset.TODAY -> "Hoy"
            HistoryDatePreset.LAST_7_DAYS -> "Últimos 7 días"
            HistoryDatePreset.LAST_30_DAYS -> "Últimos 30 días"
            HistoryDatePreset.CUSTOM -> {
                val fmt = SimpleDateFormat("dd MMM", Locale.forLanguageTag("es-VE")).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val s = customStartUtc?.let { fmt.format(Date(it)) }
                val e = customEndUtc?.let { fmt.format(Date(it)) }
                when {
                    s != null && e != null && s != e -> "$s – $e"
                    s != null -> s
                    else -> "Rango personalizado"
                }
            }
        }
    }

    private fun buildDayGroups(ops: List<HistoryOperation>): List<HistoryDayGroup> {
        if (ops.isEmpty()) return emptyList()
        val locale = Locale.forLanguageTag("es-VE")
        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val displayFmt = SimpleDateFormat("dd MMM yyyy", locale)

        val todayKey = keyFmt.format(Date())
        val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val yesterdayKey = keyFmt.format(yesterdayCal.time)

        val grouped = LinkedHashMap<String, MutableList<HistoryOperation>>()
        ops.forEach { op ->
            val key = keyFmt.format(Date(op.timestampMillis))
            grouped.getOrPut(key) { mutableListOf() }.add(op)
        }

        return grouped.entries.map { (dayKey, items) ->
            val title = when (dayKey) {
                todayKey -> "Hoy"
                yesterdayKey -> "Ayer"
                else -> displayFmt.format(Date(items.first().timestampMillis))
            }
            HistoryDayGroup(
                dayKey = dayKey,
                title = title,
                operations = items
            )
        }
    }

    class Factory(
        private val historyRepository: HistoryRepository,
        private val preferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            HistoryViewModel(historyRepository, preferencesRepository) as T
    }
}
