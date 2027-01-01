package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.RatesRepository
import com.example.data.repository.ShoppingItemModel
import com.example.data.repository.ShoppingListModel
import com.example.data.repository.ShoppingRepository
import com.example.domain.CurrencyConverter
import com.example.domain.MoneyFormatter
import com.example.domain.ParseAmountResult
import com.example.domain.ShareTextFormatter
import com.example.domain.ShoppingShareItem
import com.example.domain.model.Currency
import com.example.domain.model.ExchangeRates
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode

data class ShoppingUiState(
    val lists: List<ShoppingListModel> = emptyList(),
    val activeList: ShoppingListModel? = null,
    val items: List<ShoppingItemModel> = emptyList(),
    val totalUsd: BigDecimal = BigDecimal.ZERO,
    val totalVes: BigDecimal = BigDecimal.ZERO,
    val purchasedUsd: BigDecimal = BigDecimal.ZERO,
    val remainingBudgetInListCurrency: BigDecimal? = null,
    val budgetProgress: Float = 0f,
    val isOverBudget: Boolean = false,
    val rates: ExchangeRates = ExchangeRates.unavailable(),
    val preferences: UserPreferences = UserPreferences(),
    val snackbarMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class ShoppingViewModel(
    private val shoppingRepository: ShoppingRepository,
    private val ratesRepository: RatesRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _selectedListId = MutableStateFlow<Long?>(null)
    private val _snackbar = MutableStateFlow<String?>(null)

    private val activeListFlow = combine(shoppingRepository.allLists, _selectedListId) { lists, selectedId ->
        lists to (lists.firstOrNull { it.id == selectedId } ?: lists.firstOrNull())
    }

    private val activeItemsFlow = activeListFlow.flatMapLatest { (_, activeList) ->
        if (activeList == null) flowOf(emptyList()) else shoppingRepository.itemsForList(activeList.id)
    }

    val uiState: StateFlow<ShoppingUiState> = combine(
        activeListFlow,
        activeItemsFlow,
        ratesRepository.activeRates,
        preferencesRepository.preferencesFlow,
        _snackbar
    ) { (lists, activeList), items, rates, prefs, snack ->
        var totalUsd = BigDecimal.ZERO
        var purchasedUsd = BigDecimal.ZERO

        items.forEach { item ->
            val subUsd = CurrencyConverter.convertAmountOrZero(item.subtotal, item.currency, Currency.USD, rates)
            totalUsd = totalUsd.add(subUsd)
            if (item.isPurchased) {
                purchasedUsd = purchasedUsd.add(subUsd)
            }
        }

        val totalVes = CurrencyConverter.convertAmountOrZero(totalUsd, Currency.USD, Currency.VES, rates)

        val budget = activeList?.budgetAmount
        val budgetCur = activeList?.budgetCurrency ?: Currency.USD
        val (remaining, progress, overBudget) = if (budget != null && budget > BigDecimal.ZERO) {
            val totalInBudgetCur = CurrencyConverter.convertAmountOrZero(totalUsd, Currency.USD, budgetCur, rates)
            val diff = budget.subtract(totalInBudgetCur)
            val ratio = totalInBudgetCur
                .divide(budget, 4, RoundingMode.HALF_UP)
                .toFloat()
                .coerceIn(0f, 1.5f)
            Triple(diff, ratio, diff < BigDecimal.ZERO)
        } else {
            Triple(null, 0f, false)
        }

        ShoppingUiState(
            lists = lists,
            activeList = activeList,
            items = items,
            totalUsd = totalUsd,
            totalVes = totalVes,
            purchasedUsd = purchasedUsd,
            remainingBudgetInListCurrency = remaining,
            budgetProgress = progress.coerceIn(0f, 1f),
            isOverBudget = overBudget,
            rates = rates,
            preferences = prefs,
            snackbarMessage = snack
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ShoppingUiState()
    )

    init {
        viewModelScope.launch {
            shoppingRepository.allLists.collect { lists ->
                if (lists.isEmpty()) {
                    val createdId = shoppingRepository.createList(
                        name = "Mercado",
                        budgetAmount = BigDecimal("50.00"),
                        budgetCurrency = Currency.USD
                    )
                    _selectedListId.value = createdId
                } else if (_selectedListId.value == null || lists.none { it.id == _selectedListId.value }) {
                    _selectedListId.value = lists.first().id
                }
            }
        }
    }

    fun selectList(listId: Long) {
        _selectedListId.value = listId
    }

    fun createList(name: String, budgetInput: String, budgetCurrency: Currency) {
        val style = uiState.value.preferences.numberFormatStyle
        val parsedBudget = when (val res = MoneyFormatter.parseAmount(budgetInput, style)) {
            is ParseAmountResult.Valid -> res.value
            ParseAmountResult.Empty -> null
            is ParseAmountResult.Invalid -> {
                _snackbar.value = "Presupuesto inválido: ${res.reason}"
                return
            }
        }
        viewModelScope.launch {
            val newId = shoppingRepository.createList(name, parsedBudget, budgetCurrency)
            _selectedListId.value = newId
            _snackbar.value = "Lista creada"
        }
    }

    fun updateActiveBudget(name: String, budgetInput: String, budgetCurrency: Currency) {
        val current = uiState.value.activeList ?: return
        val style = uiState.value.preferences.numberFormatStyle
        val parsedBudget = when (val res = MoneyFormatter.parseAmount(budgetInput, style)) {
            is ParseAmountResult.Valid -> res.value
            ParseAmountResult.Empty -> null
            is ParseAmountResult.Invalid -> {
                _snackbar.value = "Presupuesto inválido: ${res.reason}"
                return
            }
        }
        viewModelScope.launch {
            shoppingRepository.updateList(
                current.copy(
                    name = name.trim().ifEmpty { current.name },
                    budgetAmount = parsedBudget,
                    budgetCurrency = budgetCurrency
                )
            )
            _snackbar.value = "Presupuesto actualizado"
        }
    }

    fun deleteActiveList() {
        val current = uiState.value.activeList ?: return
        viewModelScope.launch {
            shoppingRepository.deleteList(current.id)
            _snackbar.value = "Lista eliminada"
        }
    }

    fun saveItem(
        existingId: Long? = null,
        name: String,
        quantityInput: String,
        priceInput: String,
        currency: Currency
    ): Boolean {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            _snackbar.value = "Escribe el nombre del producto"
            return false
        }
        val style = uiState.value.preferences.numberFormatStyle
        val qty = when (val res = MoneyFormatter.parseAmount(quantityInput.ifBlank { "1" }, style)) {
            is ParseAmountResult.Valid -> res.value.takeIf { it > BigDecimal.ZERO }
            else -> null
        }
        if (qty == null) {
            _snackbar.value = "Cantidad inválida"
            return false
        }
        val unitPrice = when (val res = MoneyFormatter.parseAmount(priceInput, style)) {
            is ParseAmountResult.Valid -> res.value
            else -> null
        }
        if (unitPrice == null || unitPrice <= BigDecimal.ZERO) {
            _snackbar.value = "Ingresa un precio unitario válido"
            return false
        }

        val listId = uiState.value.activeList?.id ?: return false
        viewModelScope.launch {
            if (existingId == null) {
                shoppingRepository.addItem(listId, cleanName, qty, unitPrice, currency)
                _snackbar.value = "Producto agregado"
            } else {
                val prev = uiState.value.items.firstOrNull { it.id == existingId }
                shoppingRepository.updateItem(
                    ShoppingItemModel(
                        id = existingId,
                        listId = listId,
                        name = cleanName,
                        quantity = qty,
                        unitPrice = unitPrice,
                        currency = currency,
                        isPurchased = prev?.isPurchased ?: false
                    )
                )
                _snackbar.value = "Producto actualizado"
            }
        }
        return true
    }

    fun togglePurchased(item: ShoppingItemModel) {
        viewModelScope.launch {
            shoppingRepository.updateItem(item.copy(isPurchased = !item.isPurchased))
        }
    }

    fun deleteItem(itemId: Long) {
        viewModelScope.launch {
            shoppingRepository.deleteItem(itemId)
            _snackbar.value = "Producto eliminado"
        }
    }

    fun buildShareText(): String {
        val state = uiState.value
        val activeList = state.activeList
        return ShareTextFormatter.formatShoppingList(
            listName = activeList?.name ?: "Lista de compra",
            items = state.items.map {
                ShoppingShareItem(
                    name = it.name,
                    quantity = it.quantity,
                    unitPrice = it.unitPrice,
                    currency = it.currency,
                    isPurchased = it.isPurchased
                )
            },
            budget = activeList?.budgetAmount,
            budgetCurrency = activeList?.budgetCurrency ?: Currency.USD,
            totalUsd = state.totalUsd,
            totalVes = state.totalVes,
            remainingInBudgetCurrency = state.remainingBudgetInListCurrency,
            rates = state.rates,
            style = state.preferences.numberFormatStyle,
            decimals = state.preferences.decimalPlaces
        )
    }

    fun clearSnackbar() {
        _snackbar.value = null
    }

    class Factory(
        private val shoppingRepository: ShoppingRepository,
        private val ratesRepository: RatesRepository,
        private val preferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ShoppingViewModel(shoppingRepository, ratesRepository, preferencesRepository) as T
    }
}
