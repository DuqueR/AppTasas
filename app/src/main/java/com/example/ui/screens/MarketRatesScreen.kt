package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.MoneyFormatter
import com.example.domain.model.ChartPeriod
import com.example.domain.model.Currency
import com.example.domain.model.MarketRateAsset
import com.example.domain.model.NumberFormatStyle
import com.example.domain.model.RateHistoryPoint
import com.example.service.RateNotificationManager
import com.example.ui.components.AutoSizeMoneyText
import com.example.ui.components.InteractiveRateLineChart
import com.example.ui.components.KambioAnimatedValue
import com.example.ui.components.KambioEditorialEntrance
import com.example.ui.components.KambioRefreshButton
import com.example.ui.components.MarketAssetCircleBadge
import com.example.ui.components.MiniSparkline
import com.example.ui.components.ShareCardPayload
import com.example.ui.components.ShareHelper
import com.example.ui.components.accentColor
import com.example.ui.components.kambioPressBounce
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
import com.example.ui.theme.ObsidianDarkElevated
import com.example.ui.theme.ObsidianDarkSurface
import com.example.ui.theme.PeachCream
import com.example.ui.theme.PeachDarkTint
import com.example.ui.theme.PetrolDarker
import com.example.ui.theme.PetrolDeep
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.PureWhite
import com.example.ui.theme.WarmShadowColor
import com.example.ui.viewmodel.AssetMarketSummary
import com.example.ui.viewmodel.MarketUiState
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketRatesScreen(
    state: MarketUiState,
    activeTargetAlertsCount: Int = 0,
    onSelectAsset: (MarketRateAsset) -> Unit,
    onSelectPeriod: (ChartPeriod) -> Unit,
    onRefresh: () -> Unit,
    onTogglePriceAlerts: (Boolean) -> Unit,
    onOpenTargetAlerts: () -> Unit = {},
    onBuildShareText: () -> String,
    onConvertWithAsset: (Currency, Currency) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isDark = LocalIsDarkTheme.current
    val adaptive = LocalKambioAdaptive.current
    val dynamicChartHeight = adaptive.chartHeight(minHeight = 180.dp, maxHeight = 280.dp)
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val style = state.preferences.numberFormatStyle
    val decimals = state.preferences.decimalPlaces
    val asset = state.selectedAsset

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onTogglePriceAlerts(granted)
    }

    var scrubbedIndex by remember(asset, state.selectedPeriod) { mutableStateOf<Int?>(null) }
    var showAllHistoryDays by remember(asset, state.selectedPeriod) { mutableStateOf(false) }

    val displayedPoint = scrubbedIndex?.let { state.visiblePoints.getOrNull(it) }
    val headlineValue = displayedPoint?.value ?: state.rates.valueForAsset(asset)
    val hasHeadlineValue = headlineValue > BigDecimal.ZERO
    val headlineLabel = when {
        displayedPoint != null -> "Cierre real del ${displayedPoint.dateLabel}"
        state.rates.hasRealRates -> "${state.rates.sourceName} · ${MoneyFormatter.formatRelativeUpdate(state.rates.updatedAtEpochMillis)}"
        state.isRefreshing -> "Consultando tasas reales..."
        else -> "Sin datos en caché · Conéctate para sincronizar"
    }

    val isPositive = state.periodDeltaPercent >= BigDecimal.ZERO
    val deltaColor = if (isPositive) PositiveGreen else CoralAccent

    // Pinned opaque TopAppBar guarantees scroll NEVER collides with status bar clock/battery!
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TopAppBar(
            title = {
                Column {
                    Text(
                        text = "Tasas y Mercado",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "BCV · USDT · Euro · Bitcoin",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            actions = {
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val nextEnabled = !state.preferences.priceAlertsEnabled
                        if (nextEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !RateNotificationManager.hasNotificationPermission(context)
                        ) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onTogglePriceAlerts(nextEnabled)
                        }
                    },
                    modifier = Modifier.testTag("market_alerts_button")
                ) {
                    Icon(
                        imageVector = if (state.preferences.priceAlertsEnabled) {
                            Icons.Default.NotificationsActive
                        } else {
                            Icons.Default.NotificationsNone
                        },
                        contentDescription = if (state.preferences.priceAlertsEnabled) {
                            "Desactivar alertas de variación"
                        } else {
                            "Activar alertas de variación"
                        },
                        tint = if (state.preferences.priceAlertsEnabled) ApricotAccent else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val formattedPrice = when {
                            !hasHeadlineValue -> "—"
                            asset == MarketRateAsset.BTC -> "$${MoneyFormatter.formatNumber(headlineValue, style, 2)}"
                            else -> "${MoneyFormatter.formatNumber(headlineValue, style, decimals)} ${asset.unitSuffix}"
                        }
                        val deltaSign = if (isPositive) "+" else ""
                        val deltaStr = if (state.visiblePoints.size >= 2) {
                            "$deltaSign${MoneyFormatter.formatNumber(state.periodDeltaPercent, style, 2)}% (${state.selectedPeriod.label})"
                        } else {
                            ""
                        }
                        val summaryRows = state.assetSummaries.map { s ->
                            val v = when {
                                s.currentValue <= BigDecimal.ZERO -> "—"
                                s.asset == MarketRateAsset.BTC -> "$${MoneyFormatter.formatNumber(s.currentValue, style, 0)}"
                                else -> "${MoneyFormatter.formatNumber(s.currentValue, style, 2)} Bs"
                            }
                            s.asset.fullTitle to v
                        }
                        ShareHelper.shareMarketCard(
                            context = context,
                            payload = ShareCardPayload.Market(
                                assetTitle = asset.fullTitle,
                                assetSubtitle = asset.shortTitle,
                                currentPrice = formattedPrice,
                                deltaText = deltaStr,
                                isPositiveDelta = isPositive,
                                periodLabel = state.selectedPeriod.label,
                                sparklineValues = state.visiblePoints.map { it.value.toDouble() },
                                rows = summaryRows,
                                sourceBadge = state.rates.sourceName,
                                timestampText = MoneyFormatter.formatRelativeUpdate(state.rates.updatedAtEpochMillis)
                            ),
                            darkTheme = isDark
                        )
                    },
                    enabled = state.rates.hasRealRates,
                    modifier = Modifier.testTag("market_share_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Compartir imagen de tasas",
                        tint = if (isDark) ApricotBright else ApricotDeep
                    )
                }
                KambioRefreshButton(
                    isRefreshing = state.isRefreshing,
                    onClick = onRefresh,
                    contentDescription = "Actualizar mercado",
                    idleTint = if (isDark) ApricotBright else PetrolDeep,
                    iconSize = 22.dp,
                    testTag = "market_refresh_button"
                )
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                scrolledContainerColor = MaterialTheme.colorScheme.surface
            )
        )

        val marketPullRefreshState = rememberPullToRefreshState()
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onRefresh()
            },
            state = marketPullRefreshState,
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = marketPullRefreshState,
                    isRefreshing = state.isRefreshing,
                    containerColor = if (isDark) ObsidianDarkElevated else PureWhite,
                    color = ApricotAccent,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = adaptive.maxSingleColumnWidth)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = adaptive.horizontalPadding,
                    end = adaptive.horizontalPadding,
                    top = KambioSpacing.ScreenTop,
                    bottom = KambioSpacing.BottomStandard
                ),
                verticalArrangement = Arrangement.spacedBy(KambioSpacing.SectionGap)
            ) {
                // 1. Tactile Spring Asset Switcher (4-column KPI bar on Expanded Bento, horizontal chips on Compact/Medium)
                item(key = "asset_switcher") {
                    if (adaptive.isExpanded && state.assetSummaries.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(KambioSpacing.Medium),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            state.assetSummaries.forEach { summary ->
                                val item = summary.asset
                                val selected = item == asset
                                val itemAccent = item.accentColor()
                                val positive = summary.changePercent7d >= BigDecimal.ZERO
                                val valueText = when {
                                    summary.currentValue <= BigDecimal.ZERO -> "—"
                                    item == MarketRateAsset.BTC -> "$${MoneyFormatter.formatNumber(summary.currentValue, style, 0)}"
                                    else -> "${MoneyFormatter.formatNumber(summary.currentValue, style, 2)} Bs"
                                }
                                val cardInteraction = remember { MutableInteractionSource() }
                                Surface(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectAsset(item)
                                    },
                                    interactionSource = cardInteraction,
                                    shape = KambioRadius.SubCardShape,
                                    color = if (selected) itemAccent.copy(alpha = if (isDark) 0.20f else 0.12f) else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) itemAccent else MaterialTheme.colorScheme.outline),
                                    modifier = Modifier
                                        .weight(1f)
                                        .kambioPressBounce(cardInteraction, pressedScale = 0.96f)
                                        .heightIn(min = 74.dp)
                                        .testTag("market_asset_tab_${item.id.lowercase()}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(horizontal = KambioSpacing.Medium, vertical = 10.dp)
                                    ) {
                                        MarketAssetCircleBadge(asset = item, size = 30.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = item.shortTitle,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1
                                                )
                                                Text(
                                                    text = "${if (positive) "+" else ""}${MoneyFormatter.formatNumber(summary.changePercent7d, style, 1)}%",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (positive) PositiveGreen else CoralAccent,
                                                    maxLines = 1
                                                )
                                            }
                                            Text(
                                                text = valueText,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (summary.sparklineValues.size >= 2) {
                                            MiniSparkline(
                                                values = summary.sparklineValues,
                                                lineColor = itemAccent,
                                                modifier = Modifier
                                                    .width(38.dp)
                                                    .height(22.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(MarketRateAsset.entries, key = { it.id }) { item ->
                            val selected = item == asset
                            val itemAccent = item.accentColor()
                            val interactionSource = remember { MutableInteractionSource() }
                            val pressed by interactionSource.collectIsPressedAsState()
                            val chipScale by animateFloatAsState(
                                targetValue = if (pressed) 0.95f else 1f,
                                animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
                                label = "asset_chip_scale"
                            )
                        val chipBg by animateColorAsState(
                            targetValue = if (selected) itemAccent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                            animationSpec = spring(stiffness = 460f),
                            label = "asset_chip_bg"
                        )
                        val chipBorder by animateColorAsState(
                            targetValue = if (selected) itemAccent else MaterialTheme.colorScheme.outline,
                            animationSpec = spring(stiffness = 460f),
                            label = "asset_chip_border"
                        )

                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectAsset(item)
                            },
                            interactionSource = interactionSource,
                            shape = KambioRadius.InputShape,
                            color = chipBg,
                            border = BorderStroke(if (selected) 1.4.dp else 1.dp, chipBorder),
                            modifier = Modifier
                                .scale(chipScale)
                                .heightIn(min = 48.dp)
                                .testTag("market_asset_tab_${item.id.lowercase()}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(KambioSpacing.Small),
                                modifier = Modifier.padding(horizontal = KambioSpacing.Standard, vertical = KambioSpacing.Small)
                            ) {
                                MarketAssetCircleBadge(asset = item, size = 20.dp)
                                Text(
                                    text = item.shortTitle,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
            }

            // 2. Signature Deep Petrol Teal Hero Chart Card
            item(key = "hero_chart_card") {
                val heroShape = KambioRadius.CardShape
                val heroBgBrush = Brush.linearGradient(
                    colors = listOf(PetrolDeep, Color(0xFF163E4B), PetrolDarker)
                )
                val heroRimBrush = Brush.verticalGradient(
                    colors = listOf(
                        PureWhite.copy(alpha = 0.22f),
                        ApricotAccent.copy(alpha = 0.14f),
                        Color.White.copy(alpha = 0.05f)
                    )
                )
                val shadowMod = Modifier.shadow(
                    elevation = 14.dp,
                    shape = heroShape,
                    ambientColor = PetrolDeep.copy(alpha = 0.28f),
                    spotColor = PetrolDeep.copy(alpha = 0.28f)
                )

                KambioEditorialEntrance(index = 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(shadowMod)
                        .clip(heroShape)
                        .background(heroBgBrush)
                        .border(width = 1.1.dp, brush = heroRimBrush, shape = heroShape)
                        .animateContentSize(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioLowBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(KambioSpacing.HeroCardPadding),
                        verticalArrangement = Arrangement.spacedBy(KambioSpacing.SectionGap)
                    ) {
                        // Price + Delta Header (crisp PureWhite on Deep Petrol)
                        Column(verticalArrangement = Arrangement.spacedBy(KambioSpacing.Micro)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(KambioSpacing.Small)
                                ) {
                                    Text(
                                        text = asset.fullTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = PureWhite.copy(alpha = 0.78f)
                                    )
                                    if (state.visiblePoints.size >= 2) {
                                        Surface(
                                            shape = KambioRadius.ControlShape,
                                            color = deltaColor.copy(alpha = 0.22f)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(KambioSpacing.Micro),
                                                modifier = Modifier.padding(horizontal = KambioSpacing.Small, vertical = KambioSpacing.Micro)
                                            ) {
                                                Icon(
                                                    imageVector = if (isPositive) {
                                                        Icons.AutoMirrored.Filled.TrendingUp
                                                    } else {
                                                        Icons.AutoMirrored.Filled.TrendingDown
                                                    },
                                                    contentDescription = null,
                                                    tint = if (isPositive) Color(0xFF56E2B3) else Color(0xFFFF8F80),
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                val sign = if (isPositive) "+" else ""
                                                Text(
                                                    text = "$sign${MoneyFormatter.formatNumber(state.periodDeltaPercent, style, 2)}%",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isPositive) Color(0xFF56E2B3) else Color(0xFFFF8F80)
                                                )
                                            }
                                        }
                                    }
                                }

                                // Quick reset chip when inspecting a historical day
                                AnimatedVisibility(
                                    visible = scrubbedIndex != null,
                                    enter = fadeIn(tween(180)) + slideInVertically { -it / 2 },
                                    exit = fadeOut(tween(150)) + slideOutVertically { -it / 2 }
                                ) {
                                    Surface(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            scrubbedIndex = null
                                        },
                                        shape = CircleShape,
                                        color = PureWhite.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, ApricotAccent.copy(alpha = 0.65f)),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(KambioSpacing.Micro),
                                            modifier = Modifier.padding(horizontal = KambioSpacing.Medium, vertical = KambioSpacing.Micro)
                                        ) {
                                            Text(
                                                text = "Hoy",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = ApricotBright
                                            )
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Volver a la tasa actual",
                                                tint = ApricotBright,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            val formattedHeadline = when {
                                !hasHeadlineValue -> "—"
                                asset == MarketRateAsset.BTC -> "$${MoneyFormatter.formatNumber(headlineValue, style, 2)} USD"
                                else -> "${MoneyFormatter.formatNumber(headlineValue, style, decimals)} Bs"
                            }

                            AnimatedContent(
                                targetState = formattedHeadline,
                                transitionSpec = {
                                    (fadeIn(tween(180)) + slideInVertically { it / 6 }) togetherWith
                                        (fadeOut(tween(120)) + slideOutVertically { -it / 6 })
                                },
                                label = "market_hero_price_anim"
                            ) { priceText ->
                                AutoSizeMoneyText(
                                    text = priceText,
                                    style = MaterialTheme.typography.displayLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = PureWhite,
                                    textAlign = TextAlign.Start,
                                    maxFontSize = 36.sp,
                                    minFontSize = 18.sp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("market_hero_price")
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (state.rates.isOfflineFallback) {
                                    Icon(
                                        imageVector = Icons.Default.CloudOff,
                                        contentDescription = null,
                                        tint = Color(0xFFFF8F80),
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Text(
                                    text = headlineLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (displayedPoint != null) ApricotBright else PureWhite.copy(alpha = 0.72f)
                                )
                            }
                        }

                        // Real Historical Chart OR Honest Empty State (Container-Adaptive Height)
                        if (state.visiblePoints.size >= 2) {
                            InteractiveRateLineChart(
                                points = state.visiblePoints,
                                accentColor = ApricotAccent,
                                gridColor = PureWhite.copy(alpha = 0.55f),
                                selectedIndex = scrubbedIndex,
                                onSelectIndex = { scrubbedIndex = it },
                                style = style,
                                onDarkHero = true,
                                chartHeight = dynamicChartHeight,
                                modifier = Modifier.testTag("market_interactive_chart")
                            )
                        } else {
                            Surface(
                                shape = KambioRadius.SubCardShape,
                                color = PureWhite.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.14f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(dynamicChartHeight)
                                    .testTag("market_chart_empty_state")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    if (state.isRefreshing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(24.dp),
                                            strokeWidth = 2.5.dp,
                                            color = ApricotAccent
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = "Descargando historial real...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = PureWhite.copy(alpha = 0.80f)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.CloudOff,
                                            contentDescription = null,
                                            tint = PureWhite.copy(alpha = 0.72f)
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Sin historial real guardado todavía",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = PureWhite,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        OutlinedButton(
                                            onClick = onRefresh,
                                            border = BorderStroke(1.dp, ApricotAccent.copy(alpha = 0.75f)),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ApricotAccent)
                                        ) {
                                            Text("Sincronizar ahora", fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }

                        // Timeframe Segmented Selector (7D / 15D / 30D / 90D) — Smooth Spring Colors
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(KambioRadius.SubCardShape)
                                .background(PureWhite.copy(alpha = 0.10f))
                                .padding(KambioSpacing.Micro),
                            horizontalArrangement = Arrangement.spacedBy(KambioSpacing.Micro)
                        ) {
                            ChartPeriod.entries.forEach { period ->
                                val selected = period == state.selectedPeriod
                                val pillBg by animateColorAsState(
                                    targetValue = if (selected) ApricotAccent else Color.Transparent,
                                    animationSpec = spring(stiffness = 480f),
                                    label = "period_pill_bg"
                                )
                                val pillFg by animateColorAsState(
                                    targetValue = if (selected) PureWhite else PureWhite.copy(alpha = 0.76f),
                                    animationSpec = spring(stiffness = 480f),
                                    label = "period_pill_fg"
                                )
                                Surface(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectPeriod(period)
                                    },
                                    shape = KambioRadius.InputShape,
                                    color = pillBg,
                                    shadowElevation = if (selected) 2.dp else 0.dp,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("market_period_${period.label.lowercase()}")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = period.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = pillFg
                                        )
                                    }
                                }
                            }
                        }

                        // Period Min / Avg / Max Stats (Real Data Only)
                        if (state.visiblePoints.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PeriodStatCard(
                                    label = "Mínimo",
                                    value = MoneyFormatter.formatNumber(state.periodLow, style, 2),
                                    suffix = asset.unitSuffix,
                                    onDarkHero = true,
                                    modifier = Modifier.weight(1f)
                                )
                                PeriodStatCard(
                                    label = "Promedio",
                                    value = MoneyFormatter.formatNumber(state.periodAverage, style, 2),
                                    suffix = asset.unitSuffix,
                                    onDarkHero = true,
                                    modifier = Modifier.weight(1f)
                                )
                                PeriodStatCard(
                                    label = "Máximo",
                                    value = MoneyFormatter.formatNumber(state.periodHigh, style, 2),
                                    suffix = asset.unitSuffix,
                                    onDarkHero = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Signature Warm Apricot Pill CTA (Bounded width on Medium/Expanded — never stretched!)
                        val ctaInteraction = remember { MutableInteractionSource() }
                        val ctaPressed by ctaInteraction.collectIsPressedAsState()
                        val ctaScale by animateFloatAsState(
                            targetValue = if (ctaPressed) 0.97f else 1f,
                            animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
                            label = "market_cta_scale"
                        )
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = if (adaptive.isExpanded) Alignment.CenterEnd else Alignment.Center
                        ) {
                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onConvertWithAsset(asset.sourceCurrency, asset.targetCurrency)
                                },
                                interactionSource = ctaInteraction,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ApricotAccent,
                                    contentColor = PureWhite
                                ),
                                modifier = Modifier
                                    .scale(ctaScale)
                                    .then(
                                        if (adaptive.isCompact) {
                                            Modifier.fillMaxWidth()
                                        } else {
                                            Modifier.widthIn(min = 240.dp, max = 340.dp)
                                        }
                                    )
                                    .heightIn(min = 52.dp)
                                    .testTag("market_use_in_calculator_button")
                            ) {
                                Icon(Icons.Default.Calculate, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Convertir con ${asset.shortTitle}",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                }
            }

            // 2B. Quick Target Price Alerts Shortcut Banner
            item(key = "target_alerts_banner") {
                val bannerInteraction = remember { MutableInteractionSource() }
                KambioEditorialEntrance(index = 1) {
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenTargetAlerts()
                    },
                    interactionSource = bannerInteraction,
                    shape = KambioRadius.SubCardShape,
                    color = if (isDark) PeachDarkTint else PeachCream.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, ApricotAccent.copy(alpha = if (isDark) 0.36f else 0.34f)),
                    modifier = Modifier
                        .kambioPressBounce(bannerInteraction, pressedScale = 0.98f)
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .testTag("market_target_alerts_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap),
                        modifier = Modifier.padding(KambioSpacing.CardPadding)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(KambioRadius.InputShape)
                                .background(ApricotAccent.copy(alpha = if (isDark) 0.24f else 0.18f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddAlert,
                                contentDescription = null,
                                tint = if (isDark) ApricotBright else ApricotDeep,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Alertas por precio objetivo",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (activeTargetAlertsCount > 0) {
                                    "$activeTargetAlertsCount ${if (activeTargetAlertsCount == 1) "alerta vigilando" else "alertas vigilando"} precios exactos"
                                } else {
                                    "Avisa cuando BCV, USDT o Euro llegue a tu monto"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (activeTargetAlertsCount > 0) {
                            Surface(shape = CircleShape, color = CoralAccent) {
                                Text(
                                    text = activeTargetAlertsCount.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = PureWhite,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Abrir alertas por precio objetivo",
                            tint = if (isDark) ApricotBright else ApricotDeep
                        )
                    }
                }
                }
            }

            // 3. Brecha Cambiaria BCV vs USDT Card (Smooth Spring Progress Bar)
            if (state.rates.usdToVes > BigDecimal.ZERO && state.rates.usdtToVes > BigDecimal.ZERO) {
                item(key = "spread_card") {
                    val spreadPct = state.rates.bcvUsdtSpreadPercent
                    val spreadBs = state.rates.bcvUsdtDiffVes
                    val rawProgress = (spreadPct.toFloat().coerceAtLeast(0f) / 30f).coerceIn(0.05f, 1f)
                    val animatedSpreadProgress by animateFloatAsState(
                        targetValue = rawProgress,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 240f),
                        label = "spread_progress_anim"
                    )

                    KambioEditorialEntrance(index = 2) {
                    Surface(
                        shape = KambioRadius.CardShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("market_spread_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(KambioSpacing.CardPadding),
                            verticalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Brecha BCV vs USDT",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Diferencia cambiaria real hoy",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    shape = KambioRadius.ControlShape,
                                    color = MaterialTheme.colorScheme.tertiaryContainer
                                ) {
                                    KambioAnimatedValue(
                                        targetValue = "${MoneyFormatter.formatNumber(spreadPct, style, 2)}%",
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = KambioSpacing.Medium, vertical = KambioSpacing.Micro)
                                    ) { animatedSpread ->
                                        Text(
                                            text = animatedSpread,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = CoralAccent
                                        )
                                    }
                                }
                            }

                            val bcvTint = if (isDark) AdaptiveTealAccentDark else PetrolDeep
                            LinearProgressIndicator(
                                progress = { animatedSpreadProgress },
                                color = CoralAccent,
                                trackColor = bcvTint.copy(alpha = 0.22f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "BCV: ${MoneyFormatter.formatNumber(state.rates.usdToVes, style, 2)} Bs",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = bcvTint,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Dif: ${MoneyFormatter.formatNumber(spreadBs, style, 2)} Bs",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "USDT: ${MoneyFormatter.formatNumber(state.rates.usdtToVes, style, 2)} Bs",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    }
                }
            }

            // 4. All Live Assets Overview Cards (2-column Bento grid on Expanded, 1-column on Compact)
            item(key = "section_all_refs") {
                Text(
                    text = "Todas las referencias",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (adaptive.feedColumns >= 2) {
                val summaryPairs = state.assetSummaries.chunked(2)
                items(summaryPairs, key = { pair -> "summary_pair_${pair.first().asset.id}" }) { pair ->
                    Row(
                        modifier = Modifier
                            .animateItem()
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(adaptive.paneGap)
                    ) {
                        pair.forEach { summary ->
                            MarketAssetSummaryCard(
                                summary = summary,
                                style = style,
                                isSelected = summary.asset == asset,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectAsset(summary.asset)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            } else {
                items(state.assetSummaries, key = { it.asset.id }) { summary ->
                    MarketAssetSummaryCard(
                        summary = summary,
                        style = style,
                        isSelected = summary.asset == asset,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectAsset(summary.asset)
                        },
                        modifier = Modifier.animateItem()
                    )
                }
            }

            // 5. Upgraded Interactive Daily History ("Historial diario") synced with Hero Chart!
            if (state.visiblePoints.isNotEmpty()) {
                val reversedAll = state.visiblePoints.reversed()
                val visibleHistoryCount = if (showAllHistoryDays) reversedAll.size else minOf(10, reversedAll.size)
                val visibleHistoryPoints = reversedAll.take(visibleHistoryCount)
                val periodSpan = state.periodHigh.subtract(state.periodLow).toDouble()

                item(key = "section_daily_history") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = KambioSpacing.Small),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Historial diario · ${asset.shortTitle}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Toca un día para compararlo en el gráfico",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (isDark) ApricotAccent.copy(alpha = 0.18f) else PeachCream,
                            border = BorderStroke(1.dp, ApricotAccent.copy(alpha = 0.32f))
                        ) {
                            Text(
                                text = "${state.visiblePoints.size} días",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) ApricotBright else ApricotDeep,
                                modifier = Modifier.padding(horizontal = KambioSpacing.Medium, vertical = KambioSpacing.Micro)
                            )
                        }
                    }
                }

                items(
                    count = visibleHistoryPoints.size,
                    key = { idx -> "daily_${asset.id}_${visibleHistoryPoints[idx].dateIso}" }
                ) { idx ->
                    val currentPt = visibleHistoryPoints[idx]
                    val prevPt = reversedAll.getOrNull(idx + 1)
                    val originalIndex = state.visiblePoints.lastIndex - idx
                    val isRowSelected = scrubbedIndex == originalIndex

                    val dayDeltaAbs = if (prevPt != null && prevPt.value > BigDecimal.ZERO) {
                        currentPt.value.subtract(prevPt.value)
                    } else {
                        BigDecimal.ZERO
                    }
                    val dayDeltaPct = if (prevPt != null && prevPt.value > BigDecimal.ZERO) {
                        dayDeltaAbs.divide(prevPt.value, 6, RoundingMode.HALF_UP)
                            .multiply(BigDecimal(100))
                    } else {
                        BigDecimal.ZERO
                    }
                    val rangeFraction = if (periodSpan > 0.0001) {
                        ((currentPt.value.toDouble() - state.periodLow.toDouble()) / periodSpan)
                            .toFloat()
                            .coerceIn(0.06f, 1f)
                    } else {
                        0.5f
                    }
                    val isPeriodHigh = state.visiblePoints.size >= 3 &&
                        currentPt.value.compareTo(state.periodHigh) == 0
                    val isPeriodLow = state.visiblePoints.size >= 3 &&
                        !isPeriodHigh &&
                        currentPt.value.compareTo(state.periodLow) == 0

                    DailyHistoryRowCard(
                        point = currentPt,
                        asset = asset,
                        style = style,
                        decimals = decimals,
                        dayDeltaAbs = dayDeltaAbs,
                        dayDeltaPct = dayDeltaPct,
                        hasPreviousDay = prevPt != null,
                        rangeFraction = rangeFraction,
                        isPeriodHigh = isPeriodHigh,
                        isPeriodLow = isPeriodLow,
                        isLatest = idx == 0,
                        isSelected = isRowSelected,
                        usePeachTint = idx % 2 == 0,
                        onSelectRow = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            scrubbedIndex = if (isRowSelected) null else originalIndex
                        },
                        onJumpToChart = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            scope.launch {
                                listState.animateScrollToItem(1)
                            }
                        },
                        modifier = Modifier.animateItem()
                    )
                }

                if (reversedAll.size > 10) {
                    item(key = "toggle_full_daily_history") {
                        val toggleInteraction = remember { MutableInteractionSource() }
                        val togglePressed by toggleInteraction.collectIsPressedAsState()
                        val toggleScale by animateFloatAsState(
                            targetValue = if (togglePressed) 0.96f else 1f,
                            animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
                            label = "expand_history_scale"
                        )
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showAllHistoryDays = !showAllHistoryDays
                            },
                            interactionSource = toggleInteraction,
                            shape = CircleShape,
                            color = if (isDark) ObsidianDarkSurface else Color(0xFFEAF1F3),
                            border = BorderStroke(
                                1.dp,
                                if (isDark) ApricotAccent.copy(alpha = 0.34f) else PetrolDeep.copy(alpha = 0.18f)
                            ),
                            modifier = Modifier
                                .scale(toggleScale)
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("market_toggle_all_daily_history")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Text(
                                    text = if (showAllHistoryDays) {
                                        "Mostrar últimos 10 días"
                                    } else {
                                        "Ver los ${reversedAll.size} días del período"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDark) ApricotBright else PetrolDeep
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = if (showAllHistoryDays) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    tint = if (isDark) ApricotBright else PetrolDeep,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }
}
