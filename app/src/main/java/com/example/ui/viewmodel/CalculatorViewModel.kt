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
import com.example.domain.ExpressionEvaluator
import com.example.domain.MoneyFormatter
import com.example.domain.ParseAmountResult
import com.example.domain.ShareTextFormatter
import com.example.domain.model.Currency
import com.example.domain.model.ExchangeRates
import com.example.domain.model.MarketRateAsset
import com.example.domain.model.OperationType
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
import java.util.concurrent.atomic.AtomicBoolean

data class MultiCurrencyPreview(
    val currency: Currency,
    val formattedValue: String
)

data class BcvUsdtComparison(
    val baseUsdAmount: BigDecimal,
    val bcvUnitRate: BigDecimal,
    val usdtUnitRate: BigDecimal,
    val bcvTotalVes: BigDecimal,
    val usdtTotalVes: BigDecimal,
    val differenceVes: BigDecimal,
    val spreadPercent: BigDecimal,
    val differenceUsdAtBcv: BigDecimal
)

data class CalculatorUiState(
    val rawInput: String = "1",
    val displayInput: String = "1",
    val isExpressionActive: Boolean = false,
    val evaluatedExpressionBadge: String? = null,
    val fromCurrency: Currency = Currency.USD,
    val toCurrency: Currency = Currency.VES,
    val parsedAmount: BigDecimal = BigDecimal.ONE,
    val convertedAmount: BigDecimal = BigDecimal.ZERO,
    val formattedSourceAmount: String = "1,00 USD",
    val formattedTargetAmount: String = "—",
    val pagoMovilBsAmount: BigDecimal? = null,
    val bcvUsdtComparison: BcvUsdtComparison? = null,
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

    private val _rawInput = MutableStateFlow("1")
    private val _fromCurrency = MutableStateFlow(Currency.USD)
    private val _toCurrency = MutableStateFlow(Currency.VES)
    private val _snackbarMessage = MutableStateFlow<String?>(null)
    private val isSavingConversion = AtomicBoolean(false)
    @Volatile
    private var userSelectedPair: Boolean = false
    private var isInitialDefaultInput: Boolean = true

    private val inputTriple = combine(_rawInput, _fromCurrency, _toCurrency) { raw, from, to ->
        Triple(raw, from, to)
    }

    // Precompute market tickers & sparklines ONLY when rates or historical series update,
    // never on individual keypad digit presses.
    private val marketFeed = combine(
        ratesRepository.activeRates,
        ratesRepository.rateHistoryByAsset,
        ratesRepository.isRefreshing
    ) { rates, historyMap, refreshing ->
        val tickers = buildMarketTickers(rates, historyMap)
        Triple(rates, tickers, refreshing)
    }

    val uiState: StateFlow<CalculatorUiState> = combine(
        inputTriple,
        marketFeed,
        preferencesRepository.preferencesFlow,
        historyRepository.recentOperations(limit = 5),
        _snackbarMessage
    ) { (raw, from, to), (rates, tickers, refreshing), prefs, recent, snackbar ->
        val style = prefs.numberFormatStyle
        val decimals = prefs.decimalPlaces

        val isExpr = ExpressionEvaluator.hasOperator(raw)
        val parseResult = ExpressionEvaluator.evaluate(raw, style)
        val (amount, inputErr) = when (parseResult) {
            is ParseAmountResult.Valid -> parseResult.value to null
            ParseAmountResult.Empty -> BigDecimal.ZERO to null
            is ParseAmountResult.Invalid -> BigDecimal.ZERO to parseResult.reason
        }

        val displayInput = if (raw.isBlank()) {
            "0"
        } else if (isExpr) {
            ExpressionEvaluator.formatExpressionForDisplay(raw)
        } else {
            MoneyFormatter.formatLiveInput(raw, style)
        }

        val evaluatedBadge = if (isExpr && inputErr == null && parseResult is ParseAmountResult.Valid) {
            "= ${MoneyFormatter.formatWithCurrency(amount, from, style, decimals)}"
        } else {
            null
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

        // Direct Pago Móvil amount in Bs whenever user is converting to or from VES
        val pagoMovilBs = when {
            !hasRates || inputErr != null -> null
            to == Currency.VES && converted > BigDecimal.ZERO -> converted
            from == Currency.VES && amount > BigDecimal.ZERO -> amount
            else -> null
        }

        // Live BCV vs USDT spread comparison normalized to the active USD amount (fallback 1 USD)
        val comparison = buildBcvUsdtComparison(
            amount = amount,
            from = from,
            rates = rates
        )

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

        CalculatorUiState(
            rawInput = raw,
            displayInput = displayInput,
            isExpressionActive = isExpr,
            evaluatedExpressionBadge = evaluatedBadge,
            fromCurrency = from,
            toCurrency = to,
            parsedAmount = amount,
            convertedAmount = converted,
            formattedSourceAmount = formattedSource,
            formattedTargetAmount = formattedTarget,
            pagoMovilBsAmount = pagoMovilBs,
            bcvUsdtComparison = comparison,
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
            if (!userSelectedPair) {
                _fromCurrency.value = prefs.defaultFromCurrency
                _toCurrency.value = prefs.defaultToCurrency
            }
            ratesRepository.refreshRates(force = false)
        }
    }

    private fun buildMarketTickers(
        rates: ExchangeRates,
        historyMap: Map<MarketRateAsset, List<com.example.domain.model.RateHistoryPoint>>
    ): List<AssetMarketSummary> = MarketRateAsset.entries.map { asset ->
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

    private fun buildBcvUsdtComparison(
        amount: BigDecimal,
        from: Currency,
        rates: ExchangeRates
    ): BcvUsdtComparison? {
        val bcv = rates.usdToVes
        val usdt = rates.usdtToVes
        if (bcv <= BigDecimal.ZERO || usdt <= BigDecimal.ZERO) return null

        val baseUsd = if (amount <= BigDecimal.ZERO) {
            BigDecimal.ONE
        } else {
            when (from) {
                Currency.USD, Currency.USDT -> amount
                Currency.VES -> amount.divide(bcv, 4, RoundingMode.HALF_UP)
                else -> {
                    val conv = CurrencyConverter.convert(amount, from, Currency.USD, rates)
                    (conv as? ConversionResult.Success)?.amount?.takeIf { it > BigDecimal.ZERO }
                        ?: BigDecimal.ONE
                }
            }
        }

        val bcvTotal = baseUsd.multiply(bcv).setScale(2, RoundingMode.HALF_UP)
        val usdtTotal = baseUsd.multiply(usdt).setScale(2, RoundingMode.HALF_UP)
        val diffVes = usdtTotal.subtract(bcvTotal)
        val spreadPct = usdt.subtract(bcv)
            .divide(bcv, 6, RoundingMode.HALF_UP)
            .multiply(BigDecimal("100"))
            .setScale(2, RoundingMode.HALF_UP)
        val diffUsd = diffVes.divide(bcv, 2, RoundingMode.HALF_UP)

        return BcvUsdtComparison(
            baseUsdAmount = baseUsd.setScale(2, RoundingMode.HALF_UP),
            bcvUnitRate = bcv,
            usdtUnitRate = usdt,
            bcvTotalVes = bcvTotal,
            usdtTotalVes = usdtTotal,
            differenceVes = diffVes,
            spreadPercent = spreadPct,
            differenceUsdAtBcv = diffUsd
        )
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
        if (isInitialDefaultInput) {
            isInitialDefaultInput = false
            _rawInput.value = digit
            return
        }

        val current = _rawInput.value
        val sep = uiState.value.preferences.numberFormatStyle.decimalSeparator
        val maxLen = 32
        if (current.length >= maxLen) return

        val operand = ExpressionEvaluator.currentOperand(current)
        if (operand.length >= 14) return

        val maxDecimals = if (_fromCurrency.value == Currency.BTC) 8 else maxOf(2, uiState.value.preferences.decimalPlaces)
        val activeSep = when {
            operand.contains(sep) -> sep
            operand.contains(',') -> ','
            operand.contains('.') -> '.'
            else -> null
        }
        if (activeSep != null) {
            val decimalsTyped = operand.substringAfter(activeSep).length
            if (decimalsTyped >= maxDecimals) return
        }

        _rawInput.value = when {
            current == "0" -> digit
            operand == "0" && current.length > 1 -> current.dropLast(1) + digit
            else -> current + digit
        }
    }

    fun onDecimalPressed() {
        isInitialDefaultInput = false
        val sep = uiState.value.preferences.numberFormatStyle.decimalSeparator
        val current = _rawInput.value
        val operand = ExpressionEvaluator.currentOperand(current)
        if (operand.contains(sep) || operand.contains('.') || operand.contains(',')) return
        _rawInput.value = when {
            current.isEmpty() -> "0$sep"
            ExpressionEvaluator.endsWithOperator(current) -> "${current}0$sep"
            else -> "$current$sep"
        }
    }

    fun onOperatorPressed(operator: Char) {
        isInitialDefaultInput = false
        val current = _rawInput.value
        if (current.isEmpty()) return
        if (current.length >= 30 && !ExpressionEvaluator.endsWithOperator(current)) return

        _rawInput.value = when {
            ExpressionEvaluator.endsWithOperator(current) -> current.dropLast(1) + operator
            current.last() == ',' || current.last() == '.' -> current.dropLast(1) + operator
            else -> current + operator
        }
    }

    fun onEqualsPressed() {
        isInitialDefaultInput = false
        val current = _rawInput.value
        if (!ExpressionEvaluator.hasOperator(current)) return
        val style = uiState.value.preferences.numberFormatStyle
        val eval = ExpressionEvaluator.evaluate(current, style)
        if (eval is ParseAmountResult.Valid) {
            val decimals = if (_fromCurrency.value == Currency.BTC) 8 else maxOf(2, uiState.value.preferences.decimalPlaces)
            _rawInput.value = MoneyFormatter.formatEditableInput(eval.value, style, decimals)
        }
    }

    fun onBackspacePressed() {
        isInitialDefaultInput = false
        val current = _rawInput.value
        _rawInput.value = if (current.length <= 1) "" else current.dropLast(1)
    }

    fun onClearPressed() {
        isInitialDefaultInput = false
        _rawInput.value = ""
    }

    fun onQuickAmountSelected(amount: String) {
        isInitialDefaultInput = false
        _rawInput.value = amount
    }

    fun onFromCurrencyChanged(currency: Currency) {
        userSelectedPair = true
        if (currency == _toCurrency.value) {
            _toCurrency.value = _fromCurrency.value
        }
        _fromCurrency.value = currency
    }

    fun onToCurrencyChanged(currency: Currency) {
        userSelectedPair = true
        if (currency == _fromCurrency.value) {
            _fromCurrency.value = _toCurrency.value
        }
        _toCurrency.value = currency
    }

    fun onQuickReferenceSelected(sourceCurrency: Currency) {
        userSelectedPair = true
        val target = if (sourceCurrency == Currency.BTC) Currency.USD else Currency.VES
        _fromCurrency.value = sourceCurrency
        _toCurrency.value = if (target == sourceCurrency) Currency.USD else target
        if (sourceCurrency == Currency.BTC && _rawInput.value.isBlank()) {
            _rawInput.value = "1"
            isInitialDefaultInput = true
        }
    }

    fun onSwapCurrencies() {
        userSelectedPair = true
        val prevFrom = _fromCurrency.value
        _fromCurrency.value = _toCurrency.value
        _toCurrency.value = prevFrom
    }

    fun loadPreset(amount: BigDecimal, from: Currency, to: Currency) {
        userSelectedPair = true
        isInitialDefaultInput = false
        val prefs = uiState.value.preferences
        val decimals = if (from == Currency.BTC) 8 else maxOf(2, prefs.decimalPlaces)
        _fromCurrency.value = from
        _toCurrency.value = to
        _rawInput.value = MoneyFormatter.formatEditableInput(amount, prefs.numberFormatStyle, decimals)
    }

    fun loadPair(from: Currency, to: Currency) {
        userSelectedPair = true
        _fromCurrency.value = from
        _toCurrency.value = to
        if (_rawInput.value.isBlank()) {
            _rawInput.value = "1"
            isInitialDefaultInput = true
        }
    }

    fun loadUsdToVesPreset() {
        userSelectedPair = true
        _fromCurrency.value = Currency.USD
        _toCurrency.value = Currency.VES
        if (_rawInput.value.isBlank()) {
            _rawInput.value = "1"
            isInitialDefaultInput = true
        }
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
            _snackbarMessage.value = sanitizeRefreshMessage(result.message)
        }
    }

    fun notifyCopiedPagoMovil(copiedText: String) {
        _snackbarMessage.value = "Copiado $copiedText Bs listo para Pago Móvil"
    }

    fun saveCurrentConversion() {
        if (!isSavingConversion.compareAndSet(false, true)) return

        val state = uiState.value
        if (state.parsedAmount <= BigDecimal.ZERO || state.inputError != null) {
            isSavingConversion.set(false)
            _snackbarMessage.value = "Ingresa un monto válido para guardar"
            return
        }
        viewModelScope.launch {
            try {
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
            } finally {
                isSavingConversion.set(false)
            }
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

    private fun sanitizeRefreshMessage(raw: String): String = when {
        raw.contains("cloudflare", ignoreCase = true) || raw.contains("api", ignoreCase = true) ->
            "Tasas actualizadas"
        else -> raw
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
