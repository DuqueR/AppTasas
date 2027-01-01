package com.example.ui.navigation

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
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
import com.example.ui.components.AppElevatedSnackbarHost
import com.example.ui.components.FloatingNavItem
import com.example.ui.components.FloatingPillNavBar
import com.example.ui.components.GuidedTourOverlay
import com.example.ui.components.KambioEntrySplashOverlay
import com.example.ui.components.KambioExitTransitionOverlay
import com.example.ui.components.LocalTourTargetRegistry
import com.example.ui.components.TourTargetRegistry
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MarketRatesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ToolsHubScreen
import com.example.ui.theme.KambioTheme
import com.example.ui.theme.LocalKambioAdaptive
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.computeKambioAdaptiveSpec
import com.example.ui.viewmodel.CalculatorViewModel
import com.example.ui.viewmodel.HistoryViewModel
import com.example.ui.viewmodel.MarketViewModel
import com.example.ui.viewmodel.SettingsViewModel
import kotlinx.coroutines.launch

@Composable
fun KambioRoot(
    container: AppContainer,
    pendingShortcutAction: String?,
    onShortcutHandled: () -> Unit,
    pendingMarketAssetId: String? = null,
    onMarketAssetHandled: () -> Unit = {},
    onExitApp: () -> Unit = {}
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
    val allTargetAlerts by container.targetPriceAlertRepository.observeAlerts()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val activeTargetAlertsCount = remember(allTargetAlerts) { allTargetAlerts.count { it.isActive } }
    val rootScope = rememberCoroutineScope()
    val tourTargetRegistry = remember { TourTargetRegistry() }

    var showGuidedTour by remember { mutableStateOf(false) }
    var checkedInitialTour by remember { mutableStateOf(false) }
    var showEntrySplash by rememberSaveable { mutableStateOf(true) }
    var isExitingApp by remember { mutableStateOf(false) }

    LaunchedEffect(loadedPrefs) {
        val current = loadedPrefs
        if (current != null && !checkedInitialTour) {
            checkedInitialTour = true
            if (!current.hasCompletedOnboarding) {
                showGuidedTour = true
            }
        }
    }

    KambioTheme(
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
        val isDarkSystemBars = isDarkTheme || showEntrySplash || isExitingApp

        val view = LocalView.current
        if (!view.isInEditMode) {
            SideEffect {
                val window = (view.context as? Activity)?.window
                if (window != null) {
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = !isDarkSystemBars
                    controller.isAppearanceLightNavigationBars = !isDarkSystemBars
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
                dest.hasRoute(ToolsRoute::class) ||
                dest.hasRoute(HistoryRoute::class) ||
                dest.hasRoute(SettingsRoute::class)
        } ?: true

        fun tabIndexForRoute(route: Any): Int = when (route) {
            HomeRoute -> 0
            MarketRoute -> 1
            ToolsRoute -> 2
            HistoryRoute -> 3
            SettingsRoute -> 4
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

        fun openSecondary(route: Any) {
            navDirection = 1
            navController.navigate(route)
        }

        fun popSecondary() {
            navDirection = -1
            navController.popBackStack()
        }

        val isAtHomeRoot = currentDestination?.hasRoute(HomeRoute::class) == true
        BackHandler(enabled = isAtHomeRoot && !showEntrySplash && !showGuidedTour && !isExitingApp) {
            isExitingApp = true
        }

        val rootContentScale by animateFloatAsState(
            targetValue = when {
                isExitingApp -> 0.95f
                showEntrySplash -> 0.97f
                else -> 1f
            },
            animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
            label = "app_root_scale"
        )

        CompositionLocalProvider(LocalTourTargetRegistry provides tourTargetRegistry) {
            Box(modifier = Modifier.fillMaxSize()) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = rootContentScale
                            scaleY = rootContentScale
                        }
                ) {
                    val adaptiveSpec = remember(maxWidth, maxHeight) {
                        computeKambioAdaptiveSpec(width = maxWidth, height = maxHeight)
                    }
                    val useNavigationRail = !adaptiveSpec.isCompact && isTopLevel

                    CompositionLocalProvider(LocalKambioAdaptive provides adaptiveSpec) {
                        Scaffold(
                            snackbarHost = { AppElevatedSnackbarHost(snackbarHostState) },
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
                                                badgeCount = if (dest.route == ToolsRoute) activeTargetAlertsCount else 0,
                                                tourTargetId = dest.tourTargetId,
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
                                    KambioNavigationRail(
                                        currentDestination = currentDestination,
                                        isDarkTheme = isDarkTheme,
                                        activeTargetAlertsCount = activeTargetAlertsCount,
                                        onNavigateTopLevel = ::navigateTopLevel
                                    )
                                }

                                val currentTabIndex = topLevelDestinations.indexOfFirst { dest ->
                                    currentDestination?.hasRoute(dest.route::class) == true
                                }.coerceAtLeast(0)
                                val isOnMarketChart = currentDestination?.hasRoute(MarketRoute::class) == true

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize()
                                        .pointerInput(isTopLevel, isOnMarketChart, showGuidedTour, currentTabIndex) {
                                            if (!isTopLevel || isOnMarketChart || showGuidedTour) return@pointerInput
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
                                    val fluidEasing = remember { CubicBezierEasing(0.20f, 0.0f, 0.0f, 1.0f) }
                                    val secondaryEnter = slideInHorizontally(tween(420, easing = fluidEasing)) { it / 7 } +
                                        fadeIn(tween(340, easing = fluidEasing))
                                    val secondaryExit = slideOutHorizontally(tween(360, easing = fluidEasing)) { it / 7 } +
                                        fadeOut(tween(300, easing = FastOutSlowInEasing))

                                    NavHost(
                                        navController = navController,
                                        startDestination = HomeRoute,
                                        enterTransition = {
                                            val dir = navDirection
                                            slideInHorizontally(
                                                animationSpec = tween(420, easing = fluidEasing)
                                            ) { w -> if (dir >= 0) w / 9 else -w / 9 } +
                                                fadeIn(animationSpec = tween(340, easing = fluidEasing))
                                        },
                                        exitTransition = {
                                            val dir = navDirection
                                            slideOutHorizontally(
                                                animationSpec = tween(380, easing = fluidEasing)
                                            ) { w -> if (dir >= 0) -w / 10 else w / 10 } +
                                                fadeOut(animationSpec = tween(320, easing = FastOutSlowInEasing))
                                        },
                                        popEnterTransition = {
                                            slideInHorizontally(
                                                animationSpec = tween(400, easing = fluidEasing)
                                            ) { w -> -w / 9 } +
                                                fadeIn(animationSpec = tween(340, easing = fluidEasing))
                                        },
                                        popExitTransition = {
                                            slideOutHorizontally(
                                                animationSpec = tween(360, easing = fluidEasing)
                                            ) { w -> w / 7 } +
                                                fadeOut(animationSpec = tween(300, easing = FastOutSlowInEasing))
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        composable<HomeRoute> {
                                            HomeScreen(
                                                state = calcState,
                                                onDigit = calculatorViewModel::onDigitPressed,
                                                onDecimal = calculatorViewModel::onDecimalPressed,
                                                onOperator = calculatorViewModel::onOperatorPressed,
                                                onEquals = calculatorViewModel::onEqualsPressed,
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
                                                onNotifyCopiedPagoMovil = calculatorViewModel::notifyCopiedPagoMovil,
                                                onBuildShareText = calculatorViewModel::buildShareText,
                                                onOpenOcr = { openSecondary(OcrRoute) },
                                                onOpenChangeCalculator = { openSecondary(ChangeRoute) },
                                                onOpenShoppingList = { openSecondary(ShoppingRoute) },
                                                onOpenMixedPayment = { openSecondary(MixedPaymentRoute) },
                                                onOpenBillSplitter = { openSecondary(BillSplitterRoute) },
                                                onOpenTargetAlerts = { openSecondary(TargetAlertsRoute) },
                                                activeTargetAlertsCount = activeTargetAlertsCount,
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
                                                activeTargetAlertsCount = activeTargetAlertsCount,
                                                onSelectAsset = marketViewModel::selectAsset,
                                                onSelectPeriod = marketViewModel::selectPeriod,
                                                onRefresh = marketViewModel::refreshAll,
                                                onTogglePriceAlerts = settingsViewModel::setPriceAlertsEnabled,
                                                onOpenTargetAlerts = { openSecondary(TargetAlertsRoute) },
                                                onBuildShareText = marketViewModel::buildMarketShareText,
                                                onConvertWithAsset = { from, to ->
                                                    calculatorViewModel.loadPair(from, to)
                                                    navigateTopLevel(HomeRoute)
                                                }
                                            )
                                        }

                                        composable<ToolsRoute> {
                                            ToolsHubScreen(
                                                rates = calcState.rates,
                                                numberFormatStyle = calcState.preferences.numberFormatStyle,
                                                activeTargetAlertsCount = activeTargetAlertsCount,
                                                onOpenMixedPayment = { openSecondary(MixedPaymentRoute) },
                                                onOpenBillSplitter = { openSecondary(BillSplitterRoute) },
                                                onOpenTargetAlerts = { openSecondary(TargetAlertsRoute) },
                                                onOpenChangeCalculator = { openSecondary(ChangeRoute) },
                                                onOpenOcrScanner = { openSecondary(OcrRoute) },
                                                onOpenShoppingList = { openSecondary(ShoppingRoute) }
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
                                                onRefreshRates = settingsViewModel::refreshRatesNow,
                                                onSetNumberFormat = settingsViewModel::setNumberFormatStyle,
                                                onSetDecimals = settingsViewModel::setDecimalPlaces,
                                                onSetThemeMode = settingsViewModel::setThemeMode,
                                                onSetWidgetThemeMode = settingsViewModel::setWidgetThemeMode,
                                                onPinWidget = { hostContext, type ->
                                                    settingsViewModel.requestPinWidget(hostContext, type)
                                                },
                                                onSetTextSize = settingsViewModel::setTextSize,
                                                onSetVibrateOnScan = settingsViewModel::setVibrateOnScan,
                                                onSetPriceAlertsEnabled = settingsViewModel::setPriceAlertsEnabled,
                                                onSetAlertAssetEnabled = settingsViewModel::setAlertAssetEnabled,
                                                onSetAlertIntervalMinutes = settingsViewModel::setAlertCheckIntervalMinutes,
                                                activeTargetAlertsCount = activeTargetAlertsCount,
                                                onOpenTargetAlerts = { openSecondary(TargetAlertsRoute) },
                                                onReplayGuidedTour = {
                                                    navigateTopLevel(HomeRoute)
                                                    showGuidedTour = true
                                                },
                                                onOpenPrivacyPolicy = { openSecondary(PrivacyRoute) },
                                                onClearAllData = settingsViewModel::clearAllLocalData,
                                                onClearSnackbar = settingsViewModel::clearSnackbar
                                            )
                                        }

                                        kambioSecondaryDestinations(
                                            container = container,
                                            calculatorViewModel = calculatorViewModel,
                                            secondaryEnter = secondaryEnter,
                                            secondaryExit = secondaryExit,
                                            onPopBack = ::popSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = showGuidedTour && !showEntrySplash && !isExitingApp,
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

                if (showEntrySplash) {
                    KambioEntrySplashOverlay(
                        onFinished = { showEntrySplash = false },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (isExitingApp) {
                    KambioExitTransitionOverlay(
                        onExitComplete = { onExitApp() },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}
