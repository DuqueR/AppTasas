package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.domain.MoneyFormatter
import com.example.domain.model.Currency
import com.example.domain.model.MarketRateAsset
import com.example.domain.model.NumberFormatStyle
import com.example.domain.model.RateMode
import com.example.service.RateNotificationManager
import com.example.ui.components.AppElevatedDialog
import com.example.ui.components.AppElevatedSnackbarHost
import com.example.ui.components.KambioAnimatedValue
import com.example.ui.components.KambioEditorialEntrance
import com.example.ui.components.KambioRefreshButton
import com.example.ui.components.KambioSegmentedSwitch
import com.example.ui.components.LiquidDropletToggle
import com.example.ui.components.SegmentedSwitchOption
import com.example.ui.theme.AdaptiveTealAccentDark
import com.example.ui.theme.ApricotAccent
import com.example.ui.theme.ApricotBright
import com.example.ui.theme.ApricotDeep
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.KambioRadius
import com.example.ui.theme.KambioSpacing
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalKambioAdaptive
import com.example.ui.theme.PetrolDeep
import com.example.ui.theme.TextSizePreference
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.SettingsUiState
import com.example.widget.KambioWidgetType
import com.example.widget.WidgetSyncCoordinator
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onMoveFavoriteUp: (Currency) -> Unit,
    onMoveFavoriteDown: (Currency) -> Unit,
    onSetDefaultFrom: (Currency) -> Unit,
    onSetDefaultTo: (Currency) -> Unit,
    onSetRateMode: (RateMode) -> Unit,
    onSaveManualRate: (String, String) -> Boolean,
    onRefreshRates: () -> Unit,
    onSetNumberFormat: (NumberFormatStyle) -> Unit,
    onSetDecimals: (Int) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetWidgetThemeMode: (ThemeMode) -> Unit = {},
    onPinWidget: (Context, KambioWidgetType) -> Unit = { _, _ -> },
    onSetTextSize: (TextSizePreference) -> Unit,
    onSetVibrateOnScan: (Boolean) -> Unit,
    onSetPriceAlertsEnabled: (Boolean) -> Unit,
    onSetAlertAssetEnabled: (MarketRateAsset, Boolean) -> Unit = { _, _ -> },
    onSetAlertIntervalMinutes: (Int) -> Unit = {},
    activeTargetAlertsCount: Int = 0,
    onOpenTargetAlerts: () -> Unit = {},
    onReplayGuidedTour: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onClearAllData: () -> Unit,
    onClearSnackbar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isDark = LocalIsDarkTheme.current
    val snackbarHostState = remember { SnackbarHostState() }
    val prefs = state.preferences
    val style = prefs.numberFormatStyle

    var notifPermissionDenied by remember { mutableStateOf(false) }
    var isBatteryUnrestricted by remember {
        mutableStateOf(RateNotificationManager.isIgnoringBatteryOptimizations(context))
    }
    var widgetCounts by remember {
        mutableStateOf(WidgetSyncCoordinator.activeWidgetCounts(context))
    }
    var showManualRatesDialog by remember { mutableStateOf(false) }
    var showCurrenciesDialog by remember { mutableStateOf(false) }
    var showAppearanceDialog by remember { mutableStateOf(false) }
    var showFormatDialog by remember { mutableStateOf(false) }
    var showClearDataDialog by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isBatteryUnrestricted = RateNotificationManager.isIgnoringBatteryOptimizations(context)
                widgetCounts = WidgetSyncCoordinator.activeWidgetCounts(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            notifPermissionDenied = false
            onSetPriceAlertsEnabled(true)
        } else {
            notifPermissionDenied = true
            onSetPriceAlertsEnabled(false)
        }
    }

    fun handleTogglePriceAlerts(enable: Boolean) {
        if (!enable) {
            notifPermissionDenied = false
            onSetPriceAlertsEnabled(false)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !RateNotificationManager.hasNotificationPermission(context)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            notifPermissionDenied = false
            onSetPriceAlertsEnabled(true)
        }
    }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            onClearSnackbar()
        }
    }

    val accentTint = if (isDark) AdaptiveTealAccentDark else PetrolDeep
    val warmTint = if (isDark) ApricotBright else ApricotDeep
    val adaptive = LocalKambioAdaptive.current

    val ratesAndCurrenciesCard: @Composable () -> Unit = {
        SettingsGroupCard(title = "Tasas y monedas") {
            KambioSegmentedSwitch(
                options = RateMode.entries.map { mode ->
                    SegmentedSwitchOption(
                        value = mode,
                        label = if (mode == RateMode.AUTOMATIC) "Automática" else "Manual",
                        testTag = "settings_rate_mode_${mode.name.lowercase()}"
                    )
                },
                selectedValue = prefs.rateMode,
                onSelect = { mode ->
                    onSetRateMode(mode)
                    if (mode == RateMode.MANUAL && prefs.manualUsdToVes <= BigDecimal.ZERO) {
                        showManualRatesDialog = true
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            Surface(
                shape = KambioRadius.SubCardShape,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.45f else 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(
                        start = KambioSpacing.Medium,
                        end = KambioSpacing.Micro,
                        top = KambioSpacing.Small,
                        bottom = KambioSpacing.Small
                    )
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(KambioSpacing.Micro),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (prefs.rateMode == RateMode.MANUAL) "Tasa manual activa" else "Tasas activas",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        KambioAnimatedValue(
                            targetValue = "BCV ${MoneyFormatter.formatNumber(state.activeRates.usdToVes, style, prefs.decimalPlaces)} Bs · USDT ${MoneyFormatter.formatNumber(state.activeRates.usdtToVes, style, prefs.decimalPlaces)} Bs"
                        ) { ratesLine ->
                            Text(
                                text = ratesLine,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    KambioRefreshButton(
                        isRefreshing = state.isRefreshing,
                        onClick = onRefreshRates,
                        contentDescription = "Actualizar tasas ahora",
                        idleTint = accentTint,
                        iconSize = 20.dp,
                        testTag = "settings_refresh_rate_button"
                    )
                }
            }

            AnimatedVisibility(
                visible = prefs.rateMode == RateMode.MANUAL,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                val manualSubtitle = if (prefs.manualUsdToVes > BigDecimal.ZERO) {
                    val bcvStr = MoneyFormatter.formatNumber(prefs.manualUsdToVes, style, prefs.decimalPlaces)
                    val usdtStr = if (prefs.manualUsdtToVes > BigDecimal.ZERO) {
                        " · USDT ${MoneyFormatter.formatNumber(prefs.manualUsdtToVes, style, prefs.decimalPlaces)} Bs"
                    } else {
                        ""
                    }
                    "BCV $bcvStr Bs$usdtStr"
                } else {
                    "Toca para ingresar tu tasa personalizada"
                }
                SettingsActionRow(
                    icon = Icons.Default.Edit,
                    iconTint = warmTint,
                    title = "Editar tasas manuales",
                    subtitle = manualSubtitle,
                    highlighted = true,
                    testTag = "settings_edit_manual_rates_row",
                    onClick = { showManualRatesDialog = true }
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            SettingsActionRow(
                icon = Icons.Default.CurrencyExchange,
                iconTint = accentTint,
                title = "Monedas favoritas",
                subtitle = "Inicio: ${prefs.defaultFromCurrency.shortLabel} → ${prefs.defaultToCurrency.shortLabel} · ${prefs.favoriteCurrencies.size} monedas",
                testTag = "settings_currencies_row",
                onClick = { showCurrenciesDialog = true }
            )
        }
    }

    val notificationsCard: @Composable () -> Unit = {
        SettingsNotificationsSectionCard(
            prefs = prefs,
            notifPermissionDenied = notifPermissionDenied,
            isBatteryUnrestricted = isBatteryUnrestricted,
            activeTargetAlertsCount = activeTargetAlertsCount,
            warmTint = warmTint,
            onTogglePriceAlerts = ::handleTogglePriceAlerts,
            onSetAlertAssetEnabled = onSetAlertAssetEnabled,
            onSetAlertIntervalMinutes = onSetAlertIntervalMinutes,
            onOpenBatterySettings = { RateNotificationManager.openAppBatterySettings(context) },
            onOpenTargetAlerts = onOpenTargetAlerts
        )
    }

    val widgetsCard: @Composable () -> Unit = {
        SettingsWidgetsSectionCard(
            widgetThemeMode = prefs.widgetThemeMode,
            activeBoardCount = widgetCounts.first,
            activeQuickCount = widgetCounts.second,
            onSelectWidgetThemeMode = onSetWidgetThemeMode,
            onPinWidget = { type -> onPinWidget(context, type) }
        )
    }

    val customizationCard: @Composable () -> Unit = {
        val themeLabel = when (prefs.themeMode) {
            ThemeMode.LIGHT -> "Claro"
            ThemeMode.DARK -> "Oscuro"
            ThemeMode.SYSTEM -> "Sistema"
        }
        val formatPreview = MoneyFormatter.formatNumber(
            BigDecimal("1234.56"),
            prefs.numberFormatStyle,
            prefs.decimalPlaces
        )

        SettingsGroupCard(title = "Personalización") {
            SettingsActionRow(
                icon = Icons.Default.Palette,
                iconTint = warmTint,
                title = "Apariencia y texto",
                subtitle = "Tema $themeLabel · Texto ${prefs.textSizePreference.label.lowercase()}",
                testTag = "settings_appearance_row",
                onClick = { showAppearanceDialog = true }
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

            SettingsActionRow(
                icon = Icons.Default.FormatListNumbered,
                iconTint = accentTint,
                title = "Formato de números",
                subtitle = "$formatPreview · ${prefs.decimalPlaces} decimales",
                testTag = "settings_format_row",
                onClick = { showFormatDialog = true }
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    SettingsIconBadge(
                        icon = Icons.Default.Vibration,
                        tint = accentTint
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Vibrar al escanear",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Confirmación táctil al leer un precio con la cámara",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                LiquidDropletToggle(
                    checked = prefs.vibrateOnScan,
                    onCheckedChange = onSetVibrateOnScan,
                    modifier = Modifier.testTag("settings_vibrate_switch")
                )
            }
        }
    }

    val privacyCard: @Composable () -> Unit = {
        SettingsGroupCard(title = "Kambio y privacidad") {
            SettingsActionRow(
                icon = Icons.Default.Share,
                iconTint = warmTint,
                title = "Compartir Kambio con amigos",
                subtitle = "Recomienda la app por WhatsApp o redes",
                highlighted = true,
                testTag = "settings_share_app_button",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    shareKambioApp(context)
                }
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

            SettingsActionRow(
                icon = Icons.Default.Explore,
                iconTint = accentTint,
                title = "Ver recorrido guiado",
                subtitle = "Guía rápida de 5 pasos por las funciones",
                testTag = "settings_guided_tour_button",
                onClick = onReplayGuidedTour
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

            SettingsActionRow(
                icon = Icons.Default.PrivacyTip,
                iconTint = accentTint,
                title = "Política de privacidad",
                subtitle = "Tus datos permanecen solo en tu teléfono",
                testTag = "settings_privacy_button",
                onClick = onOpenPrivacyPolicy
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

            SettingsActionRow(
                icon = Icons.Default.DeleteForever,
                iconTint = CoralAccent,
                title = "Borrar datos del dispositivo",
                subtitle = "Elimina historial, listas, alertas y ajustes",
                isDestructive = true,
                testTag = "settings_clear_local_data_button",
                onClick = { showClearDataDialog = true }
            )
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { AppElevatedSnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            TopAppBar(
                title = { Text("Ajustes", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = adaptive.maxSingleColumnWidth),
                contentPadding = PaddingValues(
                    start = adaptive.horizontalPadding,
                    end = adaptive.horizontalPadding,
                    top = KambioSpacing.ScreenTop,
                    bottom = KambioSpacing.BottomStandard
                ),
                verticalArrangement = Arrangement.spacedBy(KambioSpacing.SectionGap)
            ) {
                if (adaptive.isExpanded) {
                    item(key = "settings_bento_columns") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(adaptive.paneGap),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(KambioSpacing.SectionGap)
                            ) {
                                KambioEditorialEntrance(index = 0) { ratesAndCurrenciesCard() }
                                KambioEditorialEntrance(index = 1) { customizationCard() }
                                KambioEditorialEntrance(index = 2) { widgetsCard() }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(KambioSpacing.SectionGap)
                            ) {
                                KambioEditorialEntrance(index = 1) { notificationsCard() }
                                KambioEditorialEntrance(index = 2) { privacyCard() }
                            }
                        }
                    }
                } else {
                    item(key = "settings_rates") { KambioEditorialEntrance(index = 0) { ratesAndCurrenciesCard() } }
                    item(key = "settings_notifications") { KambioEditorialEntrance(index = 1) { notificationsCard() } }
                    item(key = "settings_customization") { KambioEditorialEntrance(index = 2) { customizationCard() } }
                    item(key = "settings_widgets") { KambioEditorialEntrance(index = 3) { widgetsCard() } }
                    item(key = "settings_privacy") { KambioEditorialEntrance(index = 4) { privacyCard() } }
                }

                item {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(KambioSpacing.Micro),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = KambioSpacing.Small)
                    ) {
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(color = MaterialTheme.colorScheme.onBackground)) {
                                    append("Kam")
                                }
                                withStyle(SpanStyle(color = warmTint)) {
                                    append("bio")
                                }
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Versión ${BuildConfig.VERSION_NAME} · 100 % privado en tu dispositivo",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showManualRatesDialog) {
        ManualRatesSettingsDialog(
            initialUsdToVes = prefs.manualUsdToVes,
            initialUsdtToVes = prefs.manualUsdtToVes,
            fallbackUsdToVes = state.activeRates.usdToVes,
            fallbackUsdtToVes = state.activeRates.usdtToVes,
            style = style,
            onDismiss = { showManualRatesDialog = false },
            onSave = onSaveManualRate
        )
    }

    if (showCurrenciesDialog) {
        FavoriteCurrenciesSettingsDialog(
            prefs = prefs,
            onSetDefaultFrom = onSetDefaultFrom,
            onSetDefaultTo = onSetDefaultTo,
            onMoveUp = onMoveFavoriteUp,
            onMoveDown = onMoveFavoriteDown,
            onDismiss = { showCurrenciesDialog = false }
        )
    }

    if (showAppearanceDialog) {
        AppearanceSettingsDialog(
            currentTheme = prefs.themeMode,
            currentTextSize = prefs.textSizePreference,
            onSelectTheme = onSetThemeMode,
            onSelectTextSize = onSetTextSize,
            onDismiss = { showAppearanceDialog = false }
        )
    }

    if (showFormatDialog) {
        NumberFormatSettingsDialog(
            currentStyle = prefs.numberFormatStyle,
            currentDecimals = prefs.decimalPlaces,
            onSelectStyle = onSetNumberFormat,
            onSelectDecimals = onSetDecimals,
            onDismiss = { showFormatDialog = false }
        )
    }

    if (showClearDataDialog) {
        AppElevatedDialog(
            title = "Borrar datos del dispositivo",
            subtitle = "Esta acción no se puede deshacer",
            headerIcon = Icons.Default.DeleteForever,
            headerAccent = CoralAccent,
            confirmText = "Borrar todo",
            isDestructiveConfirm = true,
            confirmTestTag = "settings_confirm_clear_data",
            onDismiss = { showClearDataDialog = false },
            onConfirm = {
                showClearDataDialog = false
                onClearAllData()
            }
        ) {
            Text(
                text = "Se eliminará el historial, todas tus listas de compra, alertas de precio, tasas guardadas y preferencias en este dispositivo.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
