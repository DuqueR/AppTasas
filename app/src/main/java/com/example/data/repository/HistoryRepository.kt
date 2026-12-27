package com.example.data.repository

import com.example.data.local.HistoryDao
import com.example.data.local.HistoryOperationEntity
import com.example.domain.model.Currency
import com.example.domain.model.OperationType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.math.BigDecimal

data class HistoryOperation(
    val id: Long,
    val type: OperationType,
    val sourceAmount: BigDecimal,
    val sourceCurrency: Currency,
    val targetAmount: BigDecimal,
    val targetCurrency: Currency,
    val rateUsed: BigDecimal,
    val rateSourceLabel: String,
    val isManualRate: Boolean,
    val summaryText: String,
    val timestampMillis: Long
)

class HistoryRepository(private val historyDao: HistoryDao) {

    val allOperations: Flow<List<HistoryOperation>> =
        historyDao.observeAll().map { list -> list.map { it.toDomain() } }

    fun recentOperations(limit: Int = 5): Flow<List<HistoryOperation>> =
        historyDao.observeRecent(limit).map { list -> list.map { it.toDomain() } }

    suspend fun getLatestOperation(): HistoryOperation? =
        historyDao.getLatest()?.toDomain()

    suspend fun recordOperation(
        type: OperationType,
        sourceAmount: BigDecimal,
        sourceCurrency: Currency,
        targetAmount: BigDecimal,
        targetCurrency: Currency,
        rateUsed: BigDecimal,
        rateSourceLabel: String,
        isManualRate: Boolean,
        summaryText: String
    ) {
        historyDao.insert(
            HistoryOperationEntity(
                type = type.name,
                sourceAmount = sourceAmount.toPlainString(),
                sourceCurrency = sourceCurrency.code,
                targetAmount = targetAmount.toPlainString(),
                targetCurrency = targetCurrency.code,
                rateUsed = rateUsed.toPlainString(),
                rateSourceLabel = rateSourceLabel,
                isManualRate = isManualRate,
                summaryText = summaryText,
                timestampMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteOperation(id: Long) = historyDao.deleteById(id)

    suspend fun clearAll() = historyDao.deleteAll()

    private fun HistoryOperationEntity.toDomain(): HistoryOperation = HistoryOperation(
        id = id,
        type = runCatching { OperationType.valueOf(type) }.getOrDefault(OperationType.CONVERSION),
        sourceAmount = sourceAmount.toBigDecimalOrNull() ?: BigDecimal.ZERO,
        sourceCurrency = Currency.fromCode(sourceCurrency),
        targetAmount = targetAmount.toBigDecimalOrNull() ?: BigDecimal.ZERO,
        targetCurrency = Currency.fromCode(targetCurrency),
        rateUsed = rateUsed.toBigDecimalOrNull() ?: BigDecimal.ONE,
        rateSourceLabel = rateSourceLabel,
        isManualRate = isManualRate,
        summaryText = summaryText,
        timestampMillis = timestampMillis
    )
}
