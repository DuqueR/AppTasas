package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
import com.example.service.RateNotificationManager
import com.example.ui.components.AutoSizeMoneyText
import com.example.ui.components.InteractiveRateLineChart
import com.example.ui.components.MarketAssetCircleBadge
import com.example.ui.components.MiniSparkline
import com.example.ui.components.ShareCardPayload
import com.example.ui.components.ShareHelper
import com.example.ui.components.accentColor
import com.example.ui.theme.ApricotAccent
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.ObsidianDarkElevated
import com.example.ui.theme.ObsidianDarkSurface
import com.example.ui.theme.PetrolDarker
import com.example.ui.theme.PetrolDeep
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.PureWhite
import com.example.ui.theme.TurquoisePrimary
import com.example.ui.theme.WarmShadowColor
import com.example.ui.viewmodel.AssetMarketSummary
import com.example.ui.viewmodel.MarketUiState
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketRatesScreen(
    state: MarketUiState,
    onSelectAsset: (MarketRateAsset) -> Unit,
    onSelectPeriod: (ChartPeriod) -> Unit,
    onRefresh: () -> Unit,
    onTogglePriceAlerts: (Boolean) -> Unit,
    onBuildShareText: () -> String,
    onConvertWithAsset: (Currency, Currency) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val style = state.preferences.numberFormatStyle
    val decimals = state.preferences.decimalPlaces
    val asset = state.selectedAsset
    val accent = asset.accentColor()

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onTogglePriceAlerts(granted)
    }

    var scrubbedIndex by remember(asset, state.selectedPeriod) { mutableStateOf<Int?>(null) }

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
                        tint = if (state.preferences.priceAlertsEnabled) TurquoisePrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = {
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
                        contentDescription = "Compartir imagen de tasas"
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    enabled = !state.isRefreshing,
                    modifier = Modifier.testTag("market_refresh_button")
                ) {
                    if (state.isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = TurquoisePrimary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Actualizar mercado",
                            tint = TurquoisePrimary
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                scrolledContainerColor = MaterialTheme.colorScheme.surface
            )
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Clean Google Finance Asset Switcher
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(MarketRateAsset.entries) { item ->
                        val selected = item == asset
                        val itemAccent = item.accentColor()
                        Surface(
                            onClick = { onSelectAsset(item) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) itemAccent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (selected) itemAccent else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("market_asset_tab_${item.id.lowercase()}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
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

            // 2. Signature Deep Petrol Teal Hero Chart Card (with concentric watermark rings)
            item {
                val heroShape = RoundedCornerShape(28.dp)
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

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(shadowMod)
                        .clip(heroShape)
                        .background(heroBgBrush)
                        .drawBehind {
                            val ringCenter = Offset(size.width * 0.90f, size.height * 0.10f)
                            drawCircle(
                                color = PureWhite.copy(alpha = 0.06f),
                                radius = size.width * 0.34f,
                                center = ringCenter,
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx())
                            )
                            drawCircle(
                                color = PureWhite.copy(alpha = 0.04f),
                                radius = size.width * 0.20f,
                                center = ringCenter,
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2.dp.toPx())
                            )
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        ApricotAccent.copy(alpha = 0.16f),
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width * 0.85f, size.height * 0.10f),
                                    radius = size.width * 0.65f
                                ),
                                radius = size.width * 0.65f,
                                center = Offset(size.width * 0.85f, size.height * 0.10f)
                            )
                        }
                        .border(width = 1.1.dp, brush = heroRimBrush, shape = heroShape)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Price + Delta Header (crisp PureWhite on Deep Petrol)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = asset.fullTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PureWhite.copy(alpha = 0.74f)
                                )
                                if (state.visiblePoints.size >= 2) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = deltaColor.copy(alpha = 0.22f)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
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

                            val formattedHeadline = when {
                                !hasHeadlineValue -> "—"
                                asset == MarketRateAsset.BTC -> "$${MoneyFormatter.formatNumber(headlineValue, style, 2)} USD"
                                else -> "${MoneyFormatter.formatNumber(headlineValue, style, decimals)} Bs"
                            }

                            AutoSizeMoneyText(
                                text = formattedHeadline,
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
                                    color = if (displayedPoint != null) ApricotAccent else PureWhite.copy(alpha = 0.72f)
                                )
                            }
                        }

                        // Real Historical Chart OR Honest Empty State (Zero Synthetic Curves!)
                        if (state.visiblePoints.size >= 2) {
                            InteractiveRateLineChart(
                                points = state.visiblePoints,
                                accentColor = ApricotAccent,
                                gridColor = PureWhite.copy(alpha = 0.55f),
                                selectedIndex = scrubbedIndex,
                                onSelectIndex = { scrubbedIndex = it },
                                style = style,
                                onDarkHero = true,
                                modifier = Modifier.testTag("market_interactive_chart")
                            )
                        } else {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = PureWhite.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.14f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp)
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

                        // Timeframe Segmented Selector (7D / 15D / 30D / 90D) — Reference Apricot Pill on Petrol
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(PureWhite.copy(alpha = 0.10f))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ChartPeriod.entries.forEach { period ->
                                val selected = period == state.selectedPeriod
                                Surface(
                                    onClick = { onSelectPeriod(period) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) ApricotAccent else Color.Transparent,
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
                                            color = if (selected) PureWhite else PureWhite.copy(alpha = 0.76f)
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

                        // Signature Warm Apricot Pill CTA ("Set Reminder" aesthetic on Petrol card)
                        Button(
                            onClick = { onConvertWithAsset(asset.sourceCurrency, asset.targetCurrency) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ApricotAccent,
                                contentColor = PureWhite
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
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

            // 3. Brecha Cambiaria BCV vs USDT Card (Only when both real values exist)
            if (state.rates.usdToVes > BigDecimal.ZERO && state.rates.usdtToVes > BigDecimal.ZERO) {
                item {
                    val spreadPct = state.rates.bcvUsdtSpreadPercent
                    val spreadBs = state.rates.bcvUsdtDiffVes
                    val spreadProgress = (spreadPct.toFloat().coerceAtLeast(0f) / 30f).coerceIn(0.05f, 1f)

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("market_spread_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.tertiaryContainer
                                ) {
                                    Text(
                                        text = "${MoneyFormatter.formatNumber(spreadPct, style, 2)}%",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = CoralAccent,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            LinearProgressIndicator(
                                progress = { spreadProgress },
                                color = CoralAccent,
                                trackColor = TurquoisePrimary.copy(alpha = 0.25f),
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
                                    color = TurquoisePrimary,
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

            // 4. All Live Assets Overview Cards with Mini Sparklines
            item {
                Text(
                    text = "Todas las referencias",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            items(state.assetSummaries, key = { it.asset.id }) { summary ->
                MarketAssetSummaryCard(
                    summary = summary,
                    style = style,
                    isSelected = summary.asset == asset,
                    onClick = { onSelectAsset(summary.asset) }
                )
            }

            // 5. Real Daily History Table
            if (state.visiblePoints.isNotEmpty()) {
                item {
                    Text(
                        text = "Historial diario · ${asset.shortTitle}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                val reversedPoints = state.visiblePoints.reversed().take(14)
                items(reversedPoints.indices.toList(), key = { idx -> "${asset.id}_${reversedPoints[idx].dateIso}" }) { idx ->
                    val currentPt = reversedPoints[idx]
                    val prevPt = reversedPoints.getOrNull(idx + 1)
                    val dayDelta = if (prevPt != null && prevPt.value > BigDecimal.ZERO) {
                        currentPt.value.subtract(prevPt.value)
                    } else {
                        BigDecimal.ZERO
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = currentPt.dateLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = currentPt.dateIso,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (dayDelta.compareTo(BigDecimal.ZERO) != 0) {
                                    val up = dayDelta > BigDecimal.ZERO
                                    Text(
                                        text = "${if (up) "+" else ""}${MoneyFormatter.formatNumber(dayDelta, style, 2)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (up) PositiveGreen else CoralAccent
                                    )
                                }
                                Text(
                                    text = "${MoneyFormatter.formatNumber(currentPt.value, style, 2)} ${asset.unitSuffix}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PeriodStatCard(
    label: String,
    value: String,
    suffix: String,
    onDarkHero: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (onDarkHero) PureWhite.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        border = if (onDarkHero) BorderStroke(1.dp, PureWhite.copy(alpha = 0.14f)) else null,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (onDarkHero) PureWhite.copy(alpha = 0.70f) else MaterialTheme.colorScheme.onSurfaceVariant
            )
            AutoSizeMoneyText(
                text = "$value $suffix",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (onDarkHero) PureWhite else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Start,
                maxFontSize = 14.sp,
                minFontSize = 11.sp,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun MarketAssetSummaryCard(
    summary: AssetMarketSummary,
    style: NumberFormatStyle,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = summary.asset.accentColor()
    val hasVal = summary.currentValue > BigDecimal.ZERO
    val isUp = summary.changePercent7d >= BigDecimal.ZERO
    val deltaColor = if (isUp) PositiveGreen else CoralAccent

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("market_summary_card_${summary.asset.id.lowercase()}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MarketAssetCircleBadge(
                asset = summary.asset,
                size = 40.dp
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = summary.asset.shortTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = summary.secondaryCaption,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (summary.sparklineValues.size >= 2) {
                MiniSparkline(
                    values = summary.sparklineValues,
                    lineColor = accent,
                    modifier = Modifier
                        .width(56.dp)
                        .height(28.dp)
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                val formatted = when {
                    !hasVal -> "—"
                    summary.asset == MarketRateAsset.BTC -> "$${MoneyFormatter.formatNumber(summary.currentValue, style, 2)}"
                    else -> "${MoneyFormatter.formatNumber(summary.currentValue, style, 2)} Bs"
                }
                Text(
                    text = formatted,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                if (summary.sparklineValues.size >= 2) {
                    Text(
                        text = "${if (isUp) "+" else ""}${MoneyFormatter.formatNumber(summary.changePercent7d, style, 2)}%",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = deltaColor
                    )
                }
            }
        }
    }
}
