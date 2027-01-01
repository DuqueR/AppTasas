package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.MoneyFormatter
import com.example.domain.model.ExchangeRates
import com.example.domain.model.NumberFormatStyle
import com.example.ui.components.KambioAnimatedValue
import com.example.ui.components.KambioEditorialEntrance
import com.example.ui.theme.AdaptiveTealAccentDark
import com.example.ui.theme.ApricotAccent
import com.example.ui.theme.ApricotBright
import com.example.ui.theme.ApricotDeep
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.EuroAccent
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.KambioRadius
import com.example.ui.theme.KambioSpacing
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalKambioAdaptive
import com.example.ui.theme.PeachCream
import com.example.ui.theme.PeachDarkTint
import com.example.ui.theme.PetrolDarker
import com.example.ui.theme.PetrolDeep
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.PureWhite
import com.example.ui.theme.WarmShadowColor
import java.math.BigDecimal
import java.math.RoundingMode

private data class BentoToolItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val detailHint: String,
    val icon: ImageVector,
    val accent: Color,
    val useWarmTint: Boolean,
    val badgeCount: Int = 0,
    val testTag: String,
    val onClick: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsHubScreen(
    rates: ExchangeRates,
    numberFormatStyle: NumberFormatStyle,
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
    val adaptive = LocalKambioAdaptive.current
    val gridColumns = adaptive.bentoGridColumns

    val tools = remember(
        isDark,
        activeTargetAlertsCount,
        onOpenMixedPayment,
        onOpenBillSplitter,
        onOpenTargetAlerts,
        onOpenChangeCalculator,
        onOpenOcrScanner,
        onOpenShoppingList
    ) {
        listOf(
            BentoToolItem(
                id = "mixed_payment",
                title = "Pagos Mixtos",
                subtitle = "Combina USD y Bs en caja",
                detailHint = "Calcula el saldo restante exacto entre efectivo y Pago Móvil.",
                icon = Icons.Default.AccountBalanceWallet,
                accent = if (isDark) ApricotBright else ApricotDeep,
                useWarmTint = true,
                testTag = "tools_hub_mixed_payment",
                onClick = onOpenMixedPayment
            ),
            BentoToolItem(
                id = "change_calc",
                title = "Calcular Vuelto",
                subtitle = "Efectivo y divisas al instante",
                detailHint = "Ingresa billetes recibidos y obtén el vuelto en USD o Bs.",
                icon = Icons.Default.Payments,
                accent = if (isDark) AdaptiveTealAccentDark else PetrolDeep,
                useWarmTint = false,
                testTag = "tools_hub_change_calc",
                onClick = onOpenChangeCalculator
            ),
            BentoToolItem(
                id = "bill_splitter",
                title = "Divisor de Cuentas",
                subtitle = "Gastos en grupo y propina",
                detailHint = "Divide consumos iguales o personalizados entre amigos.",
                icon = Icons.Default.Groups,
                accent = PositiveGreen,
                useWarmTint = false,
                testTag = "tools_hub_bill_splitter",
                onClick = onOpenBillSplitter
            ),
            BentoToolItem(
                id = "target_alerts",
                title = "Alertas de Precio",
                subtitle = if (activeTargetAlertsCount > 0) {
                    "$activeTargetAlertsCount ${if (activeTargetAlertsCount == 1) "alerta activa" else "alertas activas"}"
                } else {
                    "Avisos por tasa objetivo"
                },
                detailHint = "Recibe alertas automáticas cuando BCV, USDT o Euro crucen tu meta.",
                icon = Icons.Default.NotificationsActive,
                accent = CoralAccent,
                useWarmTint = true,
                badgeCount = activeTargetAlertsCount,
                testTag = "tools_hub_target_alerts",
                onClick = onOpenTargetAlerts
            ),
            BentoToolItem(
                id = "ocr_scanner",
                title = "Escáner de Precios",
                subtitle = "Lee etiquetas con cámara",
                detailHint = "Apunta a cualquier precio en anaquel para convertirlo sin escribir.",
                icon = Icons.Default.QrCodeScanner,
                accent = EuroAccent,
                useWarmTint = true,
                testTag = "tools_hub_ocr",
                onClick = onOpenOcrScanner
            ),
            BentoToolItem(
                id = "shopping_list",
                title = "Lista de Compras",
                subtitle = "Control de presupuesto",
                detailHint = "Suma artículos en USD o Bs y controla tu límite de gasto.",
                icon = Icons.Default.ShoppingBag,
                accent = PositiveGreen,
                useWarmTint = false,
                testTag = "tools_hub_shopping",
                onClick = onOpenShoppingList
            )
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Herramientas",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "6 utilidades financieras conectadas a tus tasas",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(gridColumns),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = adaptive.maxSingleColumnWidth),
                contentPadding = PaddingValues(
                    start = adaptive.horizontalPadding,
                    end = adaptive.horizontalPadding,
                    top = KambioSpacing.Small,
                    bottom = KambioSpacing.BottomStandard
                ),
                horizontalArrangement = Arrangement.spacedBy(adaptive.paneGap),
                verticalArrangement = Arrangement.spacedBy(adaptive.paneGap)
            ) {
                item(span = { GridItemSpan(gridColumns) }) {
                    KambioEditorialEntrance(index = 0) {
                        ToolsRatesSummaryBanner(
                            rates = rates,
                            style = numberFormatStyle,
                            activeAlertsCount = activeTargetAlertsCount
                        )
                    }
                }

                itemsIndexed(tools, key = { _, item -> item.id }) { index, tool ->
                    KambioEditorialEntrance(index = index + 1) {
                        BentoToolCard(
                            item = tool,
                            showDetailHint = adaptive.isExpanded || adaptive.isMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolsRatesSummaryBanner(
    rates: ExchangeRates,
    style: NumberFormatStyle,
    activeAlertsCount: Int
) {
    val hasBcv = rates.usdToVes > BigDecimal.ZERO
    val hasUsdt = rates.usdtToVes > BigDecimal.ZERO
    val spreadPct = if (hasBcv && hasUsdt) {
        rates.usdtToVes.subtract(rates.usdToVes)
            .multiply(BigDecimal(100))
            .divide(rates.usdToVes, 2, RoundingMode.HALF_UP)
    } else null

    val bcvFormatted = if (hasBcv) "${MoneyFormatter.formatNumber(rates.usdToVes, style, 2)} Bs" else "—"
    val usdtFormatted = if (hasUsdt) "${MoneyFormatter.formatNumber(rates.usdtToVes, style, 2)} Bs" else "—"
    val spreadFormatted = spreadPct?.let { "${MoneyFormatter.formatNumber(it, style, 2)}%" } ?: "—"

    Surface(
        shape = KambioRadius.CardShape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(KambioRadius.CardShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(PetrolDeep, PetrolDarker)
                )
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = KambioSpacing.CardPadding, vertical = KambioSpacing.Medium),
            horizontalArrangement = Arrangement.spacedBy(KambioSpacing.Medium),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BannerRatePill(
                label = "BCV",
                value = bcvFormatted,
                accent = ApricotBright,
                modifier = Modifier.weight(1f)
            )
            BannerRatePill(
                label = "USDT",
                value = usdtFormatted,
                accent = PositiveGreen,
                modifier = Modifier.weight(1f)
            )
            BannerRatePill(
                label = if (spreadPct != null) "Brecha" else "Alertas",
                value = if (spreadPct != null) spreadFormatted else "$activeAlertsCount",
                accent = if (spreadPct != null) PeachCream else CoralAccent,
                modifier = Modifier.weight(0.85f)
            )
        }
    }
}

@Composable
private fun BannerRatePill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accent.copy(alpha = 0.92f),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        KambioAnimatedValue(targetValue = value) { animatedValue ->
            Text(
                text = animatedValue,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = PureWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BentoToolCard(
    item: BentoToolItem,
    showDetailHint: Boolean,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "bento_tool_card_scale"
    )

    val shape = KambioRadius.CardShape
    val bgBrush = when {
        isDark && item.useWarmTint -> Brush.linearGradient(listOf(PeachDarkTint, Color(0xFF1F2B32)))
        isDark -> Brush.linearGradient(listOf(Color(0xFF1E3A48), Color(0xFF162C37)))
        item.useWarmTint -> Brush.linearGradient(listOf(PeachCream, PureWhite))
        else -> Brush.linearGradient(listOf(PureWhite, Color(0xFFF3F8F9)))
    }
    val borderColor = when {
        pressed -> item.accent
        isDark -> Color.White.copy(alpha = 0.12f)
        item.useWarmTint -> ApricotAccent.copy(alpha = 0.28f)
        else -> PetrolDeep.copy(alpha = 0.12f)
    }

    Surface(
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (showDetailHint) 148.dp else 132.dp)
            .scale(scale)
            .shadow(
                elevation = if (isDark) 4.dp else 6.dp,
                shape = shape,
                ambientColor = if (isDark) Color.Black.copy(alpha = 0.35f) else WarmShadowColor,
                spotColor = if (isDark) Color.Black.copy(alpha = 0.35f) else WarmShadowColor
            )
            .clip(shape)
            .background(bgBrush)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    item.onClick()
                }
            )
            .testTag(item.testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(KambioSpacing.CardPadding),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(KambioRadius.InputShape)
                        .background(item.accent.copy(alpha = if (isDark) 0.24f else 0.14f))
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = item.accent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                if (item.badgeCount > 0) {
                    Surface(
                        shape = CircleShape,
                        color = item.accent
                    ) {
                        Text(
                            text = "${item.badgeCount}",
                            color = PureWhite,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(Modifier.height(KambioSpacing.Medium))

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (showDetailHint) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = item.detailHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.80f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
