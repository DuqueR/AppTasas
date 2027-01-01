package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.RatesRepository
import com.example.di.AppContainer
import com.example.domain.MoneyFormatter
import com.example.domain.ParseAmountResult
import com.example.domain.model.Currency
import com.example.domain.model.ExchangeRates
import com.example.domain.model.MarketRateAsset
import com.example.domain.model.NumberFormatStyle
import com.example.domain.model.RateMode
import com.example.ui.theme.TextSizePreference
import com.example.ui.theme.ThemeMode
import com.example.widget.KambioWidgetType
import com.example.widget.WidgetPinResult
import com.example.widget.WidgetSyncCoordinator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.math.BigDecimal

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val activeRates: ExchangeRates = ExchangeRates.unavailable(),
    val isRefreshing: Boolean = false,
    val snackbarMessage: String? = null
)

class SettingsViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val preferencesRepository: UserPreferencesRepository = container.preferencesRepository
    private val ratesRepository: RatesRepository = container.ratesRepository
    private val _snackbar = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesRepository.preferencesFlow,
        ratesRepository.activeRates,
        ratesRepository.isRefreshing,
        _snackbar
    ) { prefs, rates, refreshing, snack ->
        SettingsUiState(
            preferences = prefs,
            activeRates = rates,
            isRefreshing = refreshing,
            snackbarMessage = snack
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SettingsUiState()
    )

    fun moveFavoriteUp(currency: Currency) {
        val current = uiState.value.preferences.favoriteCurrencies.toMutableList()
        val idx = current.indexOf(currency)
        if (idx > 0) {
            current.removeAt(idx)
            current.add(idx - 1, currency)
            viewModelScope.launch { preferencesRepository.setFavoriteOrder(current) }
        }
    }

    fun moveFavoriteDown(currency: Currency) {
        val current = uiState.value.preferences.favoriteCurrencies.toMutableList()
        val idx = current.indexOf(currency)
        if (idx in 0 until current.lastIndex) {
            current.removeAt(idx)
            current.add(idx + 1, currency)
            viewModelScope.launch { preferencesRepository.setFavoriteOrder(current) }
        }
    }

    fun setDefaultFrom(currency: Currency) {
        val currentTo = uiState.value.preferences.defaultToCurrency
        val newTo = if (currency == currentTo) uiState.value.preferences.defaultFromCurrency else currentTo
        viewModelScope.launch { preferencesRepository.setDefaultCurrencies(currency, newTo) }
    }

    fun setDefaultTo(currency: Currency) {
        val currentFrom = uiState.value.preferences.defaultFromCurrency
        val newFrom = if (currency == currentFrom) uiState.value.preferences.defaultToCurrency else currentFrom
        viewModelScope.launch { preferencesRepository.setDefaultCurrencies(newFrom, currency) }
    }

    fun setRateMode(mode: RateMode) {
        viewModelScope.launch {
            preferencesRepository.setRateMode(mode)
            if (mode == RateMode.AUTOMATIC) {
                val res = ratesRepository.refreshRates()
                _snackbar.value = sanitizeRateStatusMessage(res.message)
            } else {
                _snackbar.value = "Modo manual activado"
            }
        }
    }

    fun saveManualRate(usdToVesInput: String, usdtToVesInput: String = ""): Boolean {
        val style = uiState.value.preferences.numberFormatStyle
        val parsedUsd = MoneyFormatter.parseAmount(usdToVesInput, style)
        if (parsedUsd !is ParseAmountResult.Valid || parsedUsd.value <= BigDecimal.ZERO) {
            _snackbar.value = "Ingresa una tasa BCV válida mayor a cero"
            return false
        }
        val parsedUsdt = if (usdtToVesInput.isNotBlank()) {
            val resUsdt = MoneyFormatter.parseAmount(usdtToVesInput, style)
            if (resUsdt !is ParseAmountResult.Valid || resUsdt.value <= BigDecimal.ZERO) {
                _snackbar.value = "Ingresa una tasa USDT válida o déjala vacía"
                return false
            }
            resUsdt.value
        } else {
            null
        }
        viewModelScope.launch {
            preferencesRepository.setManualRates(
                usdToVes = parsedUsd.value,
                usdtToVes = parsedUsdt
            )
            preferencesRepository.setRateMode(RateMode.MANUAL)
            WidgetSyncCoordinator.updateAllWidgetsDirectly(container.context)
            _snackbar.value = "Tasas manuales aplicadas"
        }
        return true
    }

    fun refreshRatesNow() {
        viewModelScope.launch {
            val res = ratesRepository.refreshRates()
            _snackbar.value = sanitizeRateStatusMessage(res.message)
        }
    }

    fun setNumberFormatStyle(style: NumberFormatStyle) {
        viewModelScope.launch {
            preferencesRepository.setNumberFormatStyle(style)
            WidgetSyncCoordinator.updateAllWidgetsDirectly(container.context)
        }
    }

    fun setDecimalPlaces(decimals: Int) {
        viewModelScope.launch { preferencesRepository.setDecimalPlaces(decimals) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setWidgetThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setWidgetThemeMode(mode)
            WidgetSyncCoordinator.updateAllWidgetsDirectly(container.context)
            val label = when (mode) {
                ThemeMode.SYSTEM -> "Automático (sistema)"
                ThemeMode.LIGHT -> "Claro editorial"
                ThemeMode.DARK -> "Oscuro petrol"
            }
            _snackbar.value = "Tema de widgets: $label"
        }
    }

    fun requestPinWidget(
        hostContext: Context = container.context,
        type: KambioWidgetType
    ) {
        viewModelScope.launch {
            val previewViews = runCatching {
                WidgetSyncCoordinator.buildPinPreviewRemoteViews(hostContext, type)
            }.getOrNull()
            val result = WidgetSyncCoordinator.requestPinWidget(hostContext, type, previewViews)
            val widgetName = when (type) {
                KambioWidgetType.RATES_BOARD -> "Monitor de tasas"
                KambioWidgetType.QUICK_CONVERTER -> "Conversor rápido"
            }
            _snackbar.value = when (result) {
                WidgetPinResult.REQUESTED ->
                    "Confirma para añadir $widgetName a tu pantalla de inicio"
                WidgetPinResult.UNSUPPORTED ->
                    "Mantén presionada tu pantalla de inicio → Widgets → Kambio para añadir $widgetName"
            }
        }
    }

    fun setTextSize(pref: TextSizePreference) {
        viewModelScope.launch {
            preferencesRepository.setTextSizePreference(pref)
            WidgetSyncCoordinator.updateAllWidgetsDirectly(container.context)
        }
    }

    fun setVibrateOnScan(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setVibrateOnScan(enabled) }
    }

    fun setPriceAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.setPriceAlertsEnabled(enabled)
            _snackbar.value = if (enabled) {
                "Avisos de cambio de tasa activados"
            } else {
                "Avisos de cambio de tasa desactivados"
            }
        }
    }

    fun setAlertAssetEnabled(asset: MarketRateAsset, enabled: Boolean) {
        viewModelScope.launch {
            container.setAlertAssetEnabled(asset, enabled)
            _snackbar.value = if (enabled) {
                "Avisos activados para ${asset.shortTitle}"
            } else {
                "Avisos pausados para ${asset.shortTitle}"
            }
        }
    }

    fun setAlertCheckIntervalMinutes(minutes: Int) {
        viewModelScope.launch {
            container.setAlertCheckIntervalMinutes(minutes)
            val label = if (minutes == 60) "cada hora" else "cada $minutes min"
            _snackbar.value = "Revisaremos las tasas $label"
        }
    }

    fun clearAllLocalData() {
        viewModelScope.launch {
            container.clearAllLocalData()
            _snackbar.value = "Se borraron los datos de este dispositivo"
        }
    }

    fun clearSnackbar() {
        _snackbar.value = null
    }

    private fun sanitizeRateStatusMessage(raw: String): String {
        return when {
            raw.contains("sin conexión", ignoreCase = true) || raw.contains("offline", ignoreCase = true) ->
                "Sin conexión · Mostrando la última tasa guardada"
            raw.contains("actualizada", ignoreCase = true) || raw.contains("sincronizada", ignoreCase = true) ->
                "Tasas actualizadas"
            raw.contains("cloudflare", ignoreCase = true) || raw.contains("api", ignoreCase = true) || raw.contains("error", ignoreCase = true) ->
                "No se pudo actualizar ahora · Usando la última tasa guardada"
            else -> raw
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SettingsViewModel(container) as T
    }
}
