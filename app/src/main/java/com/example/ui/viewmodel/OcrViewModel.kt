package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.HistoryRepository
import com.example.data.repository.RatesRepository
import com.example.domain.CurrencyConverter
import com.example.domain.MoneyFormatter
import com.example.domain.OcrConfidence
import com.example.domain.OcrPriceCandidate
import com.example.domain.ParseAmountResult
import com.example.domain.model.Currency
import com.example.domain.model.ExchangeRates
import com.example.domain.model.OperationType
import com.example.domain.model.RateSourceType
import com.example.service.LocalOcrService
import com.example.service.OcrScanOutcome
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.util.concurrent.atomic.AtomicBoolean

enum class OcrStep {
    CAMERA,
    PROCESSING,
    CONFIRMATION
}

data class OcrUiState(
    val step: OcrStep = OcrStep.CAMERA,
    val candidates: List<OcrPriceCandidate> = emptyList(),
    val selectedCandidateIndex: Int = 0,
    val editablePriceText: String = "",
    val detectedCurrency: Currency? = null,
    val isLowConfidence: Boolean = false,
    val isEditingPrice: Boolean = false,
    val errorMessage: String? = null,
    val parsedAmount: BigDecimal? = null,
    val conversions: Map<Currency, BigDecimal> = emptyMap(),
    val rates: ExchangeRates = ExchangeRates.unavailable(),
    val preferences: UserPreferences = UserPreferences(),
    val scanSucceededEvent: Boolean = false
)

