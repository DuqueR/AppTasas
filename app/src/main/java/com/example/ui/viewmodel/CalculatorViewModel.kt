package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.HistoryOperation
import com.example.data.repository.HistoryRepository
import com.example.data.repository.RatesRepository
import com.example.domain.ConversionResult
import com.example.domain.CurrencyConverter
import com.example.domain.MoneyFormatter
import com.example.domain.ParseAmountResult
import com.example.domain.ShareTextFormatter
import com.example.domain.model.Currency
import com.example.domain.model.ExchangeRates
import com.example.domain.model.MarketRateAsset
import com.example.domain.model.OperationType
import com.example.domain.model.RateHistoryPoint
import com.example.domain.model.RateSourceType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode

data class MultiCurrencyPreview(
    val currency: Currency,
    val formattedValue: String
)

data class CalculatorUiState(
    val rawInput: String = "10",
    val fromCurrency: Currency = Currency.USD,
    val toCurrency: Currency = Currency.VES,
    val parsedAmount: BigDecimal = BigDecimal("10"),
    val convertedAmount: BigDecimal = BigDecimal.ZERO,
    val formattedSourceAmount: String = "10,00 USD",
    val formattedTargetAmount: String = "—",
    val ratePairText: String = "Consultando tasas...",
    val multiCurrencyPreviews: List<MultiCurrencyPreview> = emptyList(),
    val marketTickers: List<AssetMarketSummary> = emptyList(),
    val inputError: String? = null,
    val rates: ExchangeRates = ExchangeRates.unavailable(),
    val preferences: UserPreferences = UserPreferences(),
    val recentOperations: List<HistoryOperation> = emptyList(),
    val isRefreshing: Boolean = false,
    val snackbarMessage: String? = null
)

