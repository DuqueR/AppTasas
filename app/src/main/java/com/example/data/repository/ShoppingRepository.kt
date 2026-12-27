package com.example.data.repository

import com.example.data.local.ShoppingDao
import com.example.data.local.ShoppingItemEntity
import com.example.data.local.ShoppingListEntity
import com.example.domain.model.Currency
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.math.BigDecimal

data class ShoppingListModel(
    val id: Long,
    val name: String,
    val budgetAmount: BigDecimal?,
    val budgetCurrency: Currency,
    val createdAtMillis: Long
)

data class ShoppingItemModel(
    val id: Long,
    val listId: Long,
    val name: String,
    val quantity: BigDecimal,
    val unitPrice: BigDecimal,
    val currency: Currency,
    val isPurchased: Boolean
) {
    val subtotal: BigDecimal get() = unitPrice.multiply(quantity)
}

class ShoppingRepository(private val shoppingDao: ShoppingDao) {

    val allLists: Flow<List<ShoppingListModel>> =
        shoppingDao.observeLists().map { list -> list.map { it.toDomain() } }

    fun itemsForList(listId: Long): Flow<List<ShoppingItemModel>> =
        shoppingDao.observeItemsForList(listId).map { list -> list.map { it.toDomain() } }

    suspend fun createList(
        name: String,
        budgetAmount: BigDecimal?,
        budgetCurrency: Currency
    ): Long = shoppingDao.insertList(
        ShoppingListEntity(
            name = name.trim().ifEmpty { "Lista de mercado" },
            budgetAmount = budgetAmount?.takeIf { it > BigDecimal.ZERO }?.toPlainString(),
            budgetCurrency = budgetCurrency.code
        )
    )

    suspend fun updateList(list: ShoppingListModel) {
        shoppingDao.updateList(
            ShoppingListEntity(
                id = list.id,
                name = list.name.trim().ifEmpty { "Lista de mercado" },
                budgetAmount = list.budgetAmount?.takeIf { it > BigDecimal.ZERO }?.toPlainString(),
                budgetCurrency = list.budgetCurrency.code,
                createdAtMillis = list.createdAtMillis
            )
        )
    }

    suspend fun deleteList(listId: Long) = shoppingDao.deleteListById(listId)

    suspend fun addItem(
        listId: Long,
        name: String,
        quantity: BigDecimal,
        unitPrice: BigDecimal,
        currency: Currency
    ): Long = shoppingDao.insertItem(
        ShoppingItemEntity(
            listId = listId,
            name = name.trim(),
            quantity = quantity.toPlainString(),
            unitPrice = unitPrice.toPlainString(),
            currency = currency.code,
            isPurchased = false
        )
    )

    suspend fun updateItem(item: ShoppingItemModel) {
        shoppingDao.updateItem(
            ShoppingItemEntity(
                id = item.id,
                listId = item.listId,
                name = item.name.trim(),
                quantity = item.quantity.toPlainString(),
                unitPrice = item.unitPrice.toPlainString(),
                currency = item.currency.code,
                isPurchased = item.isPurchased,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteItem(itemId: Long) = shoppingDao.deleteItemById(itemId)

    suspend fun clearAll() = shoppingDao.deleteAllLists()

    private fun ShoppingListEntity.toDomain() = ShoppingListModel(
        id = id,
        name = name,
        budgetAmount = budgetAmount?.toBigDecimalOrNull(),
        budgetCurrency = Currency.fromCode(budgetCurrency),
        createdAtMillis = createdAtMillis
    )

    private fun ShoppingItemEntity.toDomain() = ShoppingItemModel(
        id = id,
        listId = listId,
        name = name,
        quantity = quantity.toBigDecimalOrNull() ?: BigDecimal.ONE,
        unitPrice = unitPrice.toBigDecimalOrNull() ?: BigDecimal.ZERO,
        currency = Currency.fromCode(currency),
        isPurchased = isPurchased
    )
}
