package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.MoneyFormatter
import com.example.domain.model.Currency
import com.example.domain.model.MarketRateAsset
import com.example.domain.model.NumberFormatStyle
import com.example.ui.theme.ApricotAccent
import com.example.ui.theme.ApricotBright
import com.example.ui.theme.ApricotDeep
import com.example.ui.theme.BcvAccent
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.KambioRadius
import com.example.ui.theme.KambioSpacing
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.PeachCream
import com.example.ui.theme.PeachDarkTint
import com.example.ui.theme.PetrolDeep
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.PureWhite
import com.example.ui.theme.UsdtAccent
import com.example.ui.viewmodel.BcvUsdtComparison
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Elevated instant BCV vs USDT spread comparator dialog ("Brecha cambiaria").
 * Lets users compare any USD amount across both rates side-by-side, inspect the
 * exact spread in bolívares & percentage, copy clean Pago Móvil amounts, and toggle
 * decimal inclusion for Pago Móvil copy.
 */
@Composable
fun BcvUsdtComparatorDialog(
    initialComparison: BcvUsdtComparison,
    style: NumberFormatStyle,
    decimals: Int,
    pagoMovilIncludeDecimals: Boolean,
    onTogglePagoMovilDecimals: (Boolean) -> Unit,
    onCopyPagoMovilAmount: (BigDecimal, String) -> Unit,
    onSelectRateCurrency: (Currency) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current

    var activeUsd by remember(initialComparison.baseUsdAmount) {
        mutableStateOf(initialComparison.baseUsdAmount)
    }

    val bcvRate = initialComparison.bcvUnitRate
    val usdtRate = initialComparison.usdtUnitRate
    val bcvTotal = remember(activeUsd, bcvRate) { activeUsd.multiply(bcvRate).setScale(2, RoundingMode.HALF_UP) }
    val usdtTotal = remember(activeUsd, usdtRate) { activeUsd.multiply(usdtRate).setScale(2, RoundingMode.HALF_UP) }
    val diffVes = remember(bcvTotal, usdtTotal) { usdtTotal.subtract(bcvTotal) }
    val diffUsdAtBcv = remember(diffVes, bcvRate) {
        if (bcvRate > BigDecimal.ZERO) diffVes.divide(bcvRate, 2, RoundingMode.HALF_UP) else BigDecimal.ZERO
    }
    val spreadPct = initialComparison.spreadPercent
    val isPositiveSpread = spreadPct >= BigDecimal.ZERO
    val spreadSign = if (isPositiveSpread) "+" else ""
    val spreadColor = if (spreadPct.abs() >= BigDecimal("10")) CoralAccent else if (isDark) ApricotBright else ApricotDeep

    val formattedBaseUsd = MoneyFormatter.formatNumber(activeUsd, style, 2)
    val bcvRatio = remember(bcvTotal, usdtTotal) {
        val maxVal = bcvTotal.max(usdtTotal)
        if (maxVal > BigDecimal.ZERO) {
            bcvTotal.divide(maxVal, 4, RoundingMode.HALF_UP).toFloat().coerceIn(0.15f, 1f)
        } else {
            1f
        }
    }

    AppElevatedDialog(
        title = "Comparador BCV vs USDT",
        subtitle = "Brecha en vivo para $formattedBaseUsd USD",
        headerIcon = Icons.AutoMirrored.Filled.CompareArrows,
        headerAccent = ApricotAccent,
        dismissText = "Cerrar",
        showCloseIcon = true,
        onDismiss = onDismiss
    ) {
        // Quick USD comparison presets
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(KambioSpacing.Small)
        ) {
            listOf("1", "10", "20", "50", "100").forEach { preset ->
                val presetVal = BigDecimal(preset)
                val selected = activeUsd.compareTo(presetVal) == 0
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        activeUsd = presetVal
                    },
                    shape = CircleShape,
                    color = if (selected) ApricotAccent else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(
                        1.dp,
                        if (selected) ApricotAccent else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("comparator_preset_$preset")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "$$preset",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) PureWhite else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Side-by-side diffused BCV vs USDT cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
        ) {
            ComparatorRateTile(
                title = "Tasa BCV",
                asset = MarketRateAsset.BCV,
                accentColor = BcvAccent,
                totalText = "${MoneyFormatter.formatNumber(bcvTotal, style, decimals)} Bs",
                unitRateText = "${MoneyFormatter.formatNumber(bcvRate, style, 2)} Bs/$",
                onCopyPagoMovil = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onCopyPagoMovilAmount(bcvTotal, "BCV")
                },
                onUseInCalculator = {
                    onSelectRateCurrency(Currency.USD)
                    onDismiss()
                },
                testTag = "comparator_copy_bcv",
                modifier = Modifier.weight(1f)
            )
            ComparatorRateTile(
                title = "Tasa USDT",
                asset = MarketRateAsset.USDT,
                accentColor = UsdtAccent,
                totalText = "${MoneyFormatter.formatNumber(usdtTotal, style, decimals)} Bs",
                unitRateText = "${MoneyFormatter.formatNumber(usdtRate, style, 2)} Bs/$",
                onCopyPagoMovil = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onCopyPagoMovilAmount(usdtTotal, "USDT")
                },
                onUseInCalculator = {
                    onSelectRateCurrency(Currency.USDT)
                    onDismiss()
                },
                testTag = "comparator_copy_usdt",
                modifier = Modifier.weight(1f)
            )
        }

        // Spread / Brecha summary card
        Surface(
            shape = KambioRadius.SubCardShape,
            color = if (isDark) PeachDarkTint else PeachCream.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, spreadColor.copy(alpha = 0.42f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("comparator_spread_card")
        ) {
            Column(
                modifier = Modifier.padding(KambioSpacing.CardPadding),
                verticalArrangement = Arrangement.spacedBy(KambioSpacing.Small)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Diferencia (brecha)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$spreadSign${MoneyFormatter.formatNumber(diffVes, style, decimals)} Bs",
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = spreadColor.copy(alpha = if (isDark) 0.24f else 0.16f),
                        border = BorderStroke(1.dp, spreadColor.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = "$spreadSign${MoneyFormatter.formatNumber(spreadPct, style, 2)}%",
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                            fontWeight = FontWeight.Bold,
                            color = spreadColor,
                            modifier = Modifier.padding(horizontal = KambioSpacing.Medium, vertical = KambioSpacing.Micro)
                        )
                    }
                }

                // Visual comparative bar (BCV portion vs full USDT)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(UsdtAccent.copy(alpha = if (isDark) 0.35f else 0.28f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(bcvRatio)
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(Brush.horizontalGradient(listOf(BcvAccent, Color(0xFF34B3A0))))
                    )
                }

                Text(
                    text = "Equivale a $spreadSign$${MoneyFormatter.formatNumber(diffUsdAtBcv.abs(), style, 2)} a tasa BCV por cada $$formattedBaseUsd.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

        // Pago Móvil copy decimals preference toggle (unified Kambio Switch!)
        val previewPagoMovil = MoneyFormatter.formatForPagoMovil(
            value = bcvTotal,
            style = style,
            includeDecimals = pagoMovilIncludeDecimals
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = KambioSpacing.Medium),
                verticalArrangement = Arrangement.spacedBy(KambioSpacing.Micro)
            ) {
                Text(
                    text = "Decimales en Pago Móvil",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Al copiar se pegará: $previewPagoMovil",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            LiquidDropletToggle(
                checked = pagoMovilIncludeDecimals,
                onCheckedChange = onTogglePagoMovilDecimals,
                modifier = Modifier.testTag("comparator_pagomovil_decimals_toggle")
            )
        }
    }
}

