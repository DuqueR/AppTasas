package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.ChangeCalculationResult
import com.example.domain.MoneyFormatter
import com.example.domain.model.Currency
import com.example.ui.components.CurrencySelectorPill
import com.example.ui.components.QuickAmountRow
import com.example.ui.components.ShareHelper
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.TurquoisePrimary
import com.example.ui.viewmodel.ChangeUiState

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

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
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
                        onClick = onClear,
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
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Result Hero Card
                item {
                    ChangeResultHeroCard(
                        result = state.result,
                        showInVes = state.showInVes,
                        vesRateText = MoneyFormatter.formatNumber(state.rates.usdToVes, style, decimals),
                        style = style,
                        decimals = decimals,
                        onToggleShowInVes = onToggleShowInVes
                    )
                }

                // Total of purchase
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Total de la compra",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = state.totalInput,
                                    onValueChange = onTotalChanged,
                                    singleLine = true,
                                    placeholder = { Text("0,00") },
                                    textStyle = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = RoundedCornerShape(14.dp),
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

                // Amount received
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Monto recibido",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = state.receivedInput,
                                    onValueChange = onReceivedChanged,
                                    singleLine = true,
                                    placeholder = { Text("0,00") },
                                    textStyle = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = RoundedCornerShape(14.dp),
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
                                else -> listOf("5", "10", "20", "50", "100")
                            }
                            QuickAmountRow(
                                amounts = bills,
                                currencySymbol = if (state.receivedCurrency == Currency.USD) "$" else "",
                                onSelectAmount = onQuickBill
                            )
                        }
                    }
                }

                // Action Buttons
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onSave,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp)
                                .testTag("change_save_button")
                        ) {
                            Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Guardar")
                        }
                        Button(
                            onClick = { ShareHelper.shareText(context, onBuildShareText()) },
                            enabled = state.result is ChangeCalculationResult.ChangeDue ||
                                state.result is ChangeCalculationResult.Insufficient ||
                                state.result is ChangeCalculationResult.Exact,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1.2f)
                                .heightIn(min = 52.dp)
                                .testTag("change_share_button")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Compartir resultado")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChangeResultHeroCard(
    result: ChangeCalculationResult,
    showInVes: Boolean,
    vesRateText: String,
    style: com.example.domain.model.NumberFormatStyle,
    decimals: Int,
    onToggleShowInVes: () -> Unit
) {
    val isInsufficient = result is ChangeCalculationResult.Insufficient
    val containerColor = when (result) {
        is ChangeCalculationResult.Insufficient -> MaterialTheme.colorScheme.tertiaryContainer
        is ChangeCalculationResult.ChangeDue, is ChangeCalculationResult.Exact -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.surface
    }
    val primaryTextColor = when (result) {
        is ChangeCalculationResult.Insufficient -> CoralAccent
        is ChangeCalculationResult.ChangeDue, is ChangeCalculationResult.Exact -> TurquoisePrimary
        else -> MaterialTheme.colorScheme.onSurface
    }
    val secondaryTextColor = when (result) {
        is ChangeCalculationResult.Insufficient -> MaterialTheme.colorScheme.onTertiaryContainer
        is ChangeCalculationResult.ChangeDue, is ChangeCalculationResult.Exact -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = containerColor,
        tonalElevation = 2.dp,
        shadowElevation = 3.dp,
        border = if (isInsufficient) BorderStroke(1.dp, CoralAccent.copy(alpha = 0.45f)) else null,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("change_result_card")
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (result) {
                ChangeCalculationResult.Idle -> {
                    Text(
                        text = "Ingresa el total y el monto recibido",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = TurquoisePrimary)
                        Text(
                            text = "Pago exacto",
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                            color = primaryTextColor
                        )
                    }
                    Text(
                        text = "No corresponde vuelto · Tasa usada: $vesRateText Bs/USD",
                        style = MaterialTheme.typography.bodySmall,
                        color = secondaryTextColor.copy(alpha = 0.85f)
                    )
                }

                is ChangeCalculationResult.ChangeDue -> {
                    Text(
                        text = "Vuelto ${MoneyFormatter.formatWithCurrency(result.changeInTotalCurrency, result.totalCurrency, style, decimals)}",
                        style = MaterialTheme.typography.displayMedium,
                        color = primaryTextColor,
                        modifier = Modifier.testTag("change_due_headline")
                    )
                    if (showInVes && result.totalCurrency != Currency.VES) {
                        Text(
                            text = "En bolívares: ${MoneyFormatter.formatWithCurrency(result.changeInVes, Currency.VES, style, decimals)}",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                            color = secondaryTextColor
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Tasa usada: $vesRateText Bs/USD",
                            style = MaterialTheme.typography.bodySmall,
                            color = secondaryTextColor.copy(alpha = 0.85f)
                        )
                        if (result.totalCurrency != Currency.VES) {
                            FilterChip(
                                selected = showInVes,
                                onClick = onToggleShowInVes,
                                label = { Text("Ver en Bs") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.CurrencyExchange,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("toggle_change_ves_chip")
                            )
                        }
                    }
                }

                is ChangeCalculationResult.Insufficient -> {
                    Text(
                        text = "Faltan ${MoneyFormatter.formatWithCurrency(result.missingInTotalCurrency, result.totalCurrency, style, decimals)}",
                        style = MaterialTheme.typography.displayMedium,
                        color = primaryTextColor,
                        modifier = Modifier.testTag("change_insufficient_headline")
                    )
                    if (result.totalCurrency != Currency.VES) {
                        Text(
                            text = "Equivalente: ${MoneyFormatter.formatWithCurrency(result.missingInVes, Currency.VES, style, decimals)}",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                            color = secondaryTextColor
                        )
                    }
                    Text(
                        text = "Tasa usada: $vesRateText Bs/USD",
                        style = MaterialTheme.typography.bodySmall,
                        color = secondaryTextColor.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}
