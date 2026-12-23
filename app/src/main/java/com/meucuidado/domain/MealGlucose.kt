package com.meucuidado.domain

import com.meucuidado.data.db.entity.MealEntity
import com.meucuidado.data.db.entity.MealLogEntity
import com.meucuidado.data.db.entity.MeasurementEntity
import java.util.Calendar
import kotlin.math.abs

// Junta cada refeição registrada com a glicemia medida perto do horário dela.
object MealGlucose {

    data class Row(
        val mealAt: Long,
        val meal: MealEntity,
        val before: MeasurementEntity?,
        val after: MeasurementEntity?
    )

    private const val MINUTE = 60_000L

    fun rows(meals: List<MealEntity>, logs: List<MealLogEntity>, measurements: List<MeasurementEntity>): List<Row> {
        val mealsById = meals.associateBy { it.id }
        val slots = logs.mapNotNull { log ->
            val meal = mealsById[log.mealId] ?: return@mapNotNull null
            at(log.date, meal.timeOfDay)?.let { it to meal }
        }.sortedBy { it.first }

        val before = arrayOfNulls<MeasurementEntity>(slots.size)
        val after = arrayOfNulls<MeasurementEntity>(slots.size)

        // Cada medição vale para uma só refeição: a de horário mais próximo que a aceita
        measurements.filter { it.type == MeasurementType.GLUCOSE.code }.forEach { m ->
            val best = slots.indices
                .mapNotNull { i -> side(m, slots[i].first)?.let { i to it } }
                .minByOrNull { (i, _) -> abs(m.measuredAt - slots[i].first) } ?: return@forEach
            val (i, isAfter) = best
            val target = if (isAfter) after else before
            val current = target[i]
            if (current == null || abs(m.measuredAt - slots[i].first) < abs(current.measuredAt - slots[i].first)) {
                target[i] = m
            }
        }

        return slots.indices
            .filter { before[it] != null || after[it] != null }
            .map { Row(slots[it].first, slots[it].second, before[it], after[it]) }
    }

    // null = a medição não se refere a essa refeição; true = depois de comer; false = antes
    private fun side(m: MeasurementEntity, mealAt: Long): Boolean? {
        val diff = m.measuredAt - mealAt
        return when (GlucoseContext.fromCode(m.context)) {
            GlucoseContext.FASTING, GlucoseContext.BEFORE_MEAL ->
                if (diff in -120 * MINUTE..30 * MINUTE) false else null
            GlucoseContext.AFTER_MEAL ->
                if (diff in 0..240 * MINUTE) true else null
            GlucoseContext.OTHER -> when (diff) {
                in -90 * MINUTE..0L -> false
                in 30 * MINUTE..180 * MINUTE -> true
                else -> null
            }
        }
    }

    private fun at(day: Long, timeOfDay: String): Long? {
        val parts = timeOfDay.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val min = parts.getOrNull(1)?.toIntOrNull() ?: return null
        return Calendar.getInstance().apply {
            timeInMillis = day
            set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, min)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
