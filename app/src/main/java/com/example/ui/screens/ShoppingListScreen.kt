package com.example.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.repository.ShoppingItemModel
import com.example.domain.MoneyFormatter
import com.example.domain.model.Currency
import com.example.ui.components.CurrencySelectorPill
import com.example.ui.components.ShareHelper
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.TurquoisePrimary
import com.example.ui.viewmodel.ShoppingUiState
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShoppingListScreen(
    state: ShoppingUiState,
    onBack: () -> Unit,
    onSelectList: (Long) -> Unit,
    onCreateList: (String, String, Currency) -> Unit,
    onUpdateBudget: (String, String, Currency) -> Unit,
    onSaveItem: (Long?, String, String, String, Currency) -> Boolean,
    onTogglePurchased: (ShoppingItemModel) -> Unit,
    onDeleteItem: (Long) -> Unit,
    onBuildShareText: () -> String,
    onClearSnackbar: () -> Unit
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val style = state.preferences.numberFormatStyle
    val decimals = state.preferences.decimalPlaces

    var showItemDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<ShoppingItemModel?>(null) }
    var showBudgetDialog by remember { mutableStateOf(false) }
    var showNewListDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            onClearSnackbar()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Lista de compra",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("shopping_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showBudgetDialog = true },
                        modifier = Modifier.testTag("shopping_budget_button")
                    ) {
                        Icon(Icons.Default.Wallet, contentDescription = "Configurar presupuesto")
                    }
                    IconButton(
                        onClick = { ShareHelper.shareText(context, onBuildShareText(), "Compartir lista de compra") },
                        modifier = Modifier.testTag("shopping_share_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Compartir lista")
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
                    editingItem = null
                    showItemDialog = true
                },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Agregar producto") },
                containerColor = TurquoisePrimary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
                modifier = Modifier.testTag("shopping_add_item_fab")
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
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // List selector row
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(state.lists, key = { it.id }) { list ->
                            FilterChip(
                                selected = state.activeList?.id == list.id,
                                onClick = { onSelectList(list.id) },
                                label = { Text(list.name) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                        item {
                            FilterChip(
                                selected = false,
                                onClick = { showNewListDialog = true },
                                label = { Text("+ Nueva lista") },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("shopping_new_list_chip")
                            )
                        }
                    }
                }

                // Budget & Totals Card
                item {
                    val activeList = state.activeList
                    val budget = activeList?.budgetAmount
                    val budgetCurrency = activeList?.budgetCurrency ?: Currency.USD

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.primary,
                        shadowElevation = 3.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("shopping_summary_card")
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
                                Text(
                                    text = activeList?.name ?: "Lista de compra",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                )
                                if (budget != null && budget > BigDecimal.ZERO) {
                                    Text(
                                        text = "Presupuesto: ${MoneyFormatter.formatWithCurrency(budget, budgetCurrency, style, decimals)}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                        color = TurquoisePrimary
                                    )
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Total estimado",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.72f)
                                )
                                Text(
                                    text = MoneyFormatter.formatWithCurrency(state.totalUsd, Currency.USD, style, decimals),
                                    style = MaterialTheme.typography.displaySmall.copy(fontFamily = JetBrainsMonoFamily),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Text(
                                    text = MoneyFormatter.formatWithCurrency(state.totalVes, Currency.VES, style, decimals),
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                                    color = TurquoisePrimary
                                )
                            }

                            val remaining = state.remainingBudgetInListCurrency
                            if (remaining != null) {
                                LinearProgressIndicator(
                                    progress = { state.budgetProgress },
                                    color = if (state.isOverBudget) CoralAccent else TurquoisePrimary,
                                    trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                                val statusLabel = if (state.isOverBudget) {
                                    "Excedido por: ${MoneyFormatter.formatWithCurrency(remaining.abs(), budgetCurrency, style, decimals)}"
                                } else {
                                    "Disponible: ${MoneyFormatter.formatWithCurrency(remaining, budgetCurrency, style, decimals)}"
                                }
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (state.isOverBudget) CoralAccent else TurquoisePrimary
                                )
                            }
                        }
                    }
                }

                // Items list or empty state
                if (state.items.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ShoppingBag,
                                        contentDescription = null,
                                        tint = TurquoisePrimary
                                    )
                                }
                                Text(
                                    text = "Tu lista está vacía",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Agrega productos con su precio en USD, Bs, EUR o COP para ver el total y controlar tu presupuesto.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(state.items, key = { it.id }) { item ->
                        ShoppingItemCard(
                            item = item,
                            style = style,
                            decimals = decimals,
                            onToggle = { onTogglePurchased(item) },
                            onEdit = {
                                editingItem = item
                                showItemDialog = true
                            },
                            onDelete = { onDeleteItem(item.id) }
                        )
                    }
                }
            }
        }
    }

    if (showItemDialog) {
        ShoppingItemEditorDialog(
            existing = editingItem,
            currencies = state.preferences.favoriteCurrencies,
            style = style,
            onDismiss = { showItemDialog = false },
            onConfirm = { name, qty, price, currency ->
                if (onSaveItem(editingItem?.id, name, qty, price, currency)) {
                    showItemDialog = false
                }
            }
        )
    }

    if (showBudgetDialog && state.activeList != null) {
        ListMetadataDialog(
            title = "Editar lista y presupuesto",
            initialName = state.activeList.name,
            initialBudget = state.activeList.budgetAmount?.let {
                MoneyFormatter.formatEditableInput(it, style, 2)
            } ?: "",
            initialCurrency = state.activeList.budgetCurrency,
            currencies = state.preferences.favoriteCurrencies,
            onDismiss = { showBudgetDialog = false },
            onConfirm = { name, budget, cur ->
                onUpdateBudget(name, budget, cur)
                showBudgetDialog = false
            }
        )
    }

    if (showNewListDialog) {
        ListMetadataDialog(
            title = "Nueva lista de compra",
            initialName = "",
            initialBudget = "",
            initialCurrency = Currency.USD,
            currencies = state.preferences.favoriteCurrencies,
            onDismiss = { showNewListDialog = false },
            onConfirm = { name, budget, cur ->
                onCreateList(name, budget, cur)
                showNewListDialog = false
            }
        )
    }
}

