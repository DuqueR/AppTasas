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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Wallet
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.repository.ShoppingItemModel
import com.example.domain.MoneyFormatter
import com.example.domain.ParseAmountResult
import com.example.domain.model.Currency
import com.example.ui.components.AppElevatedDialog
import com.example.ui.components.AppElevatedSnackbarHost
import com.example.ui.components.CurrencySelectorPill
import com.example.ui.components.ShareHelper
import com.example.ui.theme.ApricotAccent
import com.example.ui.theme.ApricotBright
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.KambioRadius
import com.example.ui.theme.KambioSpacing
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalKambioAdaptive
import com.example.ui.theme.PetrolDarker
import com.example.ui.theme.PetrolDeep
import com.example.ui.theme.PureWhite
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
    onDeleteList: () -> Unit = {},
    onSaveItem: (Long?, String, String, String, Currency) -> Boolean,
    onTogglePurchased: (ShoppingItemModel) -> Unit,
    onDeleteItem: (Long) -> Unit,
    onBuildShareText: () -> String,
    onClearSnackbar: () -> Unit
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val snackbarHostState = remember { SnackbarHostState() }
    val style = state.preferences.numberFormatStyle
    val decimals = state.preferences.decimalPlaces

    var showItemDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<ShoppingItemModel?>(null) }
    var showBudgetDialog by remember { mutableStateOf(false) }
    var showNewListDialog by remember { mutableStateOf(false) }
    var showDeleteListDialog by remember { mutableStateOf(false) }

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
                    if (state.lists.size > 1 && state.activeList != null) {
                        IconButton(
                            onClick = { showDeleteListDialog = true },
                            modifier = Modifier.testTag("shopping_delete_list_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Eliminar lista actual",
                                tint = CoralAccent
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            ShareHelper.shareText(
                                context = context,
                                text = onBuildShareText(),
                                chooserTitle = "Compartir lista de compra",
                                darkTheme = isDark
                            )
                        },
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
                shape = CircleShape,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Agregar producto", fontWeight = FontWeight.Bold) },
                containerColor = ApricotAccent,
                contentColor = PureWhite,
                modifier = Modifier.testTag("shopping_add_item_fab")
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        val adaptive = LocalKambioAdaptive.current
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
                    bottom = KambioSpacing.BottomWithFab
                ),
                verticalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
            ) {
                // List selector row
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(KambioSpacing.CompactGap),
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

                // Budget & Totals Card (Signature Deep Petrol Teal gradient)
                item {
                    val activeList = state.activeList
                    val budget = activeList?.budgetAmount
                    val budgetCurrency = activeList?.budgetCurrency ?: Currency.USD
                    val heroGradient = Brush.linearGradient(listOf(PetrolDeep, Color(0xFF16404E), PetrolDarker))
                    val purchasedCount = remember(state.items) { state.items.count { it.isPurchased } }

                    Surface(
                        shape = KambioRadius.CardShape,
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("shopping_summary_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(heroGradient)
                                .padding(KambioSpacing.HeroCardPadding),
                            verticalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = activeList?.name ?: "Lista de compra",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PureWhite.copy(alpha = 0.9f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (budget != null && budget > BigDecimal.ZERO) {
                                    Text(
                                        text = "Presupuesto: ${MoneyFormatter.formatWithCurrency(budget, budgetCurrency, style, decimals)}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                        fontWeight = FontWeight.SemiBold,
                                        color = ApricotBright
                                    )
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(KambioSpacing.Micro)) {
                                Text(
                                    text = "Total estimado",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PureWhite.copy(alpha = 0.74f)
                                )
                                Text(
                                    text = MoneyFormatter.formatWithCurrency(state.totalUsd, Currency.USD, style, decimals),
                                    style = MaterialTheme.typography.displaySmall.copy(fontFamily = JetBrainsMonoFamily),
                                    fontWeight = FontWeight.Bold,
                                    color = PureWhite
                                )
                                Text(
                                    text = MoneyFormatter.formatWithCurrency(state.totalVes, Currency.VES, style, decimals),
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                                    fontWeight = FontWeight.SemiBold,
                                    color = ApricotBright
                                )
                            }

                            if (state.items.isNotEmpty()) {
                                Surface(
                                    shape = KambioRadius.InputShape,
                                    color = PureWhite.copy(alpha = 0.10f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(KambioSpacing.CompactGap),
                                        modifier = Modifier.padding(horizontal = KambioSpacing.Medium, vertical = KambioSpacing.Small)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = Color(0xFF56E2B3),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "En carrito: $purchasedCount/${state.items.size} · ${
                                                MoneyFormatter.formatWithCurrency(state.purchasedUsd, Currency.USD, style, decimals)
                                            }",
                                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                            fontWeight = FontWeight.SemiBold,
                                            color = PureWhite.copy(alpha = 0.92f)
                                        )
                                    }
                                }
                            }

                            val remaining = state.remainingBudgetInListCurrency
                            if (remaining != null) {
                                LinearProgressIndicator(
                                    progress = { state.budgetProgress },
                                    color = if (state.isOverBudget) CoralAccent else ApricotAccent,
                                    trackColor = PureWhite.copy(alpha = 0.22f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(CircleShape)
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
                                    color = if (state.isOverBudget) Color(0xFFFF9080) else Color(0xFF56E2B3)
                                )
                            }
                        }
                    }
                }

                // Items list or empty state
                if (state.items.isEmpty()) {
                    item {
                        Surface(
                            shape = KambioRadius.CardShape,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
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
                                        .background(ApricotAccent.copy(alpha = if (isDark) 0.20f else 0.14f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ShoppingBag,
                                        contentDescription = null,
                                        tint = if (isDark) ApricotBright else PetrolDeep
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
                } else if (adaptive.isExpanded) {
                    val rows = state.items.chunked(2)
                    items(rows, key = { row -> row.joinToString("_") { it.id.toString() } }) { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
                        ) {
                            rowItems.forEach { item ->
                                Box(modifier = Modifier.weight(1f)) {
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
                            if (rowItems.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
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

    if (showDeleteListDialog && state.activeList != null) {
        AppElevatedDialog(
            title = "¿Eliminar esta lista?",
            subtitle = "Se eliminará \"${state.activeList.name}\" junto con todos sus productos.",
            headerIcon = Icons.Default.DeleteOutline,
            headerAccent = CoralAccent,
            confirmText = "Eliminar",
            isDestructiveConfirm = true,
            confirmTestTag = "shopping_delete_list_confirm",
            onDismiss = { showDeleteListDialog = false },
            onConfirm = {
                onDeleteList()
                showDeleteListDialog = false
            }
        ) {
            Text(
                text = "Esta acción no se puede deshacer.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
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
    val isDark = LocalIsDarkTheme.current
    val qtyText = MoneyFormatter.formatNumber(item.quantity, style, 2, stripTrailingZerosIfWhole = true)
    val unitPriceText = MoneyFormatter.formatWithCurrency(item.unitPrice, item.currency, style, decimals)
    val subtotalText = MoneyFormatter.formatWithCurrency(item.subtotal, item.currency, style, decimals)
    val accentColor = if (isDark) ApricotBright else PetrolDeep

    Surface(
        shape = KambioRadius.SubCardShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("shopping_item_${item.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(KambioSpacing.Small)
        ) {
            Checkbox(
                checked = item.isPurchased,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(
                    checkedColor = ApricotAccent,
                    checkmarkColor = PureWhite
                )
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
                color = if (item.isPurchased) MaterialTheme.colorScheme.onSurfaceVariant else accentColor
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
    var name by remember(existing?.id) { mutableStateOf(existing?.name ?: "") }
    var quantity by remember(existing?.id) {
        mutableStateOf(
            existing?.let { MoneyFormatter.formatEditableInput(it.quantity, style, 2) } ?: "1"
        )
    }
    var price by remember(existing?.id) {
        mutableStateOf(
            existing?.let { MoneyFormatter.formatEditableInput(it.unitPrice, style, 2) } ?: ""
        )
    }
    var currency by remember(existing?.id) { mutableStateOf(existing?.currency ?: Currency.USD) }
    var errorText by remember(existing?.id) { mutableStateOf<String?>(null) }

    AppElevatedDialog(
        title = if (existing == null) "Agregar producto" else "Editar producto",
        subtitle = "Calcula el total automáticamente en USD y bolívares",
        headerIcon = Icons.Default.ShoppingBag,
        headerAccent = ApricotAccent,
        confirmText = "Guardar",
        confirmTestTag = "shopping_item_save_confirm",
        onDismiss = onDismiss,
        onConfirm = {
            val cleanName = name.trim()
            val qtyParsed = (MoneyFormatter.parseAmount(quantity.ifBlank { "1" }, style) as? ParseAmountResult.Valid)
                ?.value?.takeIf { it > BigDecimal.ZERO }
            val priceParsed = (MoneyFormatter.parseAmount(price, style) as? ParseAmountResult.Valid)
                ?.value?.takeIf { it > BigDecimal.ZERO }

            when {
                cleanName.isEmpty() -> errorText = "Escribe el nombre del producto."
                qtyParsed == null -> errorText = "Ingresa una cantidad mayor que cero."
                priceParsed == null -> errorText = "Ingresa un precio unitario válido."
                else -> {
                    errorText = null
                    onConfirm(cleanName, quantity, price, currency)
                }
            }
        }
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = {
                name = it
                errorText = null
            },
            label = { Text("Producto") },
            singleLine = true,
            shape = KambioRadius.InputShape,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("shopping_item_name_input")
        )
        Row(horizontalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)) {
            OutlinedTextField(
                value = quantity,
                onValueChange = {
                    quantity = it
                    errorText = null
                },
                label = { Text("Cantidad") },
                singleLine = true,
                shape = KambioRadius.InputShape,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .weight(0.8f)
                    .testTag("shopping_item_qty_input")
            )
            OutlinedTextField(
                value = price,
                onValueChange = {
                    price = it
                    errorText = null
                },
                label = { Text("Precio unitario") },
                singleLine = true,
                shape = KambioRadius.InputShape,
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
        errorText?.let { err ->
            Text(
                text = err,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = CoralAccent
            )
        }
    }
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
    var name by remember(initialName) { mutableStateOf(initialName) }
    var budget by remember(initialBudget) { mutableStateOf(initialBudget) }
    var currency by remember(initialCurrency) { mutableStateOf(initialCurrency) }

    AppElevatedDialog(
        title = title,
        subtitle = "Define un nombre y presupuesto opcional para controlar tus gastos",
        headerIcon = Icons.Default.Wallet,
        headerAccent = ApricotAccent,
        confirmText = "Guardar",
        onDismiss = onDismiss,
        onConfirm = { onConfirm(name, budget, currency) }
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Nombre de la lista") },
            placeholder = { Text("Ej. Supermercado semanal") },
            singleLine = true,
            shape = KambioRadius.InputShape,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = budget,
            onValueChange = { budget = it },
            label = { Text("Presupuesto (opcional)") },
            placeholder = { Text("50,00") },
            singleLine = true,
            shape = KambioRadius.InputShape,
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
}
