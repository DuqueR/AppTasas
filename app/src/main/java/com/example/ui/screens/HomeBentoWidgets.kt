package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.repository.HistoryOperation
import com.example.domain.MoneyFormatter
import com.example.domain.model.MarketRateAsset
import com.example.domain.model.NumberFormatStyle
import com.example.ui.components.MarketAssetCircleBadge
import com.example.ui.components.MiniSparkline
import com.example.ui.components.accentColor
import com.example.ui.theme.AdaptiveTealAccentDark
import com.example.ui.theme.ApricotAccent
import com.example.ui.theme.ApricotBright
import com.example.ui.theme.ApricotDeep
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.EuroAccent
import com.example.ui.theme.KambioRadius
import com.example.ui.theme.KambioSpacing
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.ObsidianDarkElevated
import com.example.ui.theme.PeachCream
import com.example.ui.theme.PeachDarkTint
import com.example.ui.theme.PetrolDeep
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.PureWhite
import com.example.ui.viewmodel.AssetMarketSummary
import com.example.ui.viewmodel.BcvUsdtComparison
import java.math.BigDecimal

/**
 * Propuesta C Bento widgets for Expanded (>= 840dp) HomeScreen:
 * - Spread & Last Operation 2-tile row
 * - 2x2 Live Market Watchlist grid (all 4 assets visible simultaneously)
 * - Quick amount chips + Save / Pago Movil action strip
 * - Compact 3x2 Inline Tools Bento Grid
 */

