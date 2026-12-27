package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.RatesRepository
import com.example.domain.MoneyFormatter
import com.example.domain.model.ChartPeriod
import com.example.domain.model.ExchangeRates
import com.example.domain.model.MarketRateAsset
import com.example.domain.model.RateHistoryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode

data class AssetMarketSummary(
    val asset: MarketRateAsset,
    val currentValue: BigDecimal,
    val changePercent7d: BigDecimal,
    val sparklineValues: List<Double>,
    val secondaryCaption: String
)

data class MarketUiState(
    val selectedAsset: MarketRateAsset = MarketRateAsset.BCV,
    val selectedPeriod: ChartPeriod = ChartPeriod.D30,
    val visiblePoints: List<RateHistoryPoint> = emptyList(),
    val periodDeltaPercent: BigDecimal = BigDecimal.ZERO,
    val periodDeltaAbsolute: BigDecimal = BigDecimal.ZERO,
    val periodHigh: BigDecimal = BigDecimal.ZERO,
    val periodLow: BigDecimal = BigDecimal.ZERO,
    val periodAverage: BigDecimal = BigDecimal.ZERO,
    val assetSummaries: List<AssetMarketSummary> = emptyList(),
    val rates: ExchangeRates = ExchangeRates.unavailable(),
    val preferences: UserPreferences = UserPreferences(),
    val isRefreshing: Boolean = false
)

