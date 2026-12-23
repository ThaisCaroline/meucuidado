package com.meucuidado.domain

import com.meucuidado.data.db.entity.MedicationEntity

// endDate é EXCLUSIVO: início + N dias. Um tratamento de 7 dias que começa à meia-noite
// do dia 1 termina à meia-noite do dia 8 — nada acontece no dia 8.

// Há dose neste instante? (false depois do fim do tratamento)
fun MedicationEntity.isWithinTreatment(time: Long): Boolean =
    isContinuous || endDate?.let { time < it } != false

fun MedicationEntity.hasEnded(now: Long = System.currentTimeMillis()): Boolean =
    !isContinuous && endDate?.let { it <= now } == true

// Último instante do tratamento — é a data que deve aparecer na tela como "até"
fun lastTreatmentMoment(endDate: Long): Long = endDate - 1
