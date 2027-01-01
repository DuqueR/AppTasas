package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.domain.ChangeCalculationResult
import com.example.domain.MoneyFormatter
import com.example.domain.model.Currency
import com.example.ui.components.AppElevatedSnackbarHost
import com.example.ui.components.AutoSizeMoneyText
import com.example.ui.components.CurrencySelectorPill
import com.example.ui.components.LiquidDropletToggle
import com.example.ui.components.QuickAmountRow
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
import com.example.ui.theme.PetrolDarker
import com.example.ui.theme.PetrolDeep
import com.example.ui.theme.PureWhite
import com.example.ui.viewmodel.ChangeUiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangeCalculatorScreen(
    state: ChangeUiState,
    onBack: () -> Unit,
    onTotalChanged: (String) -> Unit,
    onTotalCurrencyChanged: (Currency) -> Unit,
    onReceivedChanged: (String) -> Unit,
    onReceivedCurrencyChanged: (Currency) -> Unit,
    onQuickBill: (String) -> Unit,
    onToggleShowInVes: () -> Unit,
    onClear: () -> Unit,
    onSave: () -> Unit,
    onBuildShareText: () -> String,
    onClearSnackbar: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isDark = LocalIsDarkTheme.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            onClearSnackbar()
        }
    }

    val style = state.preferences.numberFormatStyle
    val decimals = state.preferences.decimalPlaces
    val inputCardColor = MaterialTheme.colorScheme.surface
    val inputCardBorder = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)

    fun copyBsForPagoMovil(cleanAmount: String, label: String) {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard?.setPrimaryClip(ClipData.newPlainText("Kambio Pago Móvil", cleanAmount))
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch {
            snackbarHostState.showSnackbar("$label copiado para Pago Móvil ($cleanAmount)")
        }
    }

    val adaptive = LocalKambioAdaptive.current

    val heroCard: @Composable () -> Unit = {
        ChangeResultHeroCard(
            result = state.result,
            showInVes = state.showInVes,
            hasRates = state.rates.isValid(),
            vesRateText = MoneyFormatter.formatNumber(state.rates.usdToVes, style, decimals),
            style = style,
            decimals = decimals,
            onToggleShowInVes = onToggleShowInVes,
            onCopyPagoMovilBs = { cleanAmount, label ->
                copyBsForPagoMovil(cleanAmount, label)
            }
        )
    }

    val totalCard: @Composable () -> Unit = {
        Surface(
            shape = KambioRadius.CardShape,
            color = inputCardColor,
            border = inputCardBorder,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(KambioSpacing.CardPadding),
                verticalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
            ) {
                Text(
                    text = "Total de la compra",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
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
                        placeholder = { Text("0,00") },
                        textStyle = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = KambioRadius.InputShape,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("change_total_input")
                    )
                    CurrencySelectorPill(
                        selected = state.totalCurrency,
                        currencies = state.preferences.favoriteCurrencies,
                        onSelect = onTotalCurrencyChanged,
                        testTag = "change_total_currency"
                    )
                }
            }
        }
    }

    val receivedCard: @Composable () -> Unit = {
        Surface(
            shape = KambioRadius.CardShape,
            color = inputCardColor,
            border = inputCardBorder,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(KambioSpacing.CardPadding),
                verticalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
            ) {
                Text(
                    text = "Monto recibido",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(KambioSpacing.CompactGap),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = state.receivedInput,
                        onValueChange = onReceivedChanged,
                        singleLine = true,
                        placeholder = { Text("0,00") },
                        textStyle = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = KambioRadius.InputShape,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("change_received_input")
                    )
                    CurrencySelectorPill(
                        selected = state.receivedCurrency,
                        currencies = state.preferences.favoriteCurrencies,
                        onSelect = onReceivedCurrencyChanged,
                        testTag = "change_received_currency"
                    )
                }

                val bills = when (state.receivedCurrency) {
                    Currency.VES -> listOf("500", "1000", "2000", "5000")
                    Currency.COP -> listOf("10000", "20000", "50000", "100000")
                    Currency.BTC -> listOf("0.001", "0.005", "0.01", "0.05")
                    else -> listOf("5", "10", "20", "50", "100")
                }
                val currencySymbol = when (state.receivedCurrency) {
                    Currency.USD -> "$"
                    Currency.EUR -> "€"
                    Currency.USDT -> "₮"
                    Currency.BTC -> "₿"
                    Currency.VES, Currency.COP -> ""
                }
                QuickAmountRow(
                    amounts = bills,
                    currencySymbol = currencySymbol,
                    onSelectAmount = onQuickBill
                )
            }
        }
    }

    val actionsRow: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
        ) {
            OutlinedButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSave()
                },
                shape = CircleShape,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
                    .testTag("change_save_button")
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
                        chooserTitle = "Compartir cálculo de vuelto",
                        darkTheme = isDark
                    )
                },
                enabled = state.result is ChangeCalculationResult.ChangeDue ||
                    state.result is ChangeCalculationResult.Insufficient ||
                    state.result is ChangeCalculationResult.Exact,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ApricotAccent,
                    contentColor = PureWhite
                ),
                modifier = Modifier
                    .weight(1.2f)
                    .heightIn(min = 52.dp)
                    .testTag("change_share_button")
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
                    Text(
                        text = "Calcular vuelto",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("change_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onClear()
                        },
                        modifier = Modifier.testTag("change_clear_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = "Limpiar campos"
                        )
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
                    item(key = "change_bento_expanded") {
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
                                totalCard()
                                receivedCard()
                            }
                        }
                    }
                } else {
                    item { heroCard() }
                    item { totalCard() }
                    item { receivedCard() }
                    item { actionsRow() }
                }
            }
        }
    }
}