@Composable
internal fun HomeBentoSpreadAndRecentRow(
    comparison: BcvUsdtComparison?,
    latestOperation: HistoryOperation?,
    style: NumberFormatStyle,
    onOpenComparator: () -> Unit,
    onRepeatOperation: (HistoryOperation) -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current
    val surfaceBg = if (isDark) ObsidianDarkElevated else PureWhite
    val borderCol = if (isDark) Color.White.copy(alpha = 0.12f) else PetrolDeep.copy(alpha = 0.12f)

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(KambioSpacing.Medium)
    ) {
        // Tile 1: Brecha BCV vs USDT
        Surface(
            shape = KambioRadius.SubCardShape,
            color = if (isDark) PeachDarkTint else PeachCream.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, ApricotAccent.copy(alpha = if (isDark) 0.35f else 0.30f)),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 66.dp)
                .clip(KambioRadius.SubCardShape)
                .clickable(
                    enabled = comparison != null,
                    role = Role.Button,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenComparator()
                    }
                )
                .testTag("home_bento_spread_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = KambioSpacing.Medium, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(KambioRadius.InputShape)
                        .background(ApricotAccent.copy(alpha = 0.22f))
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.CompareArrows,
                        contentDescription = null,
                        tint = if (isDark) ApricotBright else ApricotDeep,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Brecha BCV / USDT",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = comparison?.let {
                            "${MoneyFormatter.formatNumber(it.spreadPercent, style, 2)}% · ${MoneyFormatter.formatNumber(it.differenceVes, style, 2)} Bs"
                        } ?: "Sin brecha activa",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Tile 2: Última operación repetible
        Surface(
            shape = KambioRadius.SubCardShape,
            color = surfaceBg,
            border = BorderStroke(1.dp, borderCol),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 66.dp)
                .clip(KambioRadius.SubCardShape)
                .clickable(
                    role = Role.Button,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (latestOperation != null) onRepeatOperation(latestOperation) else onOpenHistory()
                    }
                )
                .testTag("home_bento_recent_op_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = KambioSpacing.Medium, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(KambioRadius.InputShape)
                        .background((if (isDark) AdaptiveTealAccentDark else PetrolDeep).copy(alpha = 0.16f))
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = if (isDark) AdaptiveTealAccentDark else PetrolDeep,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (latestOperation != null) "Repetir última" else "Historial",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = latestOperation?.let {
                            "${MoneyFormatter.formatNumber(it.sourceAmount, style, 2)} ${it.sourceCurrency.shortLabel} → ${it.targetCurrency.shortLabel}"
                        } ?: "Ver operaciones",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
internal fun HomeBentoMarketGrid(
    tickers: List<AssetMarketSummary>,
    style: NumberFormatStyle,
    onClickAsset: (MarketRateAsset) -> Unit,
    modifier: Modifier = Modifier
) {
    if (tickers.isEmpty()) return
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current
    val rows = tickers.take(4).chunked(2)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(KambioSpacing.Small)
    ) {
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(KambioSpacing.Medium)
            ) {
                rowItems.forEach { summary ->
                    val accent = summary.asset.accentColor()
                    val positive = summary.changePercent7d >= BigDecimal.ZERO
                    val deltaColor = if (positive) PositiveGreen else CoralAccent
                    val valueText = if (summary.currentValue > BigDecimal.ZERO) {
                        val unit = if (summary.asset == MarketRateAsset.BTC) "USD" else "Bs"
                        val dec = if (summary.asset == MarketRateAsset.BTC) 0 else 2
                        "${MoneyFormatter.formatNumber(summary.currentValue, style, dec)} $unit"
                    } else "—"

                    Surface(
                        shape = KambioRadius.SubCardShape,
                        color = if (isDark) ObsidianDarkElevated else PureWhite,
                        border = BorderStroke(
                            1.dp,
                            if (isDark) Color.White.copy(alpha = 0.10f) else PetrolDeep.copy(alpha = 0.10f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 66.dp)
                            .clip(KambioRadius.SubCardShape)
                            .clickable(
                                role = Role.Button,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onClickAsset(summary.asset)
                                }
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = KambioSpacing.Medium, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MarketAssetCircleBadge(
                                asset = summary.asset,
                                size = 30.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = summary.asset.shortTitle,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "${if (positive) "+" else ""}${MoneyFormatter.formatNumber(summary.changePercent7d, style, 1)}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = deltaColor,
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
                                    lineColor = accent,
                                    modifier = Modifier
                                        .width(42.dp)
                                        .height(22.dp)
                                )
                            }
                        }
                    }
                }
                if (rowItems.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
internal fun HomeBentoQuickAmountsAndActions(
    pagoMovilBsAmount: BigDecimal?,
    pagoMovilCopiedFeedback: Boolean,
    hasRealRates: Boolean,
    onQuickAmount: (String) -> Unit,
    onSaveOperation: () -> Unit,
    onCopyPagoMovil: (BigDecimal) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current
    val amounts = listOf("5", "10", "20", "50", "100")

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(KambioSpacing.Small)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            amounts.forEach { amt ->
                Surface(
                    shape = CircleShape,
                    color = if (isDark) Color(0xFF1F3E4E) else Color(0xFFF3F6F7),
                    border = BorderStroke(
                        1.dp,
                        if (isDark) Color.White.copy(alpha = 0.12f) else PetrolDeep.copy(alpha = 0.12f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable(
                            role = Role.Button,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onQuickAmount(amt)
                            }
                        )
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        Text(
                            text = amt,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(KambioSpacing.Small)
        ) {
            Surface(
                shape = CircleShape,
                color = if (isDark) Color(0xFF1F3E4E) else Color(0xFFEEF3F5),
                border = BorderStroke(1.dp, PetrolDeep.copy(alpha = 0.22f)),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .clickable(
                        enabled = hasRealRates,
                        role = Role.Button,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSaveOperation()
                        }
                    )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.BookmarkBorder,
                        contentDescription = null,
                        tint = if (isDark) AdaptiveTealAccentDark else PetrolDeep,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Guardar",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = if (pagoMovilCopiedFeedback) PositiveGreen else ApricotAccent,
                modifier = Modifier
                    .weight(1.25f)
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .clickable(
                        enabled = hasRealRates && pagoMovilBsAmount != null,
                        role = Role.Button,
                        onClick = {
                            pagoMovilBsAmount?.let(onCopyPagoMovil)
                        }
                    )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = if (pagoMovilCopiedFeedback) Icons.Default.Check else Icons.Default.ContentCopy,
                        contentDescription = null,
                        tint = PureWhite,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (pagoMovilCopiedFeedback) "Copiado" else "Pago Móvil",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
internal fun HomeBentoQuickToolsStrip(
    activeTargetAlertsCount: Int,
    onOpenMixedPayment: () -> Unit,
    onOpenBillSplitter: () -> Unit,
    onOpenTargetAlerts: () -> Unit,
    onOpenChangeCalculator: () -> Unit,
    onOpenOcrScanner: () -> Unit,
    onOpenShoppingList: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current

    data class QuickToolChip(
        val label: String,
        val icon: ImageVector,
        val accent: Color,
        val badge: Int = 0,
        val onClick: () -> Unit
    )

    val row1 = listOf(
        QuickToolChip("Mixtos", Icons.Default.AccountBalanceWallet, if (isDark) ApricotBright else ApricotDeep, onClick = onOpenMixedPayment),
        QuickToolChip("Divisor", Icons.Default.Groups, PositiveGreen, onClick = onOpenBillSplitter),
        QuickToolChip("Alertas", Icons.Default.NotificationsActive, CoralAccent, badge = activeTargetAlertsCount, onClick = onOpenTargetAlerts)
    )
    val row2 = listOf(
        QuickToolChip("Vuelto", Icons.Default.Payments, if (isDark) AdaptiveTealAccentDark else PetrolDeep, onClick = onOpenChangeCalculator),
        QuickToolChip("Escáner", Icons.Default.QrCodeScanner, EuroAccent, onClick = onOpenOcrScanner),
        QuickToolChip("Lista", Icons.Default.ShoppingBag, PositiveGreen, onClick = onOpenShoppingList)
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(KambioSpacing.Small)
    ) {
        listOf(row1, row2).forEach { items ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(KambioSpacing.Small)
            ) {
                items.forEach { chip ->
                    Surface(
                        shape = KambioRadius.InputShape,
                        color = if (isDark) ObsidianDarkElevated else PureWhite,
                        border = BorderStroke(
                            1.dp,
                            if (isDark) Color.White.copy(alpha = 0.10f) else PetrolDeep.copy(alpha = 0.10f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(KambioRadius.InputShape)
                            .clickable(
                                role = Role.Button,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    chip.onClick()
                                }
                            )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            Box(contentAlignment = Alignment.TopEnd) {
                                Icon(
                                    imageVector = chip.icon,
                                    contentDescription = null,
                                    tint = chip.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                if (chip.badge > 0) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(CoralAccent)
                                    )
                                }
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = chip.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
