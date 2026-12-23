package com.meucuidado.domain

import com.meucuidado.data.db.entity.MeasurementEntity
import java.util.Calendar
import kotlin.math.roundToInt

// Gráficos de período longo: em vez de centenas de pontos embolados, um ponto médio por dia, semana ou mês.
// Só afeta o desenho; listas, tabelas e PDF continuam com todas as medições.
object MeasurementAverages {

    enum class Step { NONE, DAY, WEEK, MONTH }

    private const val MAX_RAW_POINTS = 40
    private const val MAX_DAY_POINTS = 40
    private const val MAX_WEEK_DAYS = 200

    // `list` já vem em ordem cronológica e é de um único tipo
    fun forChart(list: List<MeasurementEntity>): Pair<Step, List<MeasurementEntity>> {
        if (list.size <= MAX_RAW_POINTS) return Step.NONE to list
        val days = list.map { startOf(it.measuredAt, Step.DAY) }.distinct().size
        val step = when {
            days <= MAX_DAY_POINTS -> Step.DAY
            days <= MAX_WEEK_DAYS -> Step.WEEK
            else -> Step.MONTH
        }
        val averaged = list.groupBy { startOf(it.measuredAt, step) }.toSortedMap().map { (start, group) ->
            group.first().copy(
                measuredAt = start,
                value = group.map { it.value }.average().roundToInt(),
                value2 = group.mapNotNull { it.value2 }.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
                pulse = null,
                context = null,
                notes = null,
                reminderId = null
            )
        }
        return step to averaged
    }

    private fun startOf(t: Long, step: Step): Long = Calendar.getInstance().apply {
        timeInMillis = t
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        when (step) {
            Step.WEEK -> {
                firstDayOfWeek = Calendar.MONDAY
                set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            }
            Step.MONTH -> set(Calendar.DAY_OF_MONTH, 1)
            else -> {}
        }
    }.timeInMillis

    fun labelRes(step: Step): Int? = when (step) {
        Step.NONE -> null
        Step.DAY -> com.meucuidado.R.string.measure_average_day
        Step.WEEK -> com.meucuidado.R.string.measure_average_week
        Step.MONTH -> com.meucuidado.R.string.measure_average_month
    }
}
