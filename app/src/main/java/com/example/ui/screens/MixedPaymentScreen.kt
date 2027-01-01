package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.MixedPaymentResult
import com.example.domain.MixedRateOption
import com.example.domain.MoneyFormatter
import com.example.domain.model.Currency
import com.example.domain.model.NumberFormatStyle
import com.example.ui.components.AppElevatedSnackbarHost
import com.example.ui.components.AutoSizeMoneyText
import com.example.ui.components.CurrencySelectorPill
import com.example.ui.components.KambioSegmentedSwitch
import com.example.ui.components.SegmentedSwitchOption
import com.example.ui.components.ShareHelper
import com.example.ui.theme.ApricotAccent
import com.example.ui.theme.ApricotBright
import com.example.ui.theme.CoralAccent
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
import com.example.ui.viewmodel.MixedPaymentUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MixedPaymentScreen(
    state: MixedPaymentUiState,
    onBack: () -> Unit,
    onTotalChanged: (String) -> Unit,
    onTotalCurrencyChanged: (Currency) -> Unit,
    onUsdPaidChanged: (String) -> Unit,
    onAddUsdBill: (Int) -> Unit,
    onVesPaidChanged: (String) -> Unit,
    onSelectRateOption: (MixedRateOption) -> Unit,
    onClear: () -> Unit,
    onSave: () -> Unit,
    onBuildShareText: () -> String,
    onClearSnackbar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isDark = LocalIsDarkTheme.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val style = state.preferences.numberFormatStyle
    val decimals = state.preferences.decimalPlaces

    var copiedBs by remember { mutableStateOf(false) }

    LaunchedEffect(copiedBs) {
        if (copiedBs) {
            delay(1600)
            copiedBs = false
        }
    }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            onClearSnackbar()
        }
    }

    val adaptive = LocalKambioAdaptive.current

    val heroCard: @Composable () -> Unit = {
        MixedPaymentHeroCard(
            result = state.result,
            rateOption = state.rateOption,
            style = style,
            decimals = decimals,
            copiedBs = copiedBs,
            onCopyExactBs = { formattedRawBs ->
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Monto en Bs", formattedRawBs))
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                copiedBs = true
                scope.launch {
                    snackbarHostState.showSnackbar("Copiado $formattedRawBs Bs para Pago Móvil")
                }
            }
        )
    }

    val rateSwitchCard: @Composable () -> Unit = {
        KambioSegmentedSwitch(
            options = MixedRateOption.entries.map { opt ->
                val rateVal = if (opt == MixedRateOption.BCV) state.rates.usdToVes else state.rates.usdtToVes
                val rateStr = if (rateVal > java.math.BigDecimal.ZERO) {
                    "${MoneyFormatter.formatNumber(rateVal, style, 2)} Bs"
                } else {
                    "—"
                }
                SegmentedSwitchOption(
                    value = opt,
                    label = "Tasa ${opt.label}",
                    subtitle = rateStr,
                    testTag = "mixed_rate_${opt.name.lowercase()}"
                )
            },
            selectedValue = state.rateOption,
            onSelect = onSelectRateOption,
            height = 54.dp,
            modifier = Modifier.fillMaxWidth()
        )
    }

    val totalCard: @Composable () -> Unit = {
        Surface(
            shape = KambioRadius.CardShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(KambioSpacing.CardPadding),
                verticalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
            ) {
                Text(
                    text = "1. Total de la compra",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(KambioSpacing.CompactGap),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = state.totalInput,
                        onValueChange = onTotalChanged,
                        singleLine = true,
                        placeholder = { Text("Ej: 45,50") },
                        textStyle = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = KambioRadius.InputShape,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mixed_total_input")
                    )
                    CurrencySelectorPill(
                        selected = state.totalCurrency,
                        currencies = listOf(Currency.USD, Currency.USDT, Currency.EUR, Currency.VES),
                        onSelect = onTotalCurrencyChanged,
                        testTag = "mixed_total_currency"
                    )
                }
            }
        }
    }

    val usdCard: @Composable () -> Unit = {
        Surface(
            shape = KambioRadius.CardShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(KambioSpacing.CardPadding),
                verticalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
            ) {
                Text(
                    text = "2. Abono en efectivo (USD)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = state.usdPaidInput,
                    onValueChange = onUsdPaidChanged,
                    singleLine = true,
                    prefix = {
                        Text(
                            text = "$ ",
                            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                            fontWeight = FontWeight.Bold,
                            color = ApricotAccent
                        )
                    },
                    placeholder = { Text("0,00") },
                    textStyle = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = KambioRadius.InputShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mixed_usd_paid_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(KambioSpacing.CompactGap)
                ) {
                    listOf(1, 5, 10, 20, 50).forEach { bill ->
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onAddUsdBill(bill)
                            },
                            shape = CircleShape,
                            color = if (isDark) PeachDarkTint else PeachCream,
                            border = BorderStroke(1.dp, ApricotAccent.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("mixed_bill_$bill")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "+$$bill",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDark) ApricotBright else PetrolDeep
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val vesCard: @Composable () -> Unit = {
        Surface(
            shape = KambioRadius.CardShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(KambioSpacing.CardPadding),
                verticalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
            ) {
                Text(
                    text = "3. Abono adicional en Bolívares (opcional)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = state.vesPaidInput,
                    onValueChange = onVesPaidChanged,
                    singleLine = true,
                    suffix = {
                        Text(
                            text = "Bs",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    placeholder = { Text("0,00") },
                    textStyle = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = KambioRadius.InputShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mixed_ves_paid_input")
                )
            }
        }
    }

    val actionsRow: @Composable () -> Unit = {
        val hasValidResult = state.result is MixedPaymentResult.RemainingDue ||
            state.result is MixedPaymentResult.Exact ||
            state.result is MixedPaymentResult.Overpaid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
        ) {
            OutlinedButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSave()
                },
                enabled = hasValidResult,
                shape = CircleShape,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
                    .testTag("mixed_save_button")
            ) {
                Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(KambioSpacing.Small))
                Text("Guardar", fontWeight = FontWeight.SemiBold)
            }
            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    ShareHelper.shareText(
                        context = context,
                        text = onBuildShareText(),
                        chooserTitle = "Compartir pago mixto",
                        darkTheme = isDark
                    )
                },
                enabled = hasValidResult,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ApricotAccent,
                    contentColor = PureWhite
                ),
                modifier = Modifier
                    .weight(1.2f)
                    .heightIn(min = 52.dp)
                    .testTag("mixed_share_button")
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(KambioSpacing.Small))
                Text("Compartir", fontWeight = FontWeight.Bold)
            }
        }
    }

    Scaffold(
        snackbarHost = { AppElevatedSnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Pagos Mixtos",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Efectivo USD + Pago Móvil / Punto en Bs",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("mixed_payment_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onClear()
                        },
                        modifier = Modifier.testTag("mixed_payment_clear_button")
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = "Limpiar campos")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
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
                    bottom = KambioSpacing.BottomStandard
                ),
                verticalArrangement = Arrangement.spacedBy(KambioSpacing.SectionGap)
            ) {
                if (adaptive.isExpanded) {
                    // Propuesta C: POS Bento Layout (Left receipt hero + actions | Right rate switch + steps)
                    item(key = "mixed_bento_expanded") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(adaptive.paneGap),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(
                                modifier = Modifier.weight(5f),
                                verticalArrangement = Arrangement.spacedBy(KambioSpacing.SectionGap)
                            ) {
                                heroCard()
                                actionsRow()
                            }
                            Column(
                                modifier = Modifier.weight(7f),
                                verticalArrangement = Arrangement.spacedBy(KambioSpacing.SectionGap)
                            ) {
                                rateSwitchCard()
                                totalCard()
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(adaptive.paneGap),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Box(Modifier.weight(1.15f)) { usdCard() }
                                    Box(Modifier.weight(0.85f)) { vesCard() }
                                }
                            }
                        }
                    }
                } else {
                    item(key = "mixed_hero") { heroCard() }
                    item(key = "mixed_rate_selector") { rateSwitchCard() }
                    item(key = "mixed_total_card") { totalCard() }
                    item(key = "mixed_usd_card") { usdCard() }
                    item(key = "mixed_ves_card") { vesCard() }
                    item(key = "mixed_actions") { actionsRow() }
                }
            }
        }
    }
}

