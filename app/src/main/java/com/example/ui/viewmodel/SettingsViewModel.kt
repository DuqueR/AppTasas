package com.example.ui.viewmodel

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
    val isFcmConfigured: Boolean = false,
    val snackbarMessage: String? = null
)

class SettingsViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val preferencesRepository: UserPreferencesRepository = container.preferencesRepository
    private val ratesRepository: RatesRepository = container.ratesRepository
    private val _snackbar = MutableStateFlow<String?>(null)
    private val fcmConfigured: Boolean = container.isFcmConfigured()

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
            isFcmConfigured = fcmConfigured,
            snackbarMessage = snack
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SettingsUiState(isFcmConfigured = fcmConfigured)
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
                _snackbar.value = res.message
            } else {
                _snackbar.value = "Modo de tasa manual activado"
            }
        }
    }

    fun saveManualRate(usdToVesInput: String, usdtToVesInput: String = "") {
        val style = uiState.value.preferences.numberFormatStyle
        val parsedUsd = MoneyFormatter.parseAmount(usdToVesInput, style)
        if (parsedUsd !is ParseAmountResult.Valid || parsedUsd.value <= BigDecimal.ZERO) {
            _snackbar.value = "Ingresa una tasa BCV válida mayor a cero"
            return
        }
        val parsedUsdt = if (usdtToVesInput.isNotBlank()) {
            (MoneyFormatter.parseAmount(usdtToVesInput, style) as? ParseAmountResult.Valid)
                ?.value?.takeIf { it > BigDecimal.ZERO }
        } else {
            null
        }
        viewModelScope.launch {
            preferencesRepository.setManualRates(
                usdToVes = parsedUsd.value,
                usdtToVes = parsedUsdt
            )
            preferencesRepository.setRateMode(RateMode.MANUAL)
            _snackbar.value = "Tasa manual guardada"
        }
    }

    fun saveCloudflareUrl(url: String) {
        val clean = url.trim().trimEnd('/')
        viewModelScope.launch {
            preferencesRepository.setCloudflareApiUrl(clean)
            if (clean.isEmpty()) {
                _snackbar.value = "Usando API pública gratuita por defecto"
            } else {
                val healthy = ratesRepository.checkCloudflareHealth(clean)
                if (healthy) {
                    val refresh = ratesRepository.refreshRates()
                    _snackbar.value = "Cloudflare conectado · ${refresh.message}"
                } else {
                    _snackbar.value = "URL guardada. El endpoint /health no respondió; se usará respaldo automático."
                }
            }
        }
    }

    fun refreshRatesNow() {
        viewModelScope.launch {
            val res = ratesRepository.refreshRates()
            _snackbar.value = res.message
        }
    }

    fun setNumberFormatStyle(style: NumberFormatStyle) {
        viewModelScope.launch { preferencesRepository.setNumberFormatStyle(style) }
    }

    fun setDecimalPlaces(decimals: Int) {
        viewModelScope.launch { preferencesRepository.setDecimalPlaces(decimals) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setTextSize(pref: TextSizePreference) {
        viewModelScope.launch { preferencesRepository.setTextSizePreference(pref) }
    }

    fun setVibrateOnScan(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setVibrateOnScan(enabled) }
    }

    fun setPriceAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.setPriceAlertsEnabled(enabled)
            _snackbar.value = if (enabled) {
                "Alertas activadas · Monitoreando variaciones de BCV, USDT y Euro"
            } else {
                "Alertas de cambio de tasa desactivadas"
            }
        }
    }

    fun setAlertAssetEnabled(asset: MarketRateAsset, enabled: Boolean) {
        viewModelScope.launch {
            container.setAlertAssetEnabled(asset, enabled)
            _snackbar.value = if (enabled) {
                "Alertas activadas para ${asset.fullTitle}"
            } else {
                "Alertas pausadas para ${asset.fullTitle}"
            }
        }
    }

    fun setPushAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.setPushAlertsEnabled(enabled)
            _snackbar.value = if (enabled) {
                if (fcmConfigured) "Notificaciones Push FCM sincronizadas" else "Push habilitado (agrega google-services.json para activar FCM)"
            } else {
                "Notificaciones Push pausadas · Solo alertas locales activas"
            }
        }
    }

    fun setAlertCheckIntervalMinutes(minutes: Int) {
        viewModelScope.launch {
            container.setAlertCheckIntervalMinutes(minutes)
            _snackbar.value = "Verificación automática ajustada a cada $minutes min"
        }
    }

    fun sendTestNotification() {
        viewModelScope.launch {
            val posted = container.sendTestRateNotification()
            _snackbar.value = if (posted) {
                "Notificación local de prueba enviada"
            } else {
                "Activa el permiso de notificaciones en el sistema para recibir alertas"
            }
        }
    }

    fun clearAllLocalData() {
        viewModelScope.launch {
            container.clearAllLocalData()
            _snackbar.value = "Todos los datos locales fueron borrados"
        }
    }

    fun clearSnackbar() {
        _snackbar.value = null
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SettingsViewModel(container) as T
    }
}
