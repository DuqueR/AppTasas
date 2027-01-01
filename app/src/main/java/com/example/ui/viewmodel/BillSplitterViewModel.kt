package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.RatesRepository
import com.example.domain.BillParticipantInput
import com.example.domain.BillSplitMode
import com.example.domain.BillSplitResult
import com.example.domain.BillSplitterCalculator
import com.example.domain.MixedRateOption
import com.example.domain.MoneyFormatter
import com.example.domain.ParseAmountResult
import com.example.domain.model.Currency
import com.example.domain.model.ExchangeRates
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.math.BigDecimal

data class BillSplitterUiState(
    val mode: BillSplitMode = BillSplitMode.EQUAL,
    val totalInput: String = "",
    val totalCurrency: Currency = Currency.USD,
    val rateOption: MixedRateOption = MixedRateOption.BCV,
    val tipPercent: Int = 0,
    val peopleCount: Int = 2,
    val participants: List<BillParticipantInput> = defaultParticipants(2),
    val result: BillSplitResult = BillSplitResult.Idle,
    val rates: ExchangeRates = ExchangeRates.unavailable(),
    val preferences: UserPreferences = UserPreferences(),
    val snackbarMessage: String? = null
)

private fun defaultParticipants(count: Int): List<BillParticipantInput> =
    (1..count).map { idx ->
        BillParticipantInput(id = idx, name = "Persona $idx", amountInput = "", currency = Currency.USD)
    }

