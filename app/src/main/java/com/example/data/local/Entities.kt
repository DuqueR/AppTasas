package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "history_operations")
data class HistoryOperationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val type: String, // CONVERSION, OCR_SCAN, CHANGE_CALC
    val sourceAmount: String,
    val sourceCurrency: String,
    val targetAmount: String,
    val targetCurrency: String,
    val rateUsed: String,
    val rateSourceLabel: String,
    val isManualRate: Boolean,
    val summaryText: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "shopping_lists")
data class ShoppingListEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val budgetAmount: String?,
    val budgetCurrency: String = "USD",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "shopping_items",
    foreignKeys = [
        ForeignKey(
            entity = ShoppingListEntity::class,
            parentColumns = ["id"],
            childColumns = ["listId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["listId"])]
)
data class ShoppingItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val listId: Long,
    val name: String,
    val quantity: String,
    val unitPrice: String,
    val currency: String,
    val isPurchased: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_rates")
data class CachedRateEntity(
    @PrimaryKey val id: Int = 1,
    val usdToVes: String,
    val usdtToVes: String,
    val usdToEur: String,
    val usdToCop: String,
    val btcToUsd: String,
    val sourceName: String,
    val sourceType: String,
    val updatedAtMillis: Long
)

@Entity(
    tableName = "rate_history_points",
    primaryKeys = ["asset", "dateIso"],
    indices = [Index(value = ["asset", "epochMillis"])]
)
data class RateHistoryPointEntity(
    val asset: String, // BCV, USDT, EUR, BTC
    val dateIso: String, // YYYY-MM-DD
    val value: String,
    val epochMillis: Long
)

@Entity(
    tableName = "target_price_alerts",
    indices = [Index(value = ["assetId", "isActive"])]
)
data class TargetPriceAlertEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val assetId: String, // BCV, USDT, EUR, BTC
    val direction: String, // ABOVE_OR_EQUAL, BELOW_OR_EQUAL
    val targetPrice: String,
    val note: String = "",
    val isActive: Boolean = true,
    val wasInsideTargetZone: Boolean = false,
    val lastTriggeredPrice: String? = null,
    val lastTriggeredAtMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)