class MarketViewModel(
    private val ratesRepository: RatesRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _selectedAsset = MutableStateFlow(MarketRateAsset.BCV)
    private val _selectedPeriod = MutableStateFlow(ChartPeriod.D30)

    val uiState: StateFlow<MarketUiState> = combine(
        _selectedAsset,
        _selectedPeriod,
        ratesRepository.activeRates,
        ratesRepository.rateHistoryByAsset,
        preferencesRepository.preferencesFlow,
        ratesRepository.isRefreshing
    ) { values ->
        val asset = values[0] as MarketRateAsset
        val period = values[1] as ChartPeriod
        val rates = values[2] as ExchangeRates
        @Suppress("UNCHECKED_CAST")
        val historyMap = values[3] as Map<MarketRateAsset, List<RateHistoryPoint>>
        val prefs = values[4] as UserPreferences
        val refreshing = values[5] as Boolean

        val fullSeries = historyMap[asset].orEmpty()
        val sliced = if (fullSeries.isEmpty()) emptyList() else fullSeries.takeLast(period.days.coerceAtMost(fullSeries.size))

        val firstVal = sliced.firstOrNull()?.value ?: BigDecimal.ZERO
        val lastVal = sliced.lastOrNull()?.value ?: rates.valueForAsset(asset)
        val absDelta = if (sliced.size >= 2) lastVal.subtract(firstVal).setScale(2, RoundingMode.HALF_UP) else BigDecimal.ZERO
        val pctDelta = if (sliced.size >= 2 && firstVal > BigDecimal.ZERO) {
            absDelta.divide(firstVal, 6, RoundingMode.HALF_UP)
                .multiply(BigDecimal("100"))
                .setScale(2, RoundingMode.HALF_UP)
        } else {
            BigDecimal.ZERO
        }

        val high = sliced.maxOfOrNull { it.value } ?: lastVal
        val low = sliced.minOfOrNull { it.value } ?: lastVal
        val avg = if (sliced.isNotEmpty()) {
            sliced.fold(BigDecimal.ZERO) { acc, pt -> acc.add(pt.value) }
                .divide(BigDecimal(sliced.size), 2, RoundingMode.HALF_UP)
        } else {
            lastVal
        }

        val summaries = MarketRateAsset.entries.map { itemAsset ->
            val series = historyMap[itemAsset].orEmpty()
            val last7 = series.takeLast(7)
            val start7 = last7.firstOrNull()?.value ?: BigDecimal.ZERO
            val end7 = last7.lastOrNull()?.value ?: BigDecimal.ZERO
            val pct7 = if (last7.size >= 2 && start7 > BigDecimal.ZERO) {
                end7.subtract(start7)
                    .divide(start7, 6, RoundingMode.HALF_UP)
                    .multiply(BigDecimal("100"))
                    .setScale(2, RoundingMode.HALF_UP)
            } else {
                BigDecimal.ZERO
            }
            val caption = when (itemAsset) {
                MarketRateAsset.BCV -> "Oficial BCV"
                MarketRateAsset.USDT -> if (rates.usdtToVes > BigDecimal.ZERO && rates.usdToVes > BigDecimal.ZERO) {
                    "Brecha +${MoneyFormatter.formatNumber(rates.bcvUsdtSpreadPercent, prefs.numberFormatStyle, 2)}%"
                } else {
                    "Mercado P2P"
                }
                MarketRateAsset.EUR -> if (rates.usdToEur > BigDecimal.ZERO) {
                    "1 EUR = ${MoneyFormatter.formatNumber(BigDecimal.ONE.divide(rates.usdToEur, 4, RoundingMode.HALF_UP), prefs.numberFormatStyle, 2)} USD"
                } else {
                    "Euro BCV"
                }
                MarketRateAsset.BTC -> if (rates.btcToVes > BigDecimal.ZERO) {
                    "≈ ${MoneyFormatter.formatNumber(rates.btcToVes, prefs.numberFormatStyle, 0)} Bs"
                } else {
                    "Bitcoin Spot"
                }
            }

            AssetMarketSummary(
                asset = itemAsset,
                currentValue = rates.valueForAsset(itemAsset),
                changePercent7d = pct7,
                sparklineValues = series.takeLast(15).map { it.value.toDouble() },
                secondaryCaption = caption
            )
        }

        MarketUiState(
            selectedAsset = asset,
            selectedPeriod = period,
            visiblePoints = sliced,
            periodDeltaPercent = pctDelta,
            periodDeltaAbsolute = absDelta,
            periodHigh = high,
            periodLow = low,
            periodAverage = avg,
            assetSummaries = summaries,
            rates = rates,
            preferences = prefs,
            isRefreshing = refreshing
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MarketUiState()
    )

    fun selectAsset(asset: MarketRateAsset) {
        _selectedAsset.value = asset
    }

    fun selectPeriod(period: ChartPeriod) {
        _selectedPeriod.value = period
    }

    fun refreshAll() {
        viewModelScope.launch {
            ratesRepository.refreshRates()
            ratesRepository.refreshHistoryNow()
        }
    }

    fun buildMarketShareText(): String {
        val state = uiState.value
        val style = state.preferences.numberFormatStyle
        val r = state.rates
        return buildString {
            appendLine("Calculadora Venezuela · Resumen de Tasas")
            appendLine()
            appendLine("USD BCV: ${MoneyFormatter.formatNumber(r.usdToVes, style, 2)} Bs")
            appendLine("USDT: ${MoneyFormatter.formatNumber(r.usdtToVes, style, 2)} Bs")
            appendLine("Brecha BCV/USDT: ${MoneyFormatter.formatNumber(r.bcvUsdtSpreadPercent, style, 2)}% (+${MoneyFormatter.formatNumber(r.bcvUsdtDiffVes, style, 2)} Bs)")
            appendLine("Euro (EUR): ${MoneyFormatter.formatNumber(r.eurToVes, style, 2)} Bs")
            appendLine("Bitcoin (BTC): $${MoneyFormatter.formatNumber(r.btcToUsd, style, 2)} USD")
            appendLine()
            append("Fuente: ${r.sourceName} · ${MoneyFormatter.formatRelativeUpdate(r.updatedAtEpochMillis)}")
        }
    }

    class Factory(
        private val ratesRepository: RatesRepository,
        private val preferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            MarketViewModel(ratesRepository, preferencesRepository) as T
    }
}
