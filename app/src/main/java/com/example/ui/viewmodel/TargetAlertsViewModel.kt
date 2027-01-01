package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.UserPreferences
import com.example.di.AppContainer
import com.example.domain.MoneyFormatter
import com.example.domain.ParseAmountResult
import com.example.domain.TargetAlertDirection
import com.example.domain.TargetPriceAlert
import com.example.domain.model.ExchangeRates
import com.example.domain.model.MarketRateAsset
import com.example.service.RateNotificationManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.math.BigDecimal

data class TargetAlertsUiState(
    val alerts: List<TargetPriceAlert> = emptyList(),
    val rates: ExchangeRates = ExchangeRates.unavailable(),
    val preferences: UserPreferences = UserPreferences(),
    val snackbarMessage: String? = null
) {
    val activeCount: Int get() = alerts.count { it.isActive }
}

class TargetAlertsViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val snackbarFlow = MutableStateFlow<String?>(null)

    val uiState: StateFlow<TargetAlertsUiState> = combine(
        container.targetPriceAlertRepository.observeAlerts(),
        container.ratesRepository.activeRates,
        container.preferencesRepository.preferencesFlow,
        snackbarFlow
    ) { alerts, rates, prefs, snack ->
        TargetAlertsUiState(
            alerts = alerts,
            rates = rates,
            preferences = prefs,
            snackbarMessage = snack
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = TargetAlertsUiState()
    )

    fun createAlert(
        asset: MarketRateAsset,
        direction: TargetAlertDirection,
        rawTargetPrice: String,
        note: String
    ): Boolean {
        val style = uiState.value.preferences.numberFormatStyle
        val parsed = (MoneyFormatter.parseAmount(rawTargetPrice, style) as? ParseAmountResult.Valid)?.value
        if (parsed == null || parsed <= BigDecimal.ZERO) {
            snackbarFlow.value = "Ingresa un precio objetivo válido mayor que 0."
            return false
        }

        viewModelScope.launch {
            container.targetPriceAlertRepository.addAlert(
                asset = asset,
                direction = direction,
                targetPrice = parsed,
                note = note
            )
            container.syncBackgroundWorkerForAlerts()

            val currentRates = container.ratesRepository.getActiveRatesOnce()
            if (currentRates.hasRealRates) {
                RateNotificationManager.evaluateTargetAlertsAndNotify(
                    context = container.context,
                    targetAlertRepository = container.targetPriceAlertRepository,
                    preferencesRepository = container.preferencesRepository,
                    newRates = currentRates
                )
            }
            val style = uiState.value.preferences.numberFormatStyle
            val formattedTarget = if (asset == MarketRateAsset.BTC) {
                "$${MoneyFormatter.formatNumber(parsed, style, 2)}"
            } else {
                "${MoneyFormatter.formatNumber(parsed, style, 2)} Bs"
            }
            snackbarFlow.value = "Alerta activa: ${asset.shortTitle} ${direction.shortSymbol} $formattedTarget"
        }
        return true
    }

    fun toggleAlert(alert: TargetPriceAlert, active: Boolean) {
        viewModelScope.launch {
            container.targetPriceAlertRepository.toggleActive(alert, active)
            container.syncBackgroundWorkerForAlerts()
            snackbarFlow.value = if (active) {
                "Alerta reactivada para ${alert.asset.shortTitle}."
            } else {
                "Alerta pausada temporalmente."
            }
        }
    }

    fun deleteAlert(alert: TargetPriceAlert) {
        viewModelScope.launch {
            container.targetPriceAlertRepository.deleteAlert(alert.id)
            container.syncBackgroundWorkerForAlerts()
            snackbarFlow.value = "Alerta de ${alert.asset.shortTitle} eliminada."
        }
    }

    fun clearSnackbar() {
        snackbarFlow.value = null
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TargetAlertsViewModel(container) as T
        }
    }
}