@Composable
private fun ShoppingItemCard(
    item: ShoppingItemModel,
    style: com.example.domain.model.NumberFormatStyle,
    decimals: Int,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val qtyText = MoneyFormatter.formatNumber(item.quantity, style, 2, stripTrailingZerosIfWhole = true)
    val unitPriceText = MoneyFormatter.formatWithCurrency(item.unitPrice, item.currency, style, decimals)
    val subtotalText = MoneyFormatter.formatWithCurrency(item.subtotal, item.currency, style, decimals)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("shopping_item_${item.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            Checkbox(
                checked = item.isPurchased,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(checkedColor = TurquoisePrimary)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp)
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = if (item.isPurchased) TextDecoration.LineThrough else TextDecoration.None,
                    color = if (item.isPurchased) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "x$qtyText · $unitPriceText c/u",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = subtotalText,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                fontWeight = FontWeight.Bold,
                color = if (item.isPurchased) MaterialTheme.colorScheme.onSurfaceVariant else TurquoisePrimary
            )
            IconButton(onClick = onEdit) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Editar ${item.name}",
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Eliminar ${item.name}",
                    tint = CoralAccent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun ShoppingItemEditorDialog(
    existing: ShoppingItemModel?,
    currencies: List<Currency>,
    style: com.example.domain.model.NumberFormatStyle,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, Currency) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var quantity by remember {
        mutableStateOf(
            existing?.let { MoneyFormatter.formatEditableInput(it.quantity, style, 2) } ?: "1"
        )
    }
    var price by remember {
        mutableStateOf(
            existing?.let { MoneyFormatter.formatEditableInput(it.unitPrice, style, 2) } ?: ""
        )
    }
    var currency by remember { mutableStateOf(existing?.currency ?: Currency.USD) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Agregar producto" else "Editar producto") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Producto") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shopping_item_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = quantity,
                        onValueChange = { quantity = it },
                        label = { Text("Cantidad") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(0.8f)
                            .testTag("shopping_item_qty_input")
                    )
                    OutlinedTextField(
                        value = price,
                        onValueChange = { price = it },
                        label = { Text("Precio unitario") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("shopping_item_price_input")
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Moneda", style = MaterialTheme.typography.labelLarge)
                    CurrencySelectorPill(
                        selected = currency,
                        currencies = currencies,
                        onSelect = { currency = it },
                        testTag = "shopping_item_currency_selector"
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name, quantity, price, currency) },
                modifier = Modifier.testTag("shopping_item_save_confirm")
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun ListMetadataDialog(
    title: String,
    initialName: String,
    initialBudget: String,
    initialCurrency: Currency,
    currencies: List<Currency>,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Currency) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var budget by remember { mutableStateOf(initialBudget) }
    var currency by remember { mutableStateOf(initialCurrency) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre de la lista") },
                    placeholder = { Text("Ej. Supermercado semanal") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = budget,
                    onValueChange = { budget = it },
                    label = { Text("Presupuesto (opcional)") },
                    placeholder = { Text("50,00") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Moneda presupuesto", style = MaterialTheme.typography.labelLarge)
                    CurrencySelectorPill(
                        selected = currency,
                        currencies = currencies,
                        onSelect = { currency = it },
                        testTag = "shopping_budget_currency_selector"
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name, budget, currency) }) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
