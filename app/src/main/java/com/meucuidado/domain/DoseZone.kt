package com.meucuidado.domain

import com.meucuidado.data.db.entity.MedicationLogEntity
import java.util.TimeZone

// "08:00" é hora local: a dose marcada em um fuso continua sendo a das 08:00 depois que a pessoa viaja.
// Devolve o registro no mesmo dia e horário, no fuso atual. Remédio "a cada X horas" não muda,
// porque ali o que vale é o instante.
fun MedicationLogEntity.inZone(frequencyType: String, zone: TimeZone = TimeZone.getDefault()): MedicationLogEntity {
    val savedOffset = zoneOffsetMs ?: return this
    if (frequencyType != "FIXED_TIMES") return this
    val wall = scheduledAt + savedOffset
    val time = wall - zone.getOffset(wall - zone.getOffset(wall))
    return copy(scheduledAt = time, zoneOffsetMs = zone.getOffset(time))
}
