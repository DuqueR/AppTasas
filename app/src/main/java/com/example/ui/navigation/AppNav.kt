package com.example.ui.navigation

import android.app.Activity
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.MainActivity
import com.example.di.AppContainer
import com.example.domain.RateChangeDetector
import com.example.domain.model.OperationType
import com.example.ui.components.FloatingNavItem
import com.example.ui.components.FloatingPillNavBar
import com.example.ui.components.GuidedTourOverlay
import com.example.ui.screens.ChangeCalculatorScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MarketRatesScreen
import com.example.ui.screens.OcrScannerScreen
import com.example.ui.screens.PrivacyPolicyScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShoppingListScreen
import com.example.ui.theme.CalculadoraVenezuelaTheme
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.CalculatorViewModel
import com.example.ui.viewmodel.ChangeViewModel
import com.example.ui.viewmodel.HistoryViewModel
import com.example.ui.viewmodel.MarketViewModel
import com.example.ui.viewmodel.OcrViewModel
import com.example.ui.viewmodel.SettingsViewModel
import com.example.ui.viewmodel.ShoppingViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable data object HomeRoute
@Serializable data object MarketRoute
@Serializable data object HistoryRoute
@Serializable data object SettingsRoute
@Serializable data object OcrRoute
@Serializable data object ChangeRoute
@Serializable data object ShoppingRoute
@Serializable data object PrivacyRoute