@Composable
private fun ChangeResultHeroCard(
    result: ChangeCalculationResult,
    showInVes: Boolean,
    hasRates: Boolean,
    vesRateText: String,
    style: com.example.domain.model.NumberFormatStyle,
    decimals: Int,
    onToggleShowInVes: () -> Unit,
    onCopyPagoMovilBs: (cleanAmount: String, label: String) -> Unit
) {
    val isInsufficient = result is ChangeCalculationResult.Insufficient
    val isHeroPetrol = result is ChangeCalculationResult.ChangeDue || result is ChangeCalculationResult.Exact
    val heroGradient = Brush.linearGradient(listOf(PetrolDeep, Color(0xFF16404E), PetrolDarker))

    val containerColor = when {
        isInsufficient -> MaterialTheme.colorScheme.tertiaryContainer
        isHeroPetrol -> Color.Transparent
        else -> MaterialTheme.colorScheme.surface
    }

    val borderStroke = when {
        isInsufficient -> BorderStroke(1.dp, CoralAccent.copy(alpha = 0.6f))
        isHeroPetrol -> BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
        else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    }

    Surface(
        shape = KambioRadius.CardShape,
        color = containerColor,
        tonalElevation = if (isHeroPetrol) 0.dp else 2.dp,
        shadowElevation = 4.dp,
        border = borderStroke,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("change_result_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .let { if (isHeroPetrol) it.background(heroGradient) else it }
                .padding(KambioSpacing.HeroCardPadding),
            verticalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
        ) {
            when (result) {
                ChangeCalculationResult.Idle -> {
                    Text(
                        text = "Ingresa el total y el monto recibido",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Puedes combinar monedas distintas (ej. total en USD y pago en Bs).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                is ChangeCalculationResult.Invalid -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = CoralAccent)
                        Text(
                            text = result.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = CoralAccent
                        )
                    }
                }

                is ChangeCalculationResult.Exact -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF56E2B3),
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = "Pago exacto",
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                            color = PureWhite
                        )
                    }
                    Text(
                        text = if (hasRates) {
                            "No corresponde vuelto · Tasa usada: $vesRateText Bs/USD"
                        } else {
                            "No corresponde vuelto · Misma moneda"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = PureWhite.copy(alpha = 0.82f)
                    )
                }

                is ChangeCalculationResult.ChangeDue -> {
                    val primaryChangeText = MoneyFormatter.formatWithCurrency(
                        result.changeInTotalCurrency,
                        result.totalCurrency,
                        style,
                        if (result.totalCurrency == Currency.BTC) 8 else decimals
                    )
                    val cleanPagoMovilBs = MoneyFormatter.formatForPagoMovil(
                        value = result.changeInVes,
                        style = style,
                        includeDecimals = true
                    )

                    Text(
                        text = "VUELTO A ENTREGAR",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = ApricotBright,
                        letterSpacing = 0.8.sp
                    )
                    AutoSizeMoneyText(
                        text = primaryChangeText,
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite,
                        textAlign = TextAlign.Start,
                        maxFontSize = 36.sp,
                        minFontSize = 20.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("change_due_headline")
                    )
                    if (showInVes && result.totalCurrency != Currency.VES && hasRates) {
                        Text(
                            text = "En bolívares: ${MoneyFormatter.formatWithCurrency(result.changeInVes, Currency.VES, style, decimals)}",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                            fontWeight = FontWeight.SemiBold,
                            color = ApricotBright
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (hasRates) "Tasa usada: $vesRateText Bs/USD" else "Cálculo en misma moneda",
                            style = MaterialTheme.typography.bodySmall,
                            color = PureWhite.copy(alpha = 0.78f),
                            modifier = Modifier.weight(1f)
                        )
                        if (result.totalCurrency != Currency.VES && hasRates) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Ver en Bs",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PureWhite
                                )
                                LiquidDropletToggle(
                                    checked = showInVes,
                                    onCheckedChange = { onToggleShowInVes() },
                                    modifier = Modifier.testTag("toggle_change_ves_chip")
                                )
                            }
                        }
                    }
                    if (result.totalCurrency == Currency.VES || hasRates) {
                        Button(
                            onClick = { onCopyPagoMovilBs(cleanPagoMovilBs, "Vuelto") },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ApricotAccent,
                                contentColor = PureWhite
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("change_copy_pagomovil_button")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Copiar Bs para Pago Móvil", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                is ChangeCalculationResult.Insufficient -> {
                    val primaryMissingText = MoneyFormatter.formatWithCurrency(
                        result.missingInTotalCurrency,
                        result.totalCurrency,
                        style,
                        if (result.totalCurrency == Currency.BTC) 8 else decimals
                    )
                    val cleanMissingPagoMovilBs = MoneyFormatter.formatForPagoMovil(
                        value = result.missingInVes,
                        style = style,
                        includeDecimals = true
                    )

                    Text(
                        text = "MONTO FALTANTE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = CoralAccent,
                        letterSpacing = 0.8.sp
                    )
                    AutoSizeMoneyText(
                        text = "Faltan $primaryMissingText",
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Bold,
                        color = CoralAccent,
                        textAlign = TextAlign.Start,
                        maxFontSize = 34.sp,
                        minFontSize = 20.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("change_insufficient_headline")
                    )
                    if (result.totalCurrency != Currency.VES && hasRates) {
                        Text(
                            text = "Equivalente: ${MoneyFormatter.formatWithCurrency(result.missingInVes, Currency.VES, style, decimals)}",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                    Text(
                        text = if (hasRates) "Tasa usada: $vesRateText Bs/USD" else "Cálculo en misma moneda",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                    )
                    if (result.totalCurrency == Currency.VES || hasRates) {
                        Button(
                            onClick = { onCopyPagoMovilBs(cleanMissingPagoMovilBs, "Faltante") },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CoralAccent,
                                contentColor = PureWhite
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("change_copy_missing_pagomovil_button")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Copiar faltante en Bs (Pago Móvil)", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