class CalculatorViewModel(
    private val ratesRepository: RatesRepository,
    private val historyRepository: HistoryRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _rawInput = MutableStateFlow("10")
    private val _fromCurrency = MutableStateFlow(Currency.USD)
    private val _toCurrency = MutableStateFlow(Currency.VES)
    private val _snackbarMessage = MutableStateFlow<String?>(null)

    private val inputTriple = combine(_rawInput, _fromCurrency, _toCurrency) { raw, from, to ->
        Triple(raw, from, to)
    }

    private val marketFeed = combine(
        ratesRepository.activeRates,
        ratesRepository.rateHistoryByAsset,
        ratesRepository.isRefreshing
    ) { rates, history, refreshing ->
        Triple(rates, history, refreshing)
    }

    val uiState: StateFlow<CalculatorUiState> = combine(
        inputTriple,
        marketFeed,
        preferencesRepository.preferencesFlow,
        historyRepository.recentOperations(limit = 5),
        _snackbarMessage
    ) { (raw, from, to), (rates, historyMap, refreshing), prefs, recent, snackbar ->
        val style = prefs.numberFormatStyle
        val decimals = prefs.decimalPlaces

        val parseResult = MoneyFormatter.parseAmount(raw, style)
        val (amount, inputErr) = when (parseResult) {
            is ParseAmountResult.Valid -> parseResult.value to null
            ParseAmountResult.Empty -> BigDecimal.ZERO to null
            is ParseAmountResult.Invalid -> BigDecimal.ZERO to parseResult.reason
        }

        val hasRates = rates.hasRealRates
        val conversion = if (hasRates) {
            CurrencyConverter.convert(amount, from, to, rates)
        } else {
            ConversionResult.Failure("Sin tasa disponible")
        }
        val (converted, unitRate, convErr) = when (conversion) {
            is ConversionResult.Success -> Triple(conversion.amount, conversion.unitRate, null)
            is ConversionResult.Failure -> Triple(BigDecimal.ZERO, BigDecimal.ZERO, if (hasRates) conversion.message else null)
        }

        val formattedSource = if (raw.isBlank()) {
            MoneyFormatter.formatWithCurrency(BigDecimal.ZERO, from, style, decimals)
        } else {
            MoneyFormatter.formatWithCurrency(amount, from, style, decimals)
        }
        val formattedTarget = if (hasRates && conversion is ConversionResult.Success) {
            MoneyFormatter.formatWithCurrency(converted, to, style, decimals)
        } else {
            "—"
        }
        val ratePair = if (hasRates && unitRate > BigDecimal.ZERO) {
            MoneyFormatter.formatRatePair(from, to, unitRate, style, decimals)
        } else if (refreshing) {
            "Consultando tasas reales..."
        } else {
            "Sin tasa disponible"
        }

        val otherCurrencies = prefs.favoriteCurrencies.filter { it != from && it != to }
        val previews = if (hasRates) {
            otherCurrencies.mapNotNull { targetCur ->
                val res = CurrencyConverter.convert(amount, from, targetCur, rates)
                if (res is ConversionResult.Success) {
                    MultiCurrencyPreview(
                        currency = targetCur,
                        formattedValue = MoneyFormatter.formatWithCurrency(res.amount, targetCur, style, decimals)
                    )
                } else {
                    null
                }
            }
        } else {
            emptyList()
        }

        val tickers = MarketRateAsset.entries.map { asset ->
            val series = historyMap[asset].orEmpty()
            val last7 = series.takeLast(7)
            val start7 = last7.firstOrNull()?.value ?: BigDecimal.ZERO
            val end7 = last7.lastOrNull()?.value ?: BigDecimal.ZERO
            val pct7 = if (start7 > BigDecimal.ZERO && last7.size >= 2) {
                end7.subtract(start7)
                    .divide(start7, 6, RoundingMode.HALF_UP)
                    .multiply(BigDecimal("100"))
                    .setScale(2, RoundingMode.HALF_UP)
            } else {
                BigDecimal.ZERO
            }
            AssetMarketSummary(
                asset = asset,
                currentValue = rates.valueForAsset(asset),
                changePercent7d = pct7,
                sparklineValues = series.takeLast(14).map { it.value.toDouble() },
                secondaryCaption = asset.unitSuffix
            )
        }

        CalculatorUiState(
            rawInput = raw,
            fromCurrency = from,
            toCurrency = to,
            parsedAmount = amount,
            convertedAmount = converted,
            formattedSourceAmount = formattedSource,
            formattedTargetAmount = formattedTarget,
            ratePairText = ratePair,
            multiCurrencyPreviews = previews,
            marketTickers = tickers,
            inputError = inputErr ?: convErr,
            rates = rates,
            preferences = prefs,
            recentOperations = recent,
            isRefreshing = refreshing,
            snackbarMessage = snackbar
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CalculatorUiState()
    )

    init {
        viewModelScope.launch {
            val prefs = preferencesRepository.preferencesFlow.first()
            _fromCurrency.value = prefs.defaultFromCurrency
            _toCurrency.value = prefs.defaultToCurrency
            ratesRepository.refreshRates(force = false)
        }
    }

    fun saveQuickManualRate(bcvInput: String, usdtInput: String) {
        val style = uiState.value.preferences.numberFormatStyle
        val parsedBcv = (MoneyFormatter.parseAmount(bcvInput, style) as? ParseAmountResult.Valid)?.value
        val parsedUsdt = (MoneyFormatter.parseAmount(usdtInput, style) as? ParseAmountResult.Valid)?.value
        if (parsedBcv == null || parsedBcv <= BigDecimal.ZERO) {
            _snackbarMessage.value = "Ingresa una tasa BCV válida mayor a cero"
            return
        }
        viewModelScope.launch {
            ratesRepository.saveQuickManualRate(parsedBcv, parsedUsdt)
            _snackbarMessage.value = "Tasa manual guardada"
        }
    }

    fun onDigitPressed(digit: String) {
        val current = _rawInput.value
        val sep = uiState.value.preferences.numberFormatStyle.decimalSeparator
        val maxLen = 14
        if (current.length >= maxLen) return

        val maxDecimals = if (_fromCurrency.value == Currency.BTC) 6 else maxOf(2, uiState.value.preferences.decimalPlaces)
        if (current.contains(sep)) {
            val decimalsTyped = current.substringAfter(sep).length
            if (decimalsTyped >= maxDecimals) return
        }

        _rawInput.value = when {
            current == "0" -> digit
            else -> current + digit
        }
    }

    fun onDecimalPressed() {
        val sep = uiState.value.preferences.numberFormatStyle.decimalSeparator
        val current = _rawInput.value
        if (current.contains(sep) || current.contains('.') || current.contains(',')) return
        _rawInput.value = if (current.isEmpty()) "0$sep" else "$current$sep"
    }

    fun onBackspacePressed() {
        val current = _rawInput.value
        _rawInput.value = if (current.length <= 1) "" else current.dropLast(1)
    }

    fun onClearPressed() {
        _rawInput.value = ""
    }

    fun onQuickAmountSelected(amount: String) {
        _rawInput.value = amount
    }

    fun onFromCurrencyChanged(currency: Currency) {
        if (currency == _toCurrency.value) {
            _toCurrency.value = _fromCurrency.value
        }
        _fromCurrency.value = currency
    }

    fun onToCurrencyChanged(currency: Currency) {
        if (currency == _fromCurrency.value) {
            _fromCurrency.value = _toCurrency.value
        }
        _toCurrency.value = currency
    }

    fun onQuickReferenceSelected(sourceCurrency: Currency) {
        val target = if (sourceCurrency == Currency.BTC) Currency.USD else Currency.VES
        _fromCurrency.value = sourceCurrency
        _toCurrency.value = if (target == sourceCurrency) Currency.USD else target
        if (sourceCurrency == Currency.BTC && (_rawInput.value.isBlank() || _rawInput.value == "25")) {
            _rawInput.value = "1"
        }
    }

    fun onSwapCurrencies() {
        val prevFrom = _fromCurrency.value
        _fromCurrency.value = _toCurrency.value
        _toCurrency.value = prevFrom
    }

    fun loadPreset(amount: BigDecimal, from: Currency, to: Currency) {
        val style = uiState.value.preferences.numberFormatStyle
        _fromCurrency.value = from
        _toCurrency.value = to
        _rawInput.value = MoneyFormatter.formatEditableInput(amount, style, 2)
    }

    fun loadPair(from: Currency, to: Currency) {
        _fromCurrency.value = from
        _toCurrency.value = to
        if (_rawInput.value.isBlank()) _rawInput.value = "1"
    }

    fun loadUsdToVesPreset() {
        _fromCurrency.value = Currency.USD
        _toCurrency.value = Currency.VES
        if (_rawInput.value.isBlank()) _rawInput.value = "1"
    }

    fun loadLatestOperation() {
        viewModelScope.launch {
            val latest = historyRepository.getLatestOperation()
            if (latest != null) {
                loadPreset(latest.sourceAmount, latest.sourceCurrency, latest.targetCurrency)
            } else {
                _snackbarMessage.value = "Todavía no hay operaciones guardadas."
            }
        }
    }

    fun refreshRates() {
        viewModelScope.launch {
            val result = ratesRepository.refreshRates()
            _snackbarMessage.value = result.message
        }
    }

    fun saveCurrentConversion() {
        val state = uiState.value
        if (state.parsedAmount <= BigDecimal.ZERO || state.inputError != null) {
            _snackbarMessage.value = "Ingresa un monto válido para guardar"
            return
        }
        viewModelScope.launch {
            val unitRate = CurrencyConverter.unitRate(state.fromCurrency, state.toCurrency, state.rates)
            historyRepository.recordOperation(
                type = OperationType.CONVERSION,
                sourceAmount = state.parsedAmount,
                sourceCurrency = state.fromCurrency,
                targetAmount = state.convertedAmount,
                targetCurrency = state.toCurrency,
                rateUsed = unitRate,
                rateSourceLabel = state.rates.sourceName,
                isManualRate = state.rates.sourceType == RateSourceType.MANUAL,
                summaryText = "${state.formattedSourceAmount} → ${state.formattedTargetAmount}"
            )
            _snackbarMessage.value = "Operación guardada en Historial"
        }
    }

    fun buildShareText(): String {
        val state = uiState.value
        return ShareTextFormatter.formatConversion(
            amount = state.parsedAmount,
            from = state.fromCurrency,
            converted = state.convertedAmount,
            to = state.toCurrency,
            rates = state.rates,
            style = state.preferences.numberFormatStyle,
            decimals = state.preferences.decimalPlaces
        )
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    class Factory(
        private val ratesRepository: RatesRepository,
        private val historyRepository: HistoryRepository,
        private val preferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            CalculatorViewModel(ratesRepository, historyRepository, preferencesRepository) as T
    }
}
