package com.meucuidado.domain

import java.util.Calendar

// Período escolhido para o relatório. Sem teto de dias: a pessoa pode pedir "Tudo" ou datas livres.
sealed interface ReportPeriod {
    data class Days(val n: Int) : ReportPeriod
    data object All : ReportPeriod
    // start/end em ms (qualquer hora do dia; o início e o fim do dia são ajustados em resolve)
    data class Custom(val start: Long, val end: Long) : ReportPeriod

    // Devolve (início, fim) em ms: do começo do primeiro dia ao fim do último
    fun resolve(now: Long = System.currentTimeMillis()): Pair<Long, Long> = when (this) {
        // "7 dias" = hoje mais os 6 anteriores
        is Days -> startOfDay(now, -(n - 1)) to now
        All -> 0L to now
        is Custom -> startOfDay(minOf(start, end), 0) to endOfDay(maxOf(start, end))
    }

    private fun startOfDay(base: Long, plusDays: Int): Long = Calendar.getInstance().apply {
        timeInMillis = base
        add(Calendar.DAY_OF_YEAR, plusDays)
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun endOfDay(base: Long): Long = Calendar.getInstance().apply {
        timeInMillis = base
        set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999)
    }.timeInMillis
}