@Composable
private fun MixedPaymentHeroCard(
    result: MixedPaymentResult,
    rateOption: MixedRateOption,
    style: NumberFormatStyle,
    decimals: Int,
    copiedBs: Boolean,
    onCopyExactBs: (String) -> Unit
) {
    val shape = KambioRadius.CardShape
    val heroBrush = Brush.linearGradient(listOf(PetrolDeep, Color(0xFF16404E), PetrolDarker))

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(12.dp, shape, ambientColor = PetrolDeep.copy(alpha = 0.28f), spotColor = PetrolDeep.copy(alpha = 0.28f))
            .clip(shape)
            .background(heroBrush)
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(PureWhite.copy(alpha = 0.22f), ApricotAccent.copy(alpha = 0.14f), Color.White.copy(alpha = 0.05f))
                ),
                shape = shape
            )
            .animateContentSize(spring(dampingRatio = 0.78f, stiffness = 420f))
            .testTag("mixed_result_hero_card")
    ) {
        Column(
            modifier = Modifier.padding(KambioSpacing.HeroCardPadding),
            verticalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
        ) {
            when (result) {
                MixedPaymentResult.Idle -> {
                    Text(
                        text = "Restante por Pago Móvil / Punto",
                        style = MaterialTheme.typography.labelMedium,
                        color = ApricotBright
                    )
                    Text(
                        text = "Ingresa el total y tus billetes USD",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite
                    )
                    Text(
                        text = "Te calculamos al instante el monto exacto en Bolívares para completar en caja.",
                        style = MaterialTheme.typography.bodySmall,
                        color = PureWhite.copy(alpha = 0.78f)
                    )
                }

                is MixedPaymentResult.Invalid -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = Color(0xFFFF9080))
                        Text(
                            text = result.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = PureWhite
                        )
                    }
                }

                is MixedPaymentResult.RemainingDue -> {
                    val rawBs = MoneyFormatter.formatNumber(result.remainingVes, style, decimals)
                    val cleanPagoMovilBs = MoneyFormatter.formatForPagoMovil(
                        value = result.remainingVes,
                        style = style,
                        includeDecimals = true
                    )
                    val animatedProgress by animateFloatAsState(
                        targetValue = result.coverageProgress,
                        animationSpec = spring(dampingRatio = 0.75f, stiffness = 280f),
                        label = "mixed_progress"
                    )

                    Text(
                        text = "RESTANTE A PAGAR EN BOLÍVARES (${rateOption.label})",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = ApricotBright,
                        letterSpacing = 0.8.sp
                    )

                    AutoSizeMoneyText(
                        text = "$rawBs Bs",
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite,
                        textAlign = TextAlign.Start,
                        maxFontSize = 36.sp,
                        minFontSize = 20.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mixed_remaining_bs_text")
                    )

                    Text(
                        text = "Equivalente a ${MoneyFormatter.formatWithCurrency(result.remainingUsdRef, Currency.USD, style, decimals)} · Total ${MoneyFormatter.formatWithCurrency(result.totalUsdRef, Currency.USD, style, decimals)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = PureWhite.copy(alpha = 0.80f)
                    )

                    // Coverage progress bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(PureWhite.copy(alpha = 0.14f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedProgress.coerceAtLeast(0.03f))
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(Brush.horizontalGradient(listOf(ApricotAccent, ApricotBright)))
                        )
                    }

                    Button(
                        onClick = { onCopyExactBs(cleanPagoMovilBs) },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ApricotAccent,
                            contentColor = PureWhite
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("mixed_copy_bs_button")
                    ) {
                        AnimatedContent(targetState = copiedBs, label = "copy_bs_btn") { copied ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (copied) "¡Monto Bs copiado!" else "Copiar $rawBs Bs para Pago Móvil",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                is MixedPaymentResult.Exact -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF56E2B3),
                            modifier = Modifier.size(28.dp)
                        )
                        Column {
                            Text(
                                text = "Cuenta cubierta exacta",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = PureWhite
                            )
                            Text(
                                text = "Total ${MoneyFormatter.formatWithCurrency(result.totalVes, Currency.VES, style, decimals)} · Sin saldo pendiente",
                                style = MaterialTheme.typography.bodySmall,
                                color = PureWhite.copy(alpha = 0.80f)
                            )
                        }
                    }
                }

                is MixedPaymentResult.Overpaid -> {
                    val rawChangeBs = MoneyFormatter.formatNumber(result.changeVes, style, decimals)
                    val cleanChangePagoMovilBs = MoneyFormatter.formatForPagoMovil(
                        value = result.changeVes,
                        style = style,
                        includeDecimals = true
                    )
                    Text(
                        text = "VUELTO A ENTREGAR (SOBRANTE)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF56E2B3),
                        letterSpacing = 0.8.sp
                    )
                    AutoSizeMoneyText(
                        text = "$rawChangeBs Bs",
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite,
                        textAlign = TextAlign.Start,
                        maxFontSize = 36.sp,
                        minFontSize = 20.sp,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Equivalente en divisas: ${MoneyFormatter.formatWithCurrency(result.changeUsdRef, Currency.USD, style, decimals)}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                        color = ApricotBright
                    )
                    Button(
                        onClick = { onCopyExactBs(cleanChangePagoMovilBs) },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PositiveGreen,
                            contentColor = PureWhite
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Copiar vuelto ($rawChangeBs Bs)", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