@Composable
private fun ComparatorRateTile(
    title: String,
    asset: MarketRateAsset,
    accentColor: Color,
    totalText: String,
    unitRateText: String,
    onCopyPagoMovil: () -> Unit,
    onUseInCalculator: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val shape = KambioRadius.SubCardShape

    Surface(
        onClick = onUseInCalculator,
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, accentColor.copy(alpha = if (isDark) 0.45f else 0.36f)),
        modifier = modifier
            .clip(shape)
            .background(
                if (isDark) Color(0xFF152E39) else Color(0xFFF3F8FA)
            )
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = if (isDark) 0.32f else 0.20f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.18f, size.height * 0.16f),
                        radius = size.width * 0.92f
                    )
                )
            }
    ) {
        Column(
            modifier = Modifier.padding(KambioSpacing.Medium),
            verticalArrangement = Arrangement.spacedBy(KambioSpacing.Small)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(KambioSpacing.Small)
            ) {
                MarketAssetCircleBadge(asset = asset, size = 20.dp)
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            AutoSizeMoneyText(
                text = totalText,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                maxFontSize = 18.sp,
                minFontSize = 12.sp,
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = unitRateText,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Surface(
                onClick = onCopyPagoMovil,
                shape = CircleShape,
                color = accentColor.copy(alpha = if (isDark) 0.24f else 0.16f),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.48f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag(testTag)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = null,
                        tint = if (isDark) PureWhite else PetrolDeep,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Pago Móvil",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) PureWhite else PetrolDeep,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
