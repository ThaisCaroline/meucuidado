package com.meucuidado.domain

import com.meucuidado.data.db.entity.MedicationEntity
import com.meucuidado.ui.screens.today.DoseScheduler
import java.util.Calendar

data class WidgetDose(val med: MedicationEntity, val time: Long)

// due = já passou da hora e ninguém marcou (mais antiga primeiro); next = a próxima que ainda vai chegar
data class WidgetDoses(val due: List<WidgetDose>, val next: WidgetDose?) {
    // Próximo instante em que o que está escrito no widget deixa de valer
    fun nextChange(now: Long): Long {
        val midnight = Calendar.getInstance().apply {
            timeInMillis = now
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis   // "amanhã" vira "hoje", "hoje" vira "ontem"
        val changes = mutableListOf(midnight)
        next?.let {
            changes += it.time - SOON_MS        // aparece o botão "Tomei"
            changes += it.time                  // chegou a hora
        }
        due.forEach {
            changes += it.time + SOON_MS        // passa a "Atrasado"
            changes += it.time + DUE_WINDOW_MS  // sai do widget
        }
        return changes.filter { it > now }.minOf { it }
    }

    companion object {
        const val SOON_MS = 30 * 60_000L        // tolerância antes e depois do horário
        const val DUE_WINDOW_MS = 24 * 3_600_000L   // depois de um dia a dose sai do widget (continua no relatório)
        private const val LOOK_AHEAD_DAYS = 31      // o maior intervalo aceito é de 30 dias

        // registered = pares (medicamento, horário) que já têm qualquer marcação
        fun compute(medications: List<MedicationEntity>, registered: Set<Pair<Long, Long>>, now: Long): WidgetDoses {
            val due = mutableListOf<WidgetDose>()
            var next: WidgetDose? = null
            medications.filter { it.isActive && !it.hasEnded(now - DUE_WINDOW_MS) }.forEach { med ->
                val day = Calendar.getInstance().apply {
                    timeInMillis = now - DUE_WINDOW_MS
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }
                var found = false
                var days = 0
                while (!found && days <= LOOK_AHEAD_DAYS + 1) {
                    val start = day.timeInMillis
                    day.add(Calendar.DAY_OF_YEAR, 1)
                    days++
                    DoseScheduler.calculateDosesForDay(med, start, day.timeInMillis - 1)
                        .sorted()
                        .filter { it >= med.startDate && it > now - DUE_WINDOW_MS && (med.id to it) !in registered }
                        .forEach { time ->
                            if (time <= now) due += WidgetDose(med, time)
                            else if (!found) {
                                found = true
                                if (next.let { it == null || time < it.time }) next = WidgetDose(med, time)
                            }
                        }
                }
            }
            return WidgetDoses(due.sortedBy { it.time }, next)
        }
    }
}
