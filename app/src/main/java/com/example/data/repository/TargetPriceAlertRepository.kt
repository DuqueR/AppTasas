package com.example.data.repository

import com.example.data.local.TargetPriceAlertDao
import com.example.data.local.TargetPriceAlertEntity
import com.example.domain.TargetAlertDirection
import com.example.domain.TargetPriceAlert
import com.example.domain.model.MarketRateAsset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.math.BigDecimal

class TargetPriceAlertRepository(
    private val dao: TargetPriceAlertDao
) {
    fun observeAlerts(): Flow<List<TargetPriceAlert>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    suspend fun getActiveAlertsOnce(): List<TargetPriceAlert> =
        dao.getAllActiveOnce().map { it.toDomain() }

    suspend fun addAlert(
        asset: MarketRateAsset,
        direction: TargetAlertDirection,
        targetPrice: BigDecimal,
        note: String
    ): Long {
        val entity = TargetPriceAlertEntity(
            assetId = asset.id,
            direction = direction.id,
            targetPrice = targetPrice.stripTrailingZeros().toPlainString(),
            note = note.trim(),
            isActive = true,
            wasInsideTargetZone = false,
            lastTriggeredPrice = null,
            lastTriggeredAtMillis = null
        )
        return dao.insert(entity)
    }

    suspend fun toggleActive(alert: TargetPriceAlert, active: Boolean) {
        dao.update(
            alert.copy(
                isActive = active,
                wasInsideTargetZone = if (active) false else alert.wasInsideTargetZone
            ).toEntity()
        )
    }

    suspend fun updateEvaluatedAlerts(alerts: List<TargetPriceAlert>) {
        alerts.forEach { alert ->
            dao.update(alert.toEntity())
        }
    }

    suspend fun deleteAlert(id: Long) {
        dao.deleteById(id)
    }

    suspend fun clearAll() {
        dao.deleteAll()
    }

    private fun TargetPriceAlertEntity.toDomain(): TargetPriceAlert {
        val parsedAsset = MarketRateAsset.entries.firstOrNull {
            it.id.equals(assetId, ignoreCase = true)
        } ?: MarketRateAsset.BCV
        return TargetPriceAlert(
            id = id,
            asset = parsedAsset,
            direction = TargetAlertDirection.fromId(direction),
            targetPrice = runCatching { BigDecimal(targetPrice) }.getOrDefault(BigDecimal.ZERO),
            note = note,
            isActive = isActive,
            wasInsideTargetZone = wasInsideTargetZone,
            lastTriggeredPrice = lastTriggeredPrice?.let { runCatching { BigDecimal(it) }.getOrNull() },
            lastTriggeredAtMillis = lastTriggeredAtMillis,
            createdAtMillis = createdAtMillis
        )
    }

    private fun TargetPriceAlert.toEntity(): TargetPriceAlertEntity = TargetPriceAlertEntity(
        id = id,
        assetId = asset.id,
        direction = direction.id,
        targetPrice = targetPrice.stripTrailingZeros().toPlainString(),
        note = note,
        isActive = isActive,
        wasInsideTargetZone = wasInsideTargetZone,
        lastTriggeredPrice = lastTriggeredPrice?.stripTrailingZeros()?.toPlainString(),
        lastTriggeredAtMillis = lastTriggeredAtMillis,
        createdAtMillis = createdAtMillis
    )
}
