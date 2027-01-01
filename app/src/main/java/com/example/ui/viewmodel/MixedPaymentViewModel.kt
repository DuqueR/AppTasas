package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.HistoryRepository
import com.example.data.repository.RatesRepository
import com.example.domain.MixedPaymentCalculator
import com.example.domain.MixedPaymentResult
import com.example.domain.MixedRateOption
import com.example.domain.MoneyFormatter
import com.example.domain.ParseAmountResult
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

data class MixedPaymentUiState(
    val totalInput: String = "",
    val totalCurrency: Currency = Currency.USD,
    val usdPaidInput: String = "",
    val vesPaidInput: String = "",
    val rateOption: MixedRateOption = MixedRateOption.BCV,
    val result: MixedPaymentResult = MixedPaymentResult.Idle,
    val rates: ExchangeRates = ExchangeRates.unavailable(),
    val preferences: UserPreferences = UserPreferences(),
    val snackbarMessage: String? = null
)

class MixedPaymentViewModel(
    private val ratesRepository: RatesRepository,
    private val historyRepository: HistoryRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _totalInput = MutableStateFlow("")
    private val _totalCurrency = MutableStateFlow(Currency.USD)
    private val _usdPaidInput = MutableStateFlow("")
    private val _vesPaidInput = MutableStateFlow("")
    private val _rateOption = MutableStateFlow(MixedRateOption.BCV)
    private val _snackbar = MutableStateFlow<String?>(null)

    private val formFlow = combine(
        _totalInput,
        _totalCurrency,
        _usdPaidInput,
        _vesPaidInput,
        _rateOption
    ) { total, totalCur, usdPaid, vesPaid, rateOpt ->
        FormHolder(total, totalCur, usdPaid, vesPaid, rateOpt)
    }

    val uiState: StateFlow<MixedPaymentUiState> = combine(
        formFlow,
        ratesRepository.activeRates,
        preferencesRepository.preferencesFlow,
        _snackbar
    ) { form, rates, prefs, snack ->
        val style = prefs.numberFormatStyle
        val totalParsed = MoneyFormatter.parseAmount(form.total, style)
        val usdParsed = MoneyFormatter.parseAmount(form.usdPaid, style)
        val vesParsed = MoneyFormatter.parseAmount(form.vesPaid, style)

        val result = when {
            totalParsed is ParseAmountResult.Empty -> MixedPaymentResult.Idle
            totalParsed is ParseAmountResult.Invalid -> MixedPaymentResult.Invalid("Total inválido: ${totalParsed.reason}")
            usdParsed is ParseAmountResult.Invalid -> MixedPaymentResult.Invalid("Efectivo USD inválido")
            vesParsed is ParseAmountResult.Invalid -> MixedPaymentResult.Invalid("Monto en Bs inválido")
            totalParsed is ParseAmountResult.Valid -> MixedPaymentCalculator.calculate(
                totalAmount = totalParsed.value,
                totalCurrency = form.totalCurrency,
                usdCashPaid = (usdParsed as? ParseAmountResult.Valid)?.value ?: BigDecimal.ZERO,
                vesPaid = (vesParsed as? ParseAmountResult.Valid)?.value ?: BigDecimal.ZERO,
                rateOption = form.rateOption,
                rates = rates
            )
            else -> MixedPaymentResult.Idle
        }

        MixedPaymentUiState(
            totalInput = form.total,
            totalCurrency = form.totalCurrency,
            usdPaidInput = form.usdPaid,
            vesPaidInput = form.vesPaid,
            rateOption = form.rateOption,
            result = result,
            rates = rates,
            preferences = prefs,
            snackbarMessage = snack
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MixedPaymentUiState()
    )

    fun onTotalChanged(value: String) {
        if (value.length <= 16) _totalInput.value = value
    }

    fun onTotalCurrencyChanged(currency: Currency) {
        _totalCurrency.value = currency
        if (currency == Currency.USDT) {
            _rateOption.value = MixedRateOption.USDT
        }
    }

    fun onUsdPaidChanged(value: String) {
        if (value.length <= 16) _usdPaidInput.value = value
    }

    fun onAddUsdBill(billAmount: Int) {
        val style = uiState.value.preferences.numberFormatStyle
        val current = (MoneyFormatter.parseAmount(_usdPaidInput.value, style) as? ParseAmountResult.Valid)
            ?.value ?: BigDecimal.ZERO
        val updated = current.add(BigDecimal(billAmount))
        _usdPaidInput.value = MoneyFormatter.formatEditableInput(updated, style, 2)
    }

    fun onVesPaidChanged(value: String) {
        if (value.length <= 18) _vesPaidInput.value = value
    }

    fun onSelectRateOption(option: MixedRateOption) {
        _rateOption.value = option
    }

    fun clearAll() {
        _totalInput.value = ""
        _usdPaidInput.value = ""
        _vesPaidInput.value = ""
        _snackbar.value = "Campos limpiados"
    }

    fun saveToHistory() {
        val state = uiState.value
        val style = state.preferences.numberFormatStyle
        val decimals = state.preferences.decimalPlaces
        val res = state.result

        val (targetVes, rateUsed, summary) = when (res) {
            is MixedPaymentResult.RemainingDue -> Triple(
                res.remainingVes,
                res.rateUsedVesPerUsd,
                "Pago mixto USD + Bs · Falta ${MoneyFormatter.formatWithCurrency(res.remainingVes, Currency.VES, style, decimals)} (${MoneyFormatter.formatWithCurrency(res.remainingUsdRef, Currency.USD, style, decimals)})"
            )
            is MixedPaymentResult.Exact -> Triple(
                res.totalVes,
                res.rateUsedVesPerUsd,
                "Pago mixto exacto · Total ${MoneyFormatter.formatWithCurrency(res.totalUsdRef, Currency.USD, style, decimals)}"
            )
            is MixedPaymentResult.Overpaid -> Triple(
                res.changeVes,
                res.rateUsedVesPerUsd,
                "Pago mixto USD + Bs · Vuelto ${MoneyFormatter.formatWithCurrency(res.changeVes, Currency.VES, style, decimals)}"
            )
            else -> {
                _snackbar.value = "Ingresa el total de la compra para guardar"
                return
            }
        }

        val totalAmount = (MoneyFormatter.parseAmount(state.totalInput, style) as? ParseAmountResult.Valid)?.value
            ?: BigDecimal.ZERO

        viewModelScope.launch {
            historyRepository.recordOperation(
                type = OperationType.CHANGE_CALC,
                sourceAmount = totalAmount,
                sourceCurrency = state.totalCurrency,
                targetAmount = targetVes,
                targetCurrency = Currency.VES,
                rateUsed = rateUsed,
                rateSourceLabel = "${state.rateOption.label} · ${state.rates.sourceName}",
                isManualRate = state.rates.sourceType == RateSourceType.MANUAL,
                summaryText = summary
            )
            _snackbar.value = "Pago mixto guardado en Historial"
        }
    }

    fun buildShareText(): String {
        val state = uiState.value
        val style = state.preferences.numberFormatStyle
        val decimals = state.preferences.decimalPlaces
        val res = state.result
        val usdPaidText = state.usdPaidInput.ifBlank { "0" }
        val vesPaidText = state.vesPaidInput.ifBlank { "0" }

        return buildString {
            appendLine("Pago Mixto (USD + Bs)")
            appendLine()
            when (res) {
                is MixedPaymentResult.RemainingDue -> {
                    appendLine("Total compra: ${MoneyFormatter.formatWithCurrency(res.totalUsdRef, Currency.USD, style, decimals)} (${MoneyFormatter.formatWithCurrency(res.totalVes, Currency.VES, style, decimals)})")
                    appendLine("Abonado: $$usdPaidText + $vesPaidText Bs")
                    appendLine("Restante a pagar: ${MoneyFormatter.formatWithCurrency(res.remainingVes, Currency.VES, style, decimals)}")
                    appendLine("Equivalente: ${MoneyFormatter.formatWithCurrency(res.remainingUsdRef, Currency.USD, style, decimals)}")
                    append("Tasa ${state.rateOption.label}: ${MoneyFormatter.formatNumber(res.rateUsedVesPerUsd, style, decimals)} Bs/USD")
                }
                is MixedPaymentResult.Exact -> {
                    appendLine("Total compra: ${MoneyFormatter.formatWithCurrency(res.totalUsdRef, Currency.USD, style, decimals)}")
                    appendLine("Pago mixto exacto cubierto al 100%")
                    append("Tasa ${state.rateOption.label}: ${MoneyFormatter.formatNumber(res.rateUsedVesPerUsd, style, decimals)} Bs/USD")
                }
                is MixedPaymentResult.Overpaid -> {
                    appendLine("Total compra: ${MoneyFormatter.formatWithCurrency(res.totalUsdRef, Currency.USD, style, decimals)}")
                    appendLine("Abonado: $$usdPaidText + $vesPaidText Bs")
                    appendLine("Vuelto a entregar: ${MoneyFormatter.formatWithCurrency(res.changeVes, Currency.VES, style, decimals)} (${MoneyFormatter.formatWithCurrency(res.changeUsdRef, Currency.USD, style, decimals)})")
                    append("Tasa ${state.rateOption.label}: ${MoneyFormatter.formatNumber(res.rateUsedVesPerUsd, style, decimals)} Bs/USD")
                }
                else -> append("Ingresa el total de la compra")
            }
        }
    }

    fun clearSnackbar() {
        _snackbar.value = null
    }

    private data class FormHolder(
        val total: String,
        val totalCurrency: Currency,
        val usdPaid: String,
        val vesPaid: String,
        val rateOption: MixedRateOption
    )

    class Factory(
        private val ratesRepository: RatesRepository,
        private val historyRepository: HistoryRepository,
        private val preferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            MixedPaymentViewModel(ratesRepository, historyRepository, preferencesRepository) as T
    }
}