private data class TopLevelDestination(
    val route: Any,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val topLevelDestinations = listOf(
    TopLevelDestination(HomeRoute, "Inicio", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    TopLevelDestination(
        MarketRoute,
        "Tasas",
        Icons.AutoMirrored.Filled.ShowChart,
        Icons.AutoMirrored.Outlined.ShowChart,
        "nav_market"
    ),
    TopLevelDestination(HistoryRoute, "Historial", Icons.Filled.History, Icons.Outlined.History, "nav_history"),
    TopLevelDestination(SettingsRoute, "Ajustes", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
)

@Composable
fun CalculadoraVenezuelaRoot(
    container: AppContainer,
    pendingShortcutAction: String?,
    onShortcutHandled: () -> Unit,
    pendingMarketAssetId: String? = null,
    onMarketAssetHandled: () -> Unit = {}
) {
    val calculatorViewModel: CalculatorViewModel = viewModel(
        factory = CalculatorViewModel.Factory(
            ratesRepository = container.ratesRepository,
            historyRepository = container.historyRepository,
            preferencesRepository = container.preferencesRepository
        )
    )
    val marketViewModel: MarketViewModel = viewModel(
        factory = MarketViewModel.Factory(
            ratesRepository = container.ratesRepository,
            preferencesRepository = container.preferencesRepository
        )
    )
    val historyViewModel: HistoryViewModel = viewModel(
        factory = HistoryViewModel.Factory(
            historyRepository = container.historyRepository,
            preferencesRepository = container.preferencesRepository
        )
    )
    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.Factory(container)
    )

    val calcState by calculatorViewModel.uiState.collectAsStateWithLifecycle()
    val prefs = calcState.preferences
    val loadedPrefs by container.preferencesRepository.preferencesFlow.collectAsStateWithLifecycle(initialValue = null)
    val rootScope = rememberCoroutineScope()

    var showGuidedTour by remember { mutableStateOf(false) }
    var checkedInitialTour by remember { mutableStateOf(false) }

    LaunchedEffect(loadedPrefs) {
        val current = loadedPrefs
        if (current != null && !checkedInitialTour) {
            checkedInitialTour = true
            if (!current.hasCompletedOnboarding) {
                showGuidedTour = true
            }
        }
    }

    CalculadoraVenezuelaTheme(
        themeMode = prefs.themeMode,
        textSizePreference = prefs.textSizePreference
    ) {
        val navController = rememberNavController()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = navBackStackEntry?.destination
        val snackbarHostState = remember { SnackbarHostState() }
        var navDirection by remember { mutableIntStateOf(1) }
        var lastTabIndex by remember { mutableIntStateOf(0) }

        val isDarkTheme = when (prefs.themeMode) {
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
        }

        val view = LocalView.current
        if (!view.isInEditMode) {
            SideEffect {
                val window = (view.context as? Activity)?.window
                if (window != null) {
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = !isDarkTheme
                    controller.isAppearanceLightNavigationBars = !isDarkTheme
                }
            }
        }

        LaunchedEffect(calcState.snackbarMessage) {
            val msg = calcState.snackbarMessage
            if (msg != null) {
                snackbarHostState.showSnackbar(msg)
                calculatorViewModel.clearSnackbar()
            }
        }

        LaunchedEffect(pendingShortcutAction) {
            when (pendingShortcutAction) {
                MainActivity.SHORTCUT_SCAN -> {
                    navController.navigate(OcrRoute) { launchSingleTop = true }
                    onShortcutHandled()
                }
                MainActivity.SHORTCUT_CHANGE -> {
                    navController.navigate(ChangeRoute) { launchSingleTop = true }
                    onShortcutHandled()
                }
                MainActivity.SHORTCUT_USD_BS -> {
                    calculatorViewModel.loadUsdToVesPreset()
                    navController.navigate(HomeRoute) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                    }
                    onShortcutHandled()
                }
                MainActivity.SHORTCUT_LAST_OP -> {
                    calculatorViewModel.loadLatestOperation()
                    navController.navigate(HomeRoute) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                    }
                    onShortcutHandled()
                }
            }
        }

        LaunchedEffect(pendingMarketAssetId) {
            val assetId = pendingMarketAssetId
            if (!assetId.isNullOrBlank()) {
                RateChangeDetector.parseAsset(assetId)?.let { asset ->
                    marketViewModel.selectAsset(asset)
                }
                navController.navigate(MarketRoute) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
                onMarketAssetHandled()
            }
        }

        val isTopLevel = currentDestination?.let { dest ->
            dest.hasRoute(HomeRoute::class) ||
                dest.hasRoute(MarketRoute::class) ||
                dest.hasRoute(HistoryRoute::class) ||
                dest.hasRoute(SettingsRoute::class)
        } ?: true

        fun tabIndexForRoute(route: Any): Int = when (route) {
            HomeRoute -> 0
            MarketRoute -> 1
            HistoryRoute -> 2
            SettingsRoute -> 3
            else -> lastTabIndex
        }

        fun navigateTopLevel(route: Any) {
            val targetIdx = tabIndexForRoute(route)
            navDirection = if (targetIdx >= lastTabIndex) 1 else -1
            lastTabIndex = targetIdx
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 600.dp && isTopLevel

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (isTopLevel && !useNavigationRail) {
                        FloatingPillNavBar(
                            items = topLevelDestinations.map { dest ->
                                val selected = currentDestination?.hasRoute(dest.route::class) == true
                                FloatingNavItem(
                                    label = dest.label,
                                    selectedIcon = dest.selectedIcon,
                                    unselectedIcon = dest.unselectedIcon,
                                    testTag = dest.testTag,
                                    isSelected = selected,
                                    onClick = { navigateTopLevel(dest.route) }
                                )
                            }
                        )
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavigationRail) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            topLevelDestinations.forEach { dest ->
                                val selected = currentDestination?.hasRoute(dest.route::class) == true
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }

                    val currentTabIndex = topLevelDestinations.indexOfFirst { dest ->
                        currentDestination?.hasRoute(dest.route::class) == true
                    }.coerceAtLeast(0)

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .pointerInput(isTopLevel, showGuidedTour, currentTabIndex) {
                                if (!isTopLevel || showGuidedTour) return@pointerInput
                                var totalDrag = 0f
                                detectHorizontalDragGestures(
                                    onDragStart = { totalDrag = 0f },
                                    onHorizontalDrag = { _, dragAmount -> totalDrag += dragAmount },
                                    onDragEnd = {
                                        if (totalDrag < -140f && currentTabIndex < topLevelDestinations.lastIndex) {
                                            navigateTopLevel(topLevelDestinations[currentTabIndex + 1].route)
                                        } else if (totalDrag > 140f && currentTabIndex > 0) {
                                            navigateTopLevel(topLevelDestinations[currentTabIndex - 1].route)
                                        }
                                        totalDrag = 0f
                                    }
                                )
                            }
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = HomeRoute,
                            enterTransition = {
                                val dir = navDirection
                                slideInHorizontally(
                                    animationSpec = tween(320, easing = FastOutSlowInEasing)
                                ) { w -> if (dir >= 0) w / 4 else -w / 4 } +
                                    scaleIn(
                                        initialScale = 0.96f,
                                        animationSpec = tween(320, easing = FastOutSlowInEasing)
                                    ) +
                                    fadeIn(animationSpec = tween(240))
                            },
                            exitTransition = {
                                val dir = navDirection
                                slideOutHorizontally(
                                    animationSpec = tween(260, easing = FastOutSlowInEasing)
                                ) { w -> if (dir >= 0) -w / 6 else w / 6 } +
                                    scaleOut(
                                        targetScale = 0.97f,
                                        animationSpec = tween(240)
                                    ) +
                                    fadeOut(animationSpec = tween(180))
                            },
                            popEnterTransition = {
                                slideInHorizontally(
                                    animationSpec = tween(300, easing = FastOutSlowInEasing)
                                ) { w -> -w / 4 } +
                                    scaleIn(initialScale = 0.96f, animationSpec = tween(300)) +
                                    fadeIn(animationSpec = tween(220))
                            },
                            popExitTransition = {
                                slideOutHorizontally(
                                    animationSpec = tween(250, easing = FastOutSlowInEasing)
                                ) { w -> w / 3 } +
                                    fadeOut(animationSpec = tween(180))
                            },
                            modifier = Modifier.fillMaxSize()
                        ) {
                        composable<HomeRoute> {
                            HomeScreen(
                                state = calcState,
                                onDigit = calculatorViewModel::onDigitPressed,
                                onDecimal = calculatorViewModel::onDecimalPressed,
                                onBackspace = calculatorViewModel::onBackspacePressed,
                                onClear = calculatorViewModel::onClearPressed,
                                onQuickAmount = calculatorViewModel::onQuickAmountSelected,
                                onFromCurrencyChange = calculatorViewModel::onFromCurrencyChanged,
                                onToCurrencyChange = calculatorViewModel::onToCurrencyChanged,
                                onQuickReferenceSelect = calculatorViewModel::onQuickReferenceSelected,
                                onSwapCurrencies = calculatorViewModel::onSwapCurrencies,
                                onRefreshRate = calculatorViewModel::refreshRates,
                                onSaveManualRate = calculatorViewModel::saveQuickManualRate,
                                onSaveOperation = calculatorViewModel::saveCurrentConversion,
                                onBuildShareText = calculatorViewModel::buildShareText,
                                onOpenOcr = {
                                    navDirection = 1
                                    navController.navigate(OcrRoute)
                                },
                                onOpenChangeCalculator = {
                                    navDirection = 1
                                    navController.navigate(ChangeRoute)
                                },
                                onOpenShoppingList = {
                                    navDirection = 1
                                    navController.navigate(ShoppingRoute)
                                },
                                onOpenMarketCharts = { asset ->
                                    if (asset != null) marketViewModel.selectAsset(asset)
                                    navigateTopLevel(MarketRoute)
                                },
                                onOpenSettings = { navigateTopLevel(SettingsRoute) },
                                onOpenHistory = { navigateTopLevel(HistoryRoute) },
                                onRepeatOperation = { op ->
                                    if (op.type == OperationType.CHANGE_CALC) {
                                        navController.navigate(ChangeRoute)
                                    } else {
                                        calculatorViewModel.loadPreset(
                                            op.sourceAmount,
                                            op.sourceCurrency,
                                            op.targetCurrency
                                        )
                                    }
                                }
                            )
                        }

                        composable<MarketRoute> {
                            val marketState by marketViewModel.uiState.collectAsStateWithLifecycle()
                            MarketRatesScreen(
                                state = marketState,
                                onSelectAsset = marketViewModel::selectAsset,
                                onSelectPeriod = marketViewModel::selectPeriod,
                                onRefresh = marketViewModel::refreshAll,
                                onTogglePriceAlerts = settingsViewModel::setPriceAlertsEnabled,
                                onBuildShareText = marketViewModel::buildMarketShareText,
                                onConvertWithAsset = { from, to ->
                                    calculatorViewModel.loadPair(from, to)
                                    navigateTopLevel(HomeRoute)
                                }
                            )
                        }

                        composable<HistoryRoute> {
                            val historyState by historyViewModel.uiState.collectAsStateWithLifecycle()
                            HistoryScreen(
                                state = historyState,
                                onSelectFilter = historyViewModel::setFilter,
                                onSelectDatePreset = historyViewModel::selectDatePreset,
                                onSetCustomDateRange = historyViewModel::setCustomDateRange,
                                onResetFilters = historyViewModel::resetFilters,
                                onRepeat = { op ->
                                    if (op.type == OperationType.CHANGE_CALC) {
                                        navController.navigate(ChangeRoute)
                                    } else {
                                        calculatorViewModel.loadPreset(
                                            op.sourceAmount,
                                            op.sourceCurrency,
                                            op.targetCurrency
                                        )
                                        navigateTopLevel(HomeRoute)
                                    }
                                },
                                onShare = historyViewModel::buildShareText,
                                onDelete = historyViewModel::deleteOperation,
                                onClearAll = historyViewModel::clearAll
                            )
                        }

                        composable<SettingsRoute> {
                            val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
                            SettingsScreen(
                                state = settingsState,
                                onMoveFavoriteUp = settingsViewModel::moveFavoriteUp,
                                onMoveFavoriteDown = settingsViewModel::moveFavoriteDown,
                                onSetDefaultFrom = settingsViewModel::setDefaultFrom,
                                onSetDefaultTo = settingsViewModel::setDefaultTo,
                                onSetRateMode = settingsViewModel::setRateMode,
                                onSaveManualRate = settingsViewModel::saveManualRate,
                                onSaveCloudflareUrl = settingsViewModel::saveCloudflareUrl,
                                onRefreshRates = settingsViewModel::refreshRatesNow,
                                onSetNumberFormat = settingsViewModel::setNumberFormatStyle,
                                onSetDecimals = settingsViewModel::setDecimalPlaces,
                                onSetThemeMode = settingsViewModel::setThemeMode,
                                onSetTextSize = settingsViewModel::setTextSize,
                                onSetVibrateOnScan = settingsViewModel::setVibrateOnScan,
                                onSetPriceAlertsEnabled = settingsViewModel::setPriceAlertsEnabled,
                                onSetAlertAssetEnabled = settingsViewModel::setAlertAssetEnabled,
                                onSetPushAlertsEnabled = settingsViewModel::setPushAlertsEnabled,
                                onSetAlertIntervalMinutes = settingsViewModel::setAlertCheckIntervalMinutes,
                                onSendTestNotification = settingsViewModel::sendTestNotification,
                                onReplayGuidedTour = {
                                    navigateTopLevel(HomeRoute)
                                    showGuidedTour = true
                                },
                                onOpenPrivacyPolicy = {
                                    navDirection = 1
                                    navController.navigate(PrivacyRoute)
                                },
                                onClearAllData = settingsViewModel::clearAllLocalData,
                                onClearSnackbar = settingsViewModel::clearSnackbar
                            )
                        }

                        composable<OcrRoute>(
                            enterTransition = { slideInHorizontally(tween(260)) { it / 3 } + fadeIn(tween(220)) },
                            exitTransition = { slideOutHorizontally(tween(220)) { it / 3 } + fadeOut(tween(180)) }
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
                                onBack = {
                                    navDirection = -1
                                    navController.popBackStack()
                                },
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
                                        navDirection = -1
                                        navController.popBackStack()
                                    }
                                },
                                onConsumeScanEvent = ocrViewModel::consumeScanEvent
                            )
                        }

                        composable<ChangeRoute>(
                            enterTransition = { slideInHorizontally(tween(260)) { it / 3 } + fadeIn(tween(220)) },
                            exitTransition = { slideOutHorizontally(tween(220)) { it / 3 } + fadeOut(tween(180)) }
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
                                onBack = {
                                    navDirection = -1
                                    navController.popBackStack()
                                },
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
                            enterTransition = { slideInHorizontally(tween(260)) { it / 3 } + fadeIn(tween(220)) },
                            exitTransition = { slideOutHorizontally(tween(220)) { it / 3 } + fadeOut(tween(180)) }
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
                                onBack = {
                                    navDirection = -1
                                    navController.popBackStack()
                                },
                                onSelectList = shoppingViewModel::selectList,
                                onCreateList = shoppingViewModel::createList,
                                onUpdateBudget = shoppingViewModel::updateActiveBudget,
                                onSaveItem = shoppingViewModel::saveItem,
                                onTogglePurchased = shoppingViewModel::togglePurchased,
                                onDeleteItem = shoppingViewModel::deleteItem,
                                onBuildShareText = shoppingViewModel::buildShareText,
                                onClearSnackbar = shoppingViewModel::clearSnackbar
                            )
                        }

                        composable<PrivacyRoute>(
                            enterTransition = { slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { it / 3 } + fadeIn(tween(220)) },
                            exitTransition = { slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { it / 3 } + fadeOut(tween(180)) }
                        ) {
                            PrivacyPolicyScreen(onBack = {
                                navDirection = -1
                                navController.popBackStack()
                            })
                        }
                    }
                    }
                }
            }
            }

            // Interactive 5-step spotlight Guided Tour (Recorrido guiado)
            androidx.compose.animation.AnimatedVisibility(
                visible = showGuidedTour,
                enter = fadeIn(tween(260)),
                exit = fadeOut(tween(220))
            ) {
                GuidedTourOverlay(
                    onFinish = {
                        showGuidedTour = false
                        rootScope.launch {
                            container.preferencesRepository.setOnboardingCompleted(true)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
