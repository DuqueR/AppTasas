package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.MoneyFormatter
import com.example.domain.TargetAlertDirection
import com.example.domain.TargetPriceAlert
import com.example.domain.model.ExchangeRates
import com.example.domain.model.MarketRateAsset
import com.example.domain.model.NumberFormatStyle
import com.example.service.RateNotificationManager
import com.example.ui.components.AppElevatedDialog
import com.example.ui.components.AppElevatedSnackbarHost
import com.example.ui.components.KambioSegmentedSwitch
import com.example.ui.components.LiquidDropletToggle
import com.example.ui.components.MarketAssetCircleBadge
import com.example.ui.components.SegmentedSwitchOption
import com.example.ui.components.accentColor
import com.example.ui.theme.ApricotAccent
import com.example.ui.theme.ApricotBright
import com.example.ui.theme.ApricotDeep
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.KambioRadius
import com.example.ui.theme.KambioSpacing
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalKambioAdaptive
import com.example.ui.theme.ObsidianDarkSurface
import com.example.ui.theme.PeachCream
import com.example.ui.theme.PeachDarkTint
import com.example.ui.theme.PetrolDarker
import com.example.ui.theme.PetrolDeep
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.PureWhite
import com.example.ui.theme.WarmShadowColor
import com.example.ui.viewmodel.TargetAlertsUiState
import java.math.BigDecimal
import java.math.RoundingMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TargetAlertsScreen(
    state: TargetAlertsUiState,
    onBack: () -> Unit,
    onCreateAlert: (MarketRateAsset, TargetAlertDirection, String, String) -> Boolean,
    onToggleAlert: (TargetPriceAlert, Boolean) -> Unit,
    onDeleteAlert: (TargetPriceAlert) -> Unit,
    onClearSnackbar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isDark = LocalIsDarkTheme.current
    val snackbarHostState = remember { SnackbarHostState() }
    val style = state.preferences.numberFormatStyle

    var showCreateDialog by remember { mutableStateOf(false) }
    var alertPendingDelete by remember { mutableStateOf<TargetPriceAlert?>(null) }
    var hasNotificationPermission by remember {
        mutableStateOf(RateNotificationManager.hasNotificationPermission(context))
    }
    var isBatteryUnrestricted by remember {
        mutableStateOf(RateNotificationManager.isIgnoringBatteryOptimizations(context))
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotificationPermission = RateNotificationManager.hasNotificationPermission(context)
                isBatteryUnrestricted = RateNotificationManager.isIgnoringBatteryOptimizations(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
    }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            onClearSnackbar()
        }
    }

    Scaffold(
        snackbarHost = { AppElevatedSnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Alertas por precio objetivo",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${state.activeCount} ${if (state.activeCount == 1) "alerta activa" else "alertas activas"} · Permanecen hasta eliminarlas",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("target_alerts_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    showCreateDialog = true
                },
                shape = CircleShape,
                containerColor = ApricotAccent,
                contentColor = PureWhite,
                icon = { Icon(Icons.Default.AddAlert, contentDescription = null) },
                text = { Text("Nueva alerta", fontWeight = FontWeight.Bold) },
                modifier = Modifier.testTag("target_alerts_add_fab")
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        val adaptive = LocalKambioAdaptive.current
        Box(
            modifier = modifier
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
                    bottom = KambioSpacing.BottomWithFab
                ),
                verticalArrangement = Arrangement.spacedBy(KambioSpacing.SectionGap)
            ) {
                // Hero live references card
                item(key = "target_hero_summary") {
                    TargetAlertsHeroCard(
                        activeCount = state.activeCount,
                        rates = state.rates,
                        style = style
                    )
                }

                // Notification permission prompt on Android 13+ if denied
                if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    item(key = "target_permission_warning") {
                        Surface(
                            shape = KambioRadius.SubCardShape,
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            border = BorderStroke(1.dp, CoralAccent.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(KambioSpacing.CardPadding),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.NotificationsOff,
                                    contentDescription = null,
                                    tint = CoralAccent
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Permiso de notificaciones desactivado",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                    Text(
                                        text = "Actívalo para recibir avisos cuando se alcance tu precio objetivo.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                                    )
                                }
                                Button(
                                    onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ApricotAccent,
                                        contentColor = PureWhite
                                    )
                                ) {
                                    Text("Activar", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Battery restriction notice so alerts fire even while Kambio is closed
                if (state.activeCount > 0 && !isBatteryUnrestricted) {
                    item(key = "target_battery_warning") {
                        Surface(
                            shape = KambioRadius.SubCardShape,
                            color = if (isDark) PeachDarkTint else PeachCream.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, ApricotAccent.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(KambioSpacing.CardPadding),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BatteryAlert,
                                    contentDescription = null,
                                    tint = if (isDark) ApricotBright else ApricotDeep
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Avisos con la app cerrada",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Configura Batería en «Sin restricciones» para que Android no pause el monitoreo en segundo plano.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = { RateNotificationManager.openAppBatterySettings(context) },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ApricotAccent,
                                        contentColor = PureWhite
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("target_alerts_battery_button")
                                ) {
                                    Text("Ajustar", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                if (state.alerts.isEmpty()) {
                    item(key = "target_empty_state") {
                        Surface(
                            shape = KambioRadius.CardShape,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("target_alerts_empty_state")
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap),
                                modifier = Modifier.padding(KambioSpacing.EmptyStatePadding)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(ApricotAccent.copy(alpha = if (isDark) 0.22f else 0.14f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.NotificationsActive,
                                        contentDescription = null,
                                        tint = if (isDark) ApricotBright else ApricotDeep,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                                Text(
                                    text = "Sin alertas de precio objetivo",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Crea tantas alertas como necesites (ej. \"BCV ≥ 60 Bs\" o \"USDT ≤ 64 Bs\"). Seguirán activas hasta que decidas eliminarlas.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Button(
                                    onClick = { showCreateDialog = true },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ApricotAccent,
                                        contentColor = PureWhite
                                    ),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Default.AddAlert, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Crear primera alerta", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                } else if (adaptive.isExpanded) {
                    val rows = state.alerts.chunked(2)
                    items(rows, key = { row -> row.joinToString("_") { it.id.toString() } }) { rowAlerts ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
                        ) {
                            rowAlerts.forEach { alert ->
                                TargetPriceAlertCard(
                                    alert = alert,
                                    currentRate = state.rates.valueForAsset(alert.asset),
                                    style = style,
                                    usePeachTint = alert.id % 2L == 0L,
                                    onToggle = { enabled ->
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggleAlert(alert, enabled)
                                    },
                                    onDeleteRequest = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        alertPendingDelete = alert
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (rowAlerts.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    items(state.alerts, key = { it.id }) { alert ->
                        TargetPriceAlertCard(
                            alert = alert,
                            currentRate = state.rates.valueForAsset(alert.asset),
                            style = style,
                            usePeachTint = alert.id % 2L == 0L,
                            onToggle = { enabled ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleAlert(alert, enabled)
                            },
                            onDeleteRequest = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                alertPendingDelete = alert
                            },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateTargetAlertDialog(
            rates = state.rates,
            style = style,
            onDismiss = { showCreateDialog = false },
            onCreate = { asset, direction, priceStr, note ->
                if (onCreateAlert(asset, direction, priceStr, note)) {
                    showCreateDialog = false
                }
            }
        )
    }

    alertPendingDelete?.let { pending ->
        val formattedPrice = if (pending.asset == MarketRateAsset.BTC) {
            "$${MoneyFormatter.formatNumber(pending.targetPrice, style, 2)}"
        } else {
            "${MoneyFormatter.formatNumber(pending.targetPrice, style, 2)} Bs"
        }
        AppElevatedDialog(
            title = "Eliminar alerta objetivo",
            subtitle = "${pending.asset.fullTitle} ${pending.direction.shortSymbol} $formattedPrice",
            headerIcon = Icons.Default.DeleteOutline,
            headerAccent = CoralAccent,
            confirmText = "Eliminar",
            isDestructiveConfirm = true,
            confirmTestTag = "confirm_delete_target_alert",
            onDismiss = { alertPendingDelete = null },
            onConfirm = {
                onDeleteAlert(pending)
                alertPendingDelete = null
            }
        ) {
            Text(
                text = "Dejarás de recibir notificaciones para este precio objetivo. Puedes volver a crearla cuando quieras.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TargetAlertsHeroCard(
    activeCount: Int,
    rates: ExchangeRates,
    style: NumberFormatStyle
) {
    val shape = KambioRadius.CardShape
    val heroGradient = Brush.linearGradient(
        colors = listOf(PetrolDeep, Color(0xFF16404E), PetrolDarker)
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(12.dp, shape, ambientColor = PetrolDeep.copy(alpha = 0.28f), spotColor = PetrolDeep.copy(alpha = 0.28f))
            .clip(shape)
            .background(heroGradient)
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(PureWhite.copy(alpha = 0.22f), ApricotAccent.copy(alpha = 0.14f), Color.White.copy(alpha = 0.05f))
                ),
                shape = shape
            )
    ) {
        Column(
            modifier = Modifier.padding(KambioSpacing.HeroCardPadding),
            verticalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Vigilancia continua",
                        style = MaterialTheme.typography.labelMedium,
                        color = ApricotBright
                    )
                    Text(
                        text = if (activeCount == 0) "Sin objetivos activos" else "$activeCount ${if (activeCount == 1) "objetivo activo" else "objetivos activos"}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(ApricotAccent.copy(alpha = 0.22f))
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = null,
                        tint = ApricotBright,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            if (rates.hasRealRates) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(KambioSpacing.CompactGap)
                ) {
                    LiveRateMiniPill("BCV", "${MoneyFormatter.formatNumber(rates.usdToVes, style, 2)} Bs", Modifier.weight(1f))
                    if (rates.usdtToVes > BigDecimal.ZERO) {
                        LiveRateMiniPill("USDT", "${MoneyFormatter.formatNumber(rates.usdtToVes, style, 2)} Bs", Modifier.weight(1f))
                    }
                    if (rates.eurToVes > BigDecimal.ZERO) {
                        LiveRateMiniPill("Euro", "${MoneyFormatter.formatNumber(rates.eurToVes, style, 2)} Bs", Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveRateMiniPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = KambioRadius.InputShape,
        color = PureWhite.copy(alpha = 0.10f),
        border = BorderStroke(0.8.dp, PureWhite.copy(alpha = 0.14f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = KambioSpacing.Medium, vertical = KambioSpacing.Small)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = PureWhite.copy(alpha = 0.72f)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                fontWeight = FontWeight.Bold,
                color = PureWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TargetPriceAlertCard(
    alert: TargetPriceAlert,
    currentRate: BigDecimal,
    style: NumberFormatStyle,
    usePeachTint: Boolean,
    onToggle: (Boolean) -> Unit,
    onDeleteRequest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val isAbove = alert.direction == TargetAlertDirection.ABOVE_OR_EQUAL
    val dirColor = if (isAbove) PositiveGreen else CoralAccent
    val hasRate = currentRate > BigDecimal.ZERO
    val isMet = hasRate && when (alert.direction) {
        TargetAlertDirection.ABOVE_OR_EQUAL -> currentRate >= alert.targetPrice
        TargetAlertDirection.BELOW_OR_EQUAL -> currentRate <= alert.targetPrice
    }

    val diffAbs = if (hasRate) alert.targetPrice.subtract(currentRate).abs() else BigDecimal.ZERO
    val diffPct = if (hasRate && currentRate > BigDecimal.ZERO) {
        diffAbs.divide(currentRate, 6, RoundingMode.HALF_UP).multiply(BigDecimal(100))
    } else {
        BigDecimal.ZERO
    }
    val closeness = when {
        !hasRate -> 0f
        isMet -> 1f
        else -> (1f - (diffPct.toFloat() / 25f)).coerceIn(0.08f, 0.96f)
    }
    val animatedCloseness by animateFloatAsState(
        targetValue = closeness,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 300f),
        label = "target_alert_closeness"
    )

    val formattedTarget = if (alert.asset == MarketRateAsset.BTC) {
        "$${MoneyFormatter.formatNumber(alert.targetPrice, style, 2)}"
    } else {
        "${MoneyFormatter.formatNumber(alert.targetPrice, style, 2)} Bs"
    }
    val formattedCurrent = if (!hasRate) {
        "—"
    } else if (alert.asset == MarketRateAsset.BTC) {
        "$${MoneyFormatter.formatNumber(currentRate, style, 2)}"
    } else {
        "${MoneyFormatter.formatNumber(currentRate, style, 2)} Bs"
    }

    val shape = KambioRadius.SubCardShape
    val bgBrush = when {
        isDark && usePeachTint -> Brush.linearGradient(listOf(PeachDarkTint, Color(0xFF1F2428)))
        isDark -> Brush.linearGradient(listOf(Color(0xFF1A3542), ObsidianDarkSurface))
        usePeachTint -> Brush.linearGradient(listOf(PeachCream, Color(0xFFFFF6EB)))
        else -> Brush.linearGradient(listOf(Color(0xFFEAF1F3), Color(0xFFF5F8F9)))
    }

    Surface(
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(
            width = if (isMet && alert.isActive) 1.4.dp else 1.dp,
            color = when {
                isMet && alert.isActive -> dirColor
                isDark -> Color.White.copy(alpha = 0.10f)
                usePeachTint -> ApricotAccent.copy(alpha = 0.25f)
                else -> PetrolDeep.copy(alpha = 0.14f)
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (!isDark) Modifier.shadow(4.dp, shape, ambientColor = WarmShadowColor.copy(alpha = 0.06f))
                else Modifier
            )
            .clip(shape)
            .background(bgBrush)
            .animateContentSize(spring(dampingRatio = 0.78f, stiffness = 420f))
            .testTag("target_alert_card_${alert.id}")
    ) {
        Column(
            modifier = Modifier.padding(KambioSpacing.CardPadding),
            verticalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
            ) {
                MarketAssetCircleBadge(asset = alert.asset, size = 40.dp)

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(KambioSpacing.Small)
                    ) {
                        Text(
                            text = alert.asset.shortTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = CircleShape,
                            color = dirColor.copy(alpha = if (isDark) 0.22f else 0.14f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(KambioSpacing.Micro),
                                modifier = Modifier.padding(horizontal = KambioSpacing.Small, vertical = KambioSpacing.Micro)
                            ) {
                                Icon(
                                    imageVector = if (isAbove) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                                    contentDescription = null,
                                    tint = dirColor,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "${alert.direction.shortSymbol} $formattedTarget",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    fontWeight = FontWeight.Bold,
                                    color = dirColor
                                )
                            }
                        }
                    }

                    val statusText = when {
                        !alert.isActive -> "Pausada · Hoy: $formattedCurrent"
                        isMet -> "Objetivo alcanzado · Hoy: $formattedCurrent"
                        hasRate -> "Hoy: $formattedCurrent · Faltan ${MoneyFormatter.formatNumber(diffAbs, style, 2)} (${MoneyFormatter.formatNumber(diffPct, style, 1)}%)"
                        else -> "Esperando sincronización de tasas"
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isMet && alert.isActive) dirColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isMet && alert.isActive) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                LiquidDropletToggle(
                    checked = alert.isActive,
                    onCheckedChange = onToggle,
                    modifier = Modifier.testTag("target_alert_toggle_${alert.id}")
                )
            }

            // Proximity progress bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(
                        if (isDark) PureWhite.copy(alpha = 0.10f) else PetrolDeep.copy(alpha = 0.10f)
                    )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedCloseness)
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(
                            if (alert.isActive) {
                                Brush.horizontalGradient(listOf(dirColor.copy(alpha = 0.72f), dirColor))
                            } else {
                                Brush.horizontalGradient(listOf(Color.Gray.copy(alpha = 0.4f), Color.Gray.copy(alpha = 0.4f)))
                            }
                        )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (alert.note.isNotBlank()) {
                        Text(
                            text = alert.note,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val triggeredText = alert.lastTriggeredAtMillis?.let {
                        "Último aviso: ${MoneyFormatter.formatRelativeUpdate(it)}"
                    } ?: "Activa continuamente hasta que la elimines"
                    Text(
                        text = triggeredText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = onDeleteRequest,
                    modifier = Modifier.testTag("target_alert_delete_${alert.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Eliminar alerta",
                        tint = CoralAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CreateTargetAlertDialog(
    rates: ExchangeRates,
    style: NumberFormatStyle,
    onDismiss: () -> Unit,
    onCreate: (MarketRateAsset, TargetAlertDirection, String, String) -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    var selectedAsset by remember { mutableStateOf(MarketRateAsset.BCV) }
    var direction by remember { mutableStateOf(TargetAlertDirection.ABOVE_OR_EQUAL) }
    var targetPriceInput by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }

    val liveVal = rates.valueForAsset(selectedAsset)
    val hasLive = liveVal > BigDecimal.ZERO
    val liveFormatted = when {
        !hasLive -> "Sin tasa en caché"
        selectedAsset == MarketRateAsset.BTC -> "$${MoneyFormatter.formatNumber(liveVal, style, 2)}"
        else -> "${MoneyFormatter.formatNumber(liveVal, style, 2)} Bs"
    }

    AppElevatedDialog(
        title = "Nueva alerta de precio",
        subtitle = "Se mantiene activa hasta que la elimines",
        headerIcon = Icons.Default.AddAlert,
        headerAccent = ApricotAccent,
        confirmText = "Crear alerta",
        confirmEnabled = targetPriceInput.isNotBlank(),
        confirmTestTag = "create_target_alert_confirm",
        onDismiss = onDismiss,
        onConfirm = { onCreate(selectedAsset, direction, targetPriceInput, noteInput) }
    ) {
        Text(
            text = "Divisa a vigilar",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(MarketRateAsset.entries) { asset ->
                val selected = asset == selectedAsset
                val accent = asset.accentColor()
                Surface(
                    onClick = { selectedAsset = asset },
                    shape = CircleShape,
                    color = if (selected) accent.copy(alpha = if (isDark) 0.25f else 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        if (selected) 1.4.dp else 1.dp,
                        if (selected) accent else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(KambioSpacing.Small),
                        modifier = Modifier.padding(horizontal = KambioSpacing.Medium, vertical = KambioSpacing.Small)
                    ) {
                        MarketAssetCircleBadge(asset = asset, size = 20.dp)
                        Text(
                            text = asset.shortTitle,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Current live price hint pill
        Surface(
            shape = KambioRadius.InputShape,
            color = if (isDark) Color(0xFF16313E) else Color(0xFFEAF1F3),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = KambioSpacing.Medium, vertical = KambioSpacing.Small),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Precio actual (${selectedAsset.shortTitle})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = liveFormatted,
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Text(
            text = "Condición de aviso",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        KambioSegmentedSwitch(
            options = listOf(
                SegmentedSwitchOption(TargetAlertDirection.ABOVE_OR_EQUAL, "Sube a (≥)"),
                SegmentedSwitchOption(TargetAlertDirection.BELOW_OR_EQUAL, "Baja a (≤)")
            ),
            selectedValue = direction,
            onSelect = { direction = it },
            activeThumbColor = if (direction == TargetAlertDirection.ABOVE_OR_EQUAL) PositiveGreen else CoralAccent,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = targetPriceInput,
            onValueChange = { targetPriceInput = it },
            label = { Text("Precio objetivo (${selectedAsset.unitSuffix})") },
            placeholder = { Text(if (hasLive) MoneyFormatter.formatEditableInput(liveVal, style, 2) else "Ej: 60,00") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = KambioRadius.InputShape,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("target_alert_price_input")
        )

        // One-tap smart percentage target presets based on live price!
        if (hasLive) {
            val presets = if (direction == TargetAlertDirection.ABOVE_OR_EQUAL) {
                listOf("+1%" to BigDecimal("1.01"), "+3%" to BigDecimal("1.03"), "+5%" to BigDecimal("1.05"), "+10%" to BigDecimal("1.10"))
            } else {
                listOf("-1%" to BigDecimal("0.99"), "-3%" to BigDecimal("0.97"), "-5%" to BigDecimal("0.95"), "-10%" to BigDecimal("0.90"))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(KambioSpacing.CompactGap)
            ) {
                presets.forEach { (label, factor) ->
                    Surface(
                        onClick = {
                            val computed = liveVal.multiply(factor).setScale(2, RoundingMode.HALF_UP)
                            targetPriceInput = MoneyFormatter.formatEditableInput(computed, style, 2)
                        },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) ApricotBright else PetrolDeep
                            )
                        }
                    }
                }
            }
        }

        OutlinedTextField(
            value = noteInput,
            onValueChange = { noteInput = it },
            label = { Text("Nota opcional") },
            placeholder = { Text("Ej: Comprar divisas o cambiar quincena") },
            singleLine = true,
            shape = KambioRadius.InputShape,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("target_alert_note_input")
        )
    }
}
