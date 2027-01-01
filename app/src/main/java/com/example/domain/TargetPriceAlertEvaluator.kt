package com.example.domain

import com.example.domain.model.ExchangeRates
import com.example.domain.model.MarketRateAsset
import java.math.BigDecimal

enum class TargetAlertDirection(
    val id: String,
    val shortSymbol: String,
    val label: String,
    val actionPhrase: String
) {
    ABOVE_OR_EQUAL("ABOVE_OR_EQUAL", "≥", "Sube a o supera", "alcanzó o superó"),
    BELOW_OR_EQUAL("BELOW_OR_EQUAL", "≤", "Baja a o cae de", "bajó hasta");

    companion object {
        fun fromId(raw: String?): TargetAlertDirection =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: ABOVE_OR_EQUAL
    }
}

data class TargetPriceAlert(
    val id: Long,
    val asset: MarketRateAsset,
    val direction: TargetAlertDirection,
    val targetPrice: BigDecimal,
    val note: String,
    val isActive: Boolean,
    val wasInsideTargetZone: Boolean,
    val lastTriggeredPrice: BigDecimal?,
    val lastTriggeredAtMillis: Long?,
    val createdAtMillis: Long
)

data class TriggeredTargetAlert(
    val alert: TargetPriceAlert,
    val currentPrice: BigDecimal
)

data class TargetAlertEvaluationResult(
    val triggered: List<TriggeredTargetAlert>,
    val updatedAlerts: List<TargetPriceAlert>
)

/**
 * Pure evaluator for continuous target-price alerts that stay active until deleted by the user.
 * Uses zone-crossing hysteresis + minimum meaningful price change inside the target zone
 * so the user is notified every time their target is reached or moves meaningfully inside
 * the target zone, without receiving duplicate spam when the price stays unchanged.
 */
object TargetPriceAlertEvaluator {

    private val MIN_RETRIGGER_DELTA_VES = BigDecimal("0.10")
    private val MIN_RETRIGGER_DELTA_BTC = BigDecimal("100.00")

    fun evaluate(
        alerts: List<TargetPriceAlert>,
        rates: ExchangeRates,
        nowMillis: Long = System.currentTimeMillis()
    ): TargetAlertEvaluationResult {
        if (!rates.hasRealRates || alerts.isEmpty()) {
            return TargetAlertEvaluationResult(emptyList(), emptyList())
        }

        val triggered = mutableListOf<TriggeredTargetAlert>()
        val updated = mutableListOf<TargetPriceAlert>()

        alerts.filter { it.isActive }.forEach { alert ->
            val current = rates.valueForAsset(alert.asset)
            if (current <= BigDecimal.ZERO || alert.targetPrice <= BigDecimal.ZERO) {
                return@forEach
            }

            val isInsideZone = when (alert.direction) {
                TargetAlertDirection.ABOVE_OR_EQUAL -> current.compareTo(alert.targetPrice) >= 0
                TargetAlertDirection.BELOW_OR_EQUAL -> current.compareTo(alert.targetPrice) <= 0
            }

            val minDelta = if (alert.asset == MarketRateAsset.BTC) {
                MIN_RETRIGGER_DELTA_BTC
            } else {
                MIN_RETRIGGER_DELTA_VES
            }

            val movedMeaningfullySinceLast = alert.lastTriggeredPrice == null ||
                current.subtract(alert.lastTriggeredPrice).abs().compareTo(minDelta) >= 0

            val shouldNotify = isInsideZone && (!alert.wasInsideTargetZone || movedMeaningfullySinceLast)

            if (shouldNotify) {
                val updatedAlert = alert.copy(
                    wasInsideTargetZone = true,
                    lastTriggeredPrice = current,
                    lastTriggeredAtMillis = nowMillis
                )
                triggered.add(TriggeredTargetAlert(alert = updatedAlert, currentPrice = current))
                updated.add(updatedAlert)
            } else if (alert.wasInsideTargetZone != isInsideZone) {
                // Price left target zone: re-arm alert automatically while keeping it active
                updated.add(alert.copy(wasInsideTargetZone = isInsideZone))
            }
        }

        return TargetAlertEvaluationResult(
            triggered = triggered,
            updatedAlerts = updated
        )
    }
}
