package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.HistoryRepository
import com.example.data.repository.RatesRepository
import com.example.domain.ChangeCalculationResult
import com.example.domain.ChangeCalculator
import com.example.domain.MoneyFormatter
import com.example.domain.ParseAmountResult
import com.example.domain.ShareTextFormatter
import com.example.domain.model.Currency
import com.example.domain.model.ExchangeRates
import com.example.domain.model.OperationType
import com.example.domain.model.RateSourceType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.math.BigDecimal

data class ChangeUiState(
    val totalInput: String = "",
    val totalCurrency: Currency = Currency.USD,
    val receivedInput: String = "",
    val receivedCurrency: Currency = Currency.USD,
    val result: ChangeCalculationResult = ChangeCalculationResult.Idle,
    val showInVes: Boolean = true,
    val rates: ExchangeRates = ExchangeRates.unavailable(),
    val preferences: UserPreferences = UserPreferences(),
    val snackbarMessage: String? = null
)

class ChangeViewModel(
    private val ratesRepository: RatesRepository,
    private val historyRepository: HistoryRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _totalInput = MutableStateFlow("8,50")
    private val _totalCurrency = MutableStateFlow(Currency.USD)
    private val _receivedInput = MutableStateFlow("10,00")
    private val _receivedCurrency = MutableStateFlow(Currency.USD)
    private val _showInVes = MutableStateFlow(true)
    private val _snackbar = MutableStateFlow<String?>(null)

    private val inputsFlow = combine(
        _totalInput,
        _totalCurrency,
        _receivedInput,
        _receivedCurrency,
        _showInVes
    ) { total, totalCur, received, recCur, showVes ->
        InputHolder(total, totalCur, received, recCur, showVes)
    }

    val uiState: StateFlow<ChangeUiState> = combine(
        inputsFlow,
        ratesRepository.activeRates,
        preferencesRepository.preferencesFlow,
        _snackbar
    ) { holder, rates, prefs, snack ->
        val totalParsed = MoneyFormatter.parseAmount(holder.total, prefs.numberFormatStyle)
        val receivedParsed = MoneyFormatter.parseAmount(holder.received, prefs.numberFormatStyle)

        val calcResult = when {
            totalParsed is ParseAmountResult.Empty || receivedParsed is ParseAmountResult.Empty ->
                ChangeCalculationResult.Idle
            totalParsed is ParseAmountResult.Invalid ->
                ChangeCalculationResult.Invalid("Total inválido: ${totalParsed.reason}")
            receivedParsed is ParseAmountResult.Invalid ->
                ChangeCalculationResult.Invalid("Monto recibido inválido: ${receivedParsed.reason}")
            totalParsed is ParseAmountResult.Valid && receivedParsed is ParseAmountResult.Valid ->
                ChangeCalculator.calculate(
                    total = totalParsed.value,
                    totalCurrency = holder.totalCurrency,
                    received = receivedParsed.value,
                    receivedCurrency = holder.receivedCurrency,
                    rates = rates
                )
            else -> ChangeCalculationResult.Idle
        }

        ChangeUiState(
            totalInput = holder.total,
            totalCurrency = holder.totalCurrency,
            receivedInput = holder.received,
            receivedCurrency = holder.receivedCurrency,
            result = calcResult,
            showInVes = holder.showInVes,
            rates = rates,
            preferences = prefs,
            snackbarMessage = snack
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ChangeUiState()
    )

    fun onTotalChanged(value: String) {
        if (value.length <= 16) _totalInput.value = value
    }

    fun onTotalCurrencyChanged(currency: Currency) {
        _totalCurrency.value = currency
    }

    fun onReceivedChanged(value: String) {
        if (value.length <= 16) _receivedInput.value = value
    }

    fun onReceivedCurrencyChanged(currency: Currency) {
        _receivedCurrency.value = currency
    }

    fun onQuickReceivedBill(bill: String) {
        _receivedInput.value = bill
    }

    fun onToggleShowInVes() {
        _showInVes.value = !_showInVes.value
    }

    fun clearInputs() {
        _totalInput.value = ""
        _receivedInput.value = ""
    }

    fun saveToHistory() {
        val state = uiState.value
        val result = state.result
        val style = state.preferences.numberFormatStyle
        val decimals = state.preferences.decimalPlaces

        val (sourceAmount, sourceCur, targetAmount, targetCur, summary) = when (result) {
            is ChangeCalculationResult.ChangeDue -> FiveTuple(
                result.received,
                result.receivedCurrency,
                result.changeInTotalCurrency,
                result.totalCurrency,
                "Vuelto ${MoneyFormatter.formatWithCurrency(result.changeInTotalCurrency, result.totalCurrency, style, decimals)} (Total ${MoneyFormatter.formatWithCurrency(result.total, result.totalCurrency, style, decimals)})"
            )
            is ChangeCalculationResult.Insufficient -> FiveTuple(
                result.received,
                result.receivedCurrency,
                result.missingInTotalCurrency,
                result.totalCurrency,
                "Faltan ${MoneyFormatter.formatWithCurrency(result.missingInTotalCurrency, result.totalCurrency, style, decimals)} (Total ${MoneyFormatter.formatWithCurrency(result.total, result.totalCurrency, style, decimals)})"
            )
            is ChangeCalculationResult.Exact -> FiveTuple(
                result.received,
                result.receivedCurrency,
                BigDecimal.ZERO,
                result.totalCurrency,
                "Pago exacto (${MoneyFormatter.formatWithCurrency(result.total, result.totalCurrency, style, decimals)})"
            )
            else -> {
                _snackbar.value = "Completa total y monto recibido para guardar"
                return
            }
        }

        viewModelScope.launch {
            historyRepository.recordOperation(
                type = OperationType.CHANGE_CALC,
                sourceAmount = sourceAmount,
                sourceCurrency = sourceCur,
                targetAmount = targetAmount,
                targetCurrency = targetCur,
                rateUsed = state.rates.usdToVes,
                rateSourceLabel = state.rates.sourceName,
                isManualRate = state.rates.sourceType == RateSourceType.MANUAL,
                summaryText = summary
            )
            _snackbar.value = "Cálculo de vuelto guardado"
        }
    }

    fun buildShareText(): String {
        val state = uiState.value
        return ShareTextFormatter.formatChangeResult(
            result = state.result,
            rates = state.rates,
            style = state.preferences.numberFormatStyle,
            decimals = state.preferences.decimalPlaces
        )
    }

    fun clearSnackbar() {
        _snackbar.value = null
    }

    private data class InputHolder(
        val total: String,
        val totalCurrency: Currency,
        val received: String,
        val receivedCurrency: Currency,
        val showInVes: Boolean
    )

    private data class FiveTuple<A, B, C, D, E>(val a: A, val b: B, val c: C, val d: D, val e: E)

    class Factory(
        private val ratesRepository: RatesRepository,
        private val historyRepository: HistoryRepository,
        private val preferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ChangeViewModel(ratesRepository, historyRepository, preferencesRepository) as T
    }
}