class OcrViewModel(
    private val localOcrService: LocalOcrService,
    private val ratesRepository: RatesRepository,
    private val historyRepository: HistoryRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private data class InternalOcrState(
        val step: OcrStep = OcrStep.CAMERA,
        val candidates: List<OcrPriceCandidate> = emptyList(),
        val selectedIndex: Int = 0,
        val editablePriceText: String = "",
        val selectedCurrency: Currency? = null,
        val isLowConfidence: Boolean = false,
        val isEditingPrice: Boolean = false,
        val errorMessage: String? = null,
        val scanSucceededEvent: Boolean = false
    )

    private val _internal = MutableStateFlow(InternalOcrState())
    private val isConfirming = AtomicBoolean(false)
    private var activeScanJob: Job? = null

    val uiState: StateFlow<OcrUiState> = combine(
        _internal,
        ratesRepository.activeRates,
        preferencesRepository.preferencesFlow
    ) { internal, rates, prefs ->
        val parseRes = MoneyFormatter.parseAmount(internal.editablePriceText, prefs.numberFormatStyle)
        val parsedAmount = (parseRes as? ParseAmountResult.Valid)?.value?.takeIf { it > BigDecimal.ZERO }
        val activeCurrency = internal.selectedCurrency
        val conversions = if (parsedAmount != null && activeCurrency != null) {
            CurrencyConverter.convertToAll(parsedAmount, activeCurrency, rates, prefs.favoriteCurrencies)
        } else {
            emptyMap()
        }

        OcrUiState(
            step = internal.step,
            candidates = internal.candidates,
            selectedCandidateIndex = internal.selectedIndex,
            editablePriceText = internal.editablePriceText,
            detectedCurrency = internal.selectedCurrency,
            isLowConfidence = internal.isLowConfidence,
            isEditingPrice = internal.isEditingPrice,
            errorMessage = internal.errorMessage,
            parsedAmount = parsedAmount,
            conversions = conversions,
            rates = rates,
            preferences = prefs,
            scanSucceededEvent = internal.scanSucceededEvent
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = OcrUiState()
    )

    fun analyzeBitmap(bitmap: Bitmap) {
        activeScanJob?.cancel()
        _internal.value = _internal.value.copy(
            step = OcrStep.PROCESSING,
            errorMessage = null,
            scanSucceededEvent = false
        )
        activeScanJob = viewModelScope.launch {
            val outcome = localOcrService.analyzeBitmap(bitmap)
            handleOutcome(outcome)
        }
    }

    fun analyzeGalleryUri(context: Context, uri: Uri) {
        activeScanJob?.cancel()
        _internal.value = _internal.value.copy(
            step = OcrStep.PROCESSING,
            errorMessage = null,
            scanSucceededEvent = false
        )
        activeScanJob = viewModelScope.launch {
            val outcome = localOcrService.analyzeUri(context, uri)
            handleOutcome(outcome)
        }
    }

    private fun handleOutcome(outcome: OcrScanOutcome) {
        val style = uiState.value.preferences.numberFormatStyle
        when (outcome) {
            is OcrScanOutcome.Success -> {
                val parsed = outcome.result
                val primary = parsed.primary
                if (primary == null) {
                    _internal.value = _internal.value.copy(
                        step = OcrStep.CAMERA,
                        errorMessage = "No se detectó un precio legible. Intenta acercar más la etiqueta."
                    )
                    return
                }
                _internal.value = InternalOcrState(
                    step = OcrStep.CONFIRMATION,
                    candidates = parsed.candidates,
                    selectedIndex = 0,
                    editablePriceText = MoneyFormatter.formatEditableInput(primary.amount, style, 2),
                    selectedCurrency = primary.currency,
                    isLowConfidence = parsed.isLowConfidence,
                    isEditingPrice = false,
                    errorMessage = null,
                    scanSucceededEvent = true
                )
            }
            OcrScanOutcome.TooDark -> {
                _internal.value = _internal.value.copy(
                    step = OcrStep.CAMERA,
                    errorMessage = "La imagen parece demasiado oscura. Enciende el flash o mejora la iluminación."
                )
            }
            is OcrScanOutcome.Unreadable -> {
                _internal.value = _internal.value.copy(
                    step = OcrStep.CAMERA,
                    errorMessage = "No se detectó un precio legible. Intenta enfocar solo el número o ingresa el precio manualmente."
                )
            }
            is OcrScanOutcome.Error -> {
                _internal.value = _internal.value.copy(
                    step = OcrStep.CAMERA,
                    errorMessage = outcome.message
                )
            }
        }
    }

    fun selectCandidate(index: Int) {
        val candidates = _internal.value.candidates
        val candidate = candidates.getOrNull(index) ?: return
        val style = uiState.value.preferences.numberFormatStyle
        _internal.value = _internal.value.copy(
            selectedIndex = index,
            editablePriceText = MoneyFormatter.formatEditableInput(candidate.amount, style, 2),
            selectedCurrency = candidate.currency,
            isLowConfidence = candidate.confidence == OcrConfidence.LOW,
            errorMessage = null
        )
    }

    fun onEditablePriceChanged(value: String) {
        if (value.length <= 16) {
            _internal.value = _internal.value.copy(
                editablePriceText = value,
                errorMessage = null
            )
        }
    }

    fun onCurrencySelected(currency: Currency) {
        _internal.value = _internal.value.copy(
            selectedCurrency = currency,
            errorMessage = null
        )
    }

    fun toggleEditingPrice(editing: Boolean) {
        _internal.value = _internal.value.copy(isEditingPrice = editing)
    }

    fun openManualEntryFallback() {
        activeScanJob?.cancel()
        _internal.value = InternalOcrState(
            step = OcrStep.CONFIRMATION,
            candidates = emptyList(),
            editablePriceText = "",
            selectedCurrency = Currency.USD,
            isLowConfidence = false,
            isEditingPrice = true
        )
    }

    fun returnToCamera() {
        activeScanJob?.cancel()
        _internal.value = InternalOcrState(step = OcrStep.CAMERA)
    }

    fun consumeScanEvent() {
        _internal.value = _internal.value.copy(scanSucceededEvent = false)
    }

    fun clearError() {
        _internal.value = _internal.value.copy(errorMessage = null)
    }

    fun confirmAndRecordConversion(onComplete: (BigDecimal, Currency, Currency) -> Unit) {
        if (!isConfirming.compareAndSet(false, true)) return

        val state = uiState.value
        val amount = state.parsedAmount
        val currency = state.detectedCurrency
        if (amount == null || amount <= BigDecimal.ZERO) {
            isConfirming.set(false)
            _internal.value = _internal.value.copy(errorMessage = "Precio inválido. Verifica el número ingresado.")
            return
        }
        if (currency == null) {
            isConfirming.set(false)
            _internal.value = _internal.value.copy(errorMessage = "No se identificó la moneda. Selecciona una.")
            return
        }

        val targetCurrency = if (currency == Currency.VES) Currency.USD else Currency.VES
        val convertedTarget = state.conversions[targetCurrency]
            ?: CurrencyConverter.convertAmountOrZero(amount, currency, targetCurrency, state.rates)
        val style = state.preferences.numberFormatStyle
        val decimals = state.preferences.decimalPlaces

        val summary = "${MoneyFormatter.formatWithCurrency(amount, currency, style, decimals)} → ${
            MoneyFormatter.formatWithCurrency(convertedTarget, targetCurrency, style, decimals)
        }"

        viewModelScope.launch {
            try {
                historyRepository.recordOperation(
                    type = OperationType.OCR_SCAN,
                    sourceAmount = amount,
                    sourceCurrency = currency,
                    targetAmount = convertedTarget,
                    targetCurrency = targetCurrency,
                    rateUsed = CurrencyConverter.unitRate(currency, targetCurrency, state.rates),
                    rateSourceLabel = state.rates.sourceName,
                    isManualRate = state.rates.sourceType == RateSourceType.MANUAL,
                    summaryText = summary
                )
                onComplete(amount, currency, targetCurrency)
                _internal.value = InternalOcrState(step = OcrStep.CAMERA)
            } finally {
                isConfirming.set(false)
            }
        }
    }

    class Factory(
        private val localOcrService: LocalOcrService,
        private val ratesRepository: RatesRepository,
        private val historyRepository: HistoryRepository,
        private val preferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            OcrViewModel(localOcrService, ratesRepository, historyRepository, preferencesRepository) as T
    }
}
