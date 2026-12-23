package com.meucuidado.domain

import com.meucuidado.data.db.entity.MedicationEntity
import com.meucuidado.data.db.entity.MedicationLogEntity
import com.meucuidado.ui.screens.today.DoseScheduler
import java.util.Calendar

data class DoseCount(val taken: Int, val due: Int) {
    operator fun plus(other: DoseCount) = DoseCount(taken + other.taken, due + other.due)
}

// Adesão por dia: conta as doses PREVISTAS até agora, e não só as que a pessoa marcou.
object Adherence {

    // Chave = meia-noite do dia. Dias sem nenhuma dose ficam de fora.
    fun byDay(
        med: MedicationEntity,
        logs: List<MedicationLogEntity>,
        periodStart: Long,
        until: Long
    ): Map<Long, DoseCount> {
        val logsByDay = logs
            .filter { it.medicationId == med.id && it.scheduledAt in periodStart..until }
            .groupBy { startOfDay(it.scheduledAt) }

        val result = sortedMapOf<Long, DoseCount>()
        val day = Calendar.getInstance().apply { timeInMillis = startOfDay(maxOf(periodStart, med.startDate)) }
        while (day.timeInMillis <= until) {
            val start = day.timeInMillis
            day.add(Calendar.DAY_OF_YEAR, 1)
            val expected = DoseScheduler.calculateDosesForDay(med, start, day.timeInMillis - 1)
                .count { it >= med.startDate && it <= until }
            if (expected > 0) result[start] = DoseCount(0, expected)
        }
        // Se o horário do remédio foi editado, os registros antigos não batem com o previsto:
        // vale o maior dos dois, para não contar a mesma dose duas vezes.
        logsByDay.forEach { (key, dayLogs) ->
            result[key] = DoseCount(
                taken = dayLogs.count { it.status == "TAKEN" },
                due = maxOf(result[key]?.due ?: 0, dayLogs.size)
            )
        }
        return result
    }

    fun total(days: Map<Long, DoseCount>): DoseCount = days.values.fold(DoseCount(0, 0), DoseCount::plus)

    private fun startOfDay(time: Long): Long = Calendar.getInstance().apply {
        timeInMillis = time
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}