class BillSplitterViewModel(
    private val ratesRepository: RatesRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _mode = MutableStateFlow(BillSplitMode.EQUAL)
    private val _totalInput = MutableStateFlow("")
    private val _totalCurrency = MutableStateFlow(Currency.USD)
    private val _rateOption = MutableStateFlow(MixedRateOption.BCV)
    private val _tipPercent = MutableStateFlow(0)
    private val _peopleCount = MutableStateFlow(2)
    private val _participants = MutableStateFlow(defaultParticipants(2))
    private val _snackbar = MutableStateFlow<String?>(null)

    private val coreFlow = combine(
        _mode,
        _totalInput,
        _totalCurrency,
        _rateOption,
        _tipPercent
    ) { mode, total, cur, rateOpt, tip ->
        CoreConfig(mode, total, cur, rateOpt, tip)
    }

    private val peopleFlow = combine(_peopleCount, _participants) { count, list ->
        count to list
    }

    val uiState: StateFlow<BillSplitterUiState> = combine(
        coreFlow,
        peopleFlow,
        ratesRepository.activeRates,
        preferencesRepository.preferencesFlow,
        _snackbar
    ) { core, (count, participants), rates, prefs, snack ->
        val style = prefs.numberFormatStyle
        val parsedTotal = MoneyFormatter.parseAmount(core.total, style)

        val effectivePeople = if (core.mode == BillSplitMode.MIXED_PAYMENTS) {
            participants.size.coerceAtLeast(1)
        } else {
            count.coerceIn(1, 30)
        }

        val parsedParticipants = participants.map { p ->
            val amt = (MoneyFormatter.parseAmount(p.amountInput, style) as? ParseAmountResult.Valid)?.value
                ?: BigDecimal.ZERO
            Triple(p, amt, p.currency)
        }

        val result = when (parsedTotal) {
            ParseAmountResult.Empty -> BillSplitResult.Idle
            is ParseAmountResult.Invalid -> BillSplitResult.Invalid("Total inválido: ${parsedTotal.reason}")
            is ParseAmountResult.Valid -> BillSplitterCalculator.calculate(
                billAmount = parsedTotal.value,
                billCurrency = core.currency,
                tipPercent = core.tipPercent,
                peopleCount = effectivePeople,
                rateOption = core.rateOption,
                rates = rates,
                participants = parsedParticipants
            )
        }

        BillSplitterUiState(
            mode = core.mode,
            totalInput = core.total,
            totalCurrency = core.currency,
            rateOption = core.rateOption,
            tipPercent = core.tipPercent,
            peopleCount = effectivePeople,
            participants = participants,
            result = result,
            rates = rates,
            preferences = prefs,
            snackbarMessage = snack
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BillSplitterUiState()
    )

    fun onSelectMode(mode: BillSplitMode) {
        _mode.value = mode
        if (mode == BillSplitMode.MIXED_PAYMENTS) {
            syncParticipantsToCount(_peopleCount.value)
        }
    }

    fun onTotalChanged(value: String) {
        if (value.length <= 16) _totalInput.value = value
    }

    fun onTotalCurrencyChanged(currency: Currency) {
        _totalCurrency.value = currency
        if (currency == Currency.USDT) _rateOption.value = MixedRateOption.USDT
    }

    fun onSelectRateOption(option: MixedRateOption) {
        _rateOption.value = option
    }

    fun onSelectTipPercent(percent: Int) {
        _tipPercent.value = percent.coerceIn(0, 50)
    }

    fun onIncrementPeople() {
        val next = (_peopleCount.value + 1).coerceAtMost(20)
        _peopleCount.value = next
        syncParticipantsToCount(next)
    }

    fun onDecrementPeople() {
        val next = (_peopleCount.value - 1).coerceAtLeast(2)
        _peopleCount.value = next
        syncParticipantsToCount(next)
    }

    fun onParticipantNameChanged(id: Int, name: String) {
        _participants.value = _participants.value.map {
            if (it.id == id) it.copy(name = name.take(22)) else it
        }
    }

    fun onParticipantAmountChanged(id: Int, amount: String) {
        if (amount.length > 16) return
        _participants.value = _participants.value.map {
            if (it.id == id) it.copy(amountInput = amount) else it
        }
    }

    fun onParticipantCurrencyChanged(id: Int, currency: Currency) {
        _participants.value = _participants.value.map {
            if (it.id == id) it.copy(currency = currency) else it
        }
    }

    fun onAddParticipant() {
        val current = _participants.value
        if (current.size >= 20) return
        val nextId = (current.maxOfOrNull { it.id } ?: 0) + 1
        _participants.value = current + BillParticipantInput(
            id = nextId,
            name = "Persona $nextId",
            amountInput = "",
            currency = Currency.USD
        )
        _peopleCount.value = _participants.value.size
    }

    fun onRemoveParticipant(id: Int) {
        val current = _participants.value
        if (current.size <= 2) return
        _participants.value = current.filterNot { it.id == id }
        _peopleCount.value = _participants.value.size
    }

    fun reset() {
        _totalInput.value = ""
        _tipPercent.value = 0
        _peopleCount.value = 2
        _participants.value = defaultParticipants(2)
        _snackbar.value = "Cuenta reiniciada"
    }

    fun buildShareSummary(): String {
        val state = uiState.value
        val style = state.preferences.numberFormatStyle
        val decimals = state.preferences.decimalPlaces
        val res = state.result as? BillSplitResult.Calculated ?: return ""

        return buildString {
            appendLine("División de Cuenta (${res.peopleCount} personas)")
            appendLine()
            val tipPart = if (state.tipPercent > 0) " (incl. ${state.tipPercent}% propina)" else ""
            appendLine("Total$tipPart: ${MoneyFormatter.formatWithCurrency(res.grandTotalUsd, Currency.USD, style, decimals)} · ${MoneyFormatter.formatWithCurrency(res.grandTotalVes, Currency.VES, style, decimals)}")
            appendLine("Por persona: ${MoneyFormatter.formatWithCurrency(res.perPersonUsd, Currency.USD, style, decimals)} (${MoneyFormatter.formatWithCurrency(res.perPersonVes, Currency.VES, style, decimals)})")
            if (state.mode == BillSplitMode.MIXED_PAYMENTS && res.participantBalances.isNotEmpty()) {
                appendLine()
                res.participantBalances.forEach { b ->
                    val status = when {
                        b.netVes.abs() <= BigDecimal("0.05") -> "Cubierto exacto"
                        b.netVes < BigDecimal.ZERO -> "Falta ${MoneyFormatter.formatWithCurrency(b.netUsd.abs(), Currency.USD, style, decimals)} (${MoneyFormatter.formatWithCurrency(b.netVes.abs(), Currency.VES, style, decimals)})"
                        else -> "A favor +${MoneyFormatter.formatWithCurrency(b.netUsd, Currency.USD, style, decimals)}"
                    }
                    appendLine("• ${b.name}: $status")
                }
            }
            appendLine()
            append("Tasa ${state.rateOption.label}: ${MoneyFormatter.formatNumber(res.rateUsedVesPerUsd, style, decimals)} Bs/USD")
        }
    }

    fun clearSnackbar() {
        _snackbar.value = null
    }

    private fun syncParticipantsToCount(target: Int) {
        val current = _participants.value
        _participants.value = when {
            current.size < target -> {
                var nextId = (current.maxOfOrNull { it.id } ?: 0) + 1
                val extras = (1..(target - current.size)).map {
                    val id = nextId++
                    BillParticipantInput(id = id, name = "Persona $id", amountInput = "", currency = Currency.USD)
                }
                current + extras
            }
            current.size > target -> current.take(target)
            else -> current
        }
    }

    private data class CoreConfig(
        val mode: BillSplitMode,
        val total: String,
        val currency: Currency,
        val rateOption: MixedRateOption,
        val tipPercent: Int
    )

    class Factory(
        private val ratesRepository: RatesRepository,
        private val preferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            BillSplitterViewModel(ratesRepository, preferencesRepository) as T
    }
}
