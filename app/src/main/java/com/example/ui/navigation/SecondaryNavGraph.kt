package com.example.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.example.di.AppContainer
import com.example.ui.screens.BillSplitterScreen
import com.example.ui.screens.ChangeCalculatorScreen
import com.example.ui.screens.MixedPaymentScreen
import com.example.ui.screens.OcrScannerScreen
import com.example.ui.screens.PrivacyPolicyScreen
import com.example.ui.screens.ShoppingListScreen
import com.example.ui.screens.TargetAlertsScreen
import com.example.ui.viewmodel.BillSplitterViewModel
import com.example.ui.viewmodel.CalculatorViewModel
import com.example.ui.viewmodel.ChangeViewModel
import com.example.ui.viewmodel.MixedPaymentViewModel
import com.example.ui.viewmodel.OcrViewModel
import com.example.ui.viewmodel.ShoppingViewModel
import com.example.ui.viewmodel.TargetAlertsViewModel

internal fun NavGraphBuilder.kambioSecondaryDestinations(
    container: AppContainer,
    calculatorViewModel: CalculatorViewModel,
    secondaryEnter: EnterTransition,
    secondaryExit: ExitTransition,
    onPopBack: () -> Unit
) {
    composable<OcrRoute>(
        enterTransition = { secondaryEnter },
        exitTransition = { secondaryExit },
        popEnterTransition = { secondaryEnter },
        popExitTransition = { secondaryExit }
    ) {
        val ocrViewModel: OcrViewModel = viewModel(
            factory = OcrViewModel.Factory(
                localOcrService = container.localOcrService,
                ratesRepository = container.ratesRepository,
                historyRepository = container.historyRepository,
                preferencesRepository = container.preferencesRepository
            )
        )
        val ocrState by ocrViewModel.uiState.collectAsStateWithLifecycle()
        OcrScannerScreen(
            state = ocrState,
            onBack = onPopBack,
            onBitmapCaptured = ocrViewModel::analyzeBitmap,
            onGalleryImageSelected = ocrViewModel::analyzeGalleryUri,
            onSelectCandidate = ocrViewModel::selectCandidate,
            onPriceTextChanged = ocrViewModel::onEditablePriceChanged,
            onCurrencySelected = ocrViewModel::onCurrencySelected,
            onToggleEditing = ocrViewModel::toggleEditingPrice,
            onOpenManualEntry = ocrViewModel::openManualEntryFallback,
            onRetake = ocrViewModel::returnToCamera,
            onConfirmConvert = {
                ocrViewModel.confirmAndRecordConversion { amount, from, to ->
                    calculatorViewModel.loadPreset(amount, from, to)
                    onPopBack()
                }
            },
            onConsumeScanEvent = ocrViewModel::consumeScanEvent
        )
    }

    composable<ChangeRoute>(
        enterTransition = { secondaryEnter },
        exitTransition = { secondaryExit },
        popEnterTransition = { secondaryEnter },
        popExitTransition = { secondaryExit }
    ) {
        val changeViewModel: ChangeViewModel = viewModel(
            factory = ChangeViewModel.Factory(
                ratesRepository = container.ratesRepository,
                historyRepository = container.historyRepository,
                preferencesRepository = container.preferencesRepository
            )
        )
        val changeState by changeViewModel.uiState.collectAsStateWithLifecycle()
        ChangeCalculatorScreen(
            state = changeState,
            onBack = onPopBack,
            onTotalChanged = changeViewModel::onTotalChanged,
            onTotalCurrencyChanged = changeViewModel::onTotalCurrencyChanged,
            onReceivedChanged = changeViewModel::onReceivedChanged,
            onReceivedCurrencyChanged = changeViewModel::onReceivedCurrencyChanged,
            onQuickBill = changeViewModel::onQuickReceivedBill,
            onToggleShowInVes = changeViewModel::onToggleShowInVes,
            onClear = changeViewModel::clearInputs,
            onSave = changeViewModel::saveToHistory,
            onBuildShareText = changeViewModel::buildShareText,
            onClearSnackbar = changeViewModel::clearSnackbar
        )
    }

    composable<ShoppingRoute>(
        enterTransition = { secondaryEnter },
        exitTransition = { secondaryExit },
        popEnterTransition = { secondaryEnter },
        popExitTransition = { secondaryExit }
    ) {
        val shoppingViewModel: ShoppingViewModel = viewModel(
            factory = ShoppingViewModel.Factory(
                shoppingRepository = container.shoppingRepository,
                ratesRepository = container.ratesRepository,
                preferencesRepository = container.preferencesRepository
            )
        )
        val shoppingState by shoppingViewModel.uiState.collectAsStateWithLifecycle()
        ShoppingListScreen(
            state = shoppingState,
            onBack = onPopBack,
            onSelectList = shoppingViewModel::selectList,
            onCreateList = shoppingViewModel::createList,
            onUpdateBudget = shoppingViewModel::updateActiveBudget,
            onDeleteList = shoppingViewModel::deleteActiveList,
            onSaveItem = shoppingViewModel::saveItem,
            onTogglePurchased = shoppingViewModel::togglePurchased,
            onDeleteItem = shoppingViewModel::deleteItem,
            onBuildShareText = shoppingViewModel::buildShareText,
            onClearSnackbar = shoppingViewModel::clearSnackbar
        )
    }

    composable<TargetAlertsRoute>(
        enterTransition = { secondaryEnter },
        exitTransition = { secondaryExit },
        popEnterTransition = { secondaryEnter },
        popExitTransition = { secondaryExit }
    ) {
        val targetAlertsViewModel: TargetAlertsViewModel = viewModel(
            factory = TargetAlertsViewModel.Factory(container)
        )
        val targetAlertsState by targetAlertsViewModel.uiState.collectAsStateWithLifecycle()
        TargetAlertsScreen(
            state = targetAlertsState,
            onBack = onPopBack,
            onCreateAlert = targetAlertsViewModel::createAlert,
            onToggleAlert = targetAlertsViewModel::toggleAlert,
            onDeleteAlert = targetAlertsViewModel::deleteAlert,
            onClearSnackbar = targetAlertsViewModel::clearSnackbar
        )
    }

    composable<MixedPaymentRoute>(
        enterTransition = { secondaryEnter },
        exitTransition = { secondaryExit },
        popEnterTransition = { secondaryEnter },
        popExitTransition = { secondaryExit }
    ) {
        val mixedViewModel: MixedPaymentViewModel = viewModel(
            factory = MixedPaymentViewModel.Factory(
                ratesRepository = container.ratesRepository,
                historyRepository = container.historyRepository,
                preferencesRepository = container.preferencesRepository
            )
        )
        val mixedState by mixedViewModel.uiState.collectAsStateWithLifecycle()
        MixedPaymentScreen(
            state = mixedState,
            onBack = onPopBack,
            onTotalChanged = mixedViewModel::onTotalChanged,
            onTotalCurrencyChanged = mixedViewModel::onTotalCurrencyChanged,
            onUsdPaidChanged = mixedViewModel::onUsdPaidChanged,
            onAddUsdBill = mixedViewModel::onAddUsdBill,
            onVesPaidChanged = mixedViewModel::onVesPaidChanged,
            onSelectRateOption = mixedViewModel::onSelectRateOption,
            onClear = mixedViewModel::clearAll,
            onSave = mixedViewModel::saveToHistory,
            onBuildShareText = mixedViewModel::buildShareText,
            onClearSnackbar = mixedViewModel::clearSnackbar
        )
    }

    composable<BillSplitterRoute>(
        enterTransition = { secondaryEnter },
        exitTransition = { secondaryExit },
        popEnterTransition = { secondaryEnter },
        popExitTransition = { secondaryExit }
    ) {
        val billViewModel: BillSplitterViewModel = viewModel(
            factory = BillSplitterViewModel.Factory(
                ratesRepository = container.ratesRepository,
                preferencesRepository = container.preferencesRepository
            )
        )
        val billState by billViewModel.uiState.collectAsStateWithLifecycle()
        BillSplitterScreen(
            state = billState,
            onBack = onPopBack,
            onSelectMode = billViewModel::onSelectMode,
            onTotalChanged = billViewModel::onTotalChanged,
            onTotalCurrencyChanged = billViewModel::onTotalCurrencyChanged,
            onSelectRateOption = billViewModel::onSelectRateOption,
            onSelectTipPercent = billViewModel::onSelectTipPercent,
            onIncrementPeople = billViewModel::onIncrementPeople,
            onDecrementPeople = billViewModel::onDecrementPeople,
            onParticipantNameChanged = billViewModel::onParticipantNameChanged,
            onParticipantAmountChanged = billViewModel::onParticipantAmountChanged,
            onParticipantCurrencyChanged = billViewModel::onParticipantCurrencyChanged,
            onAddParticipant = billViewModel::onAddParticipant,
            onRemoveParticipant = billViewModel::onRemoveParticipant,
            onReset = billViewModel::reset,
            onBuildShareSummary = billViewModel::buildShareSummary,
            onClearSnackbar = billViewModel::clearSnackbar
        )
    }

    composable<PrivacyRoute>(
        enterTransition = { secondaryEnter },
        exitTransition = { secondaryExit },
        popEnterTransition = { secondaryEnter },
        popExitTransition = { secondaryExit }
    ) {
        PrivacyPolicyScreen(onBack = onPopBack)
    }
}
