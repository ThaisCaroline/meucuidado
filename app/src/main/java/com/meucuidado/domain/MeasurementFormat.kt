package com.meucuidado.domain

import android.content.Context
import com.meucuidado.R
import com.meucuidado.data.db.entity.MeasurementEntity

// Textos e situação de uma medição, sem depender de Compose (usado pelo relatório).
object MeasurementFormat {

    fun statusOf(record: MeasurementEntity): RangeStatus = when (MeasurementType.fromCode(record.type)) {
        MeasurementType.GLUCOSE    -> MeasurementRanges.glucose(record.value, GlucoseContext.fromCode(record.context))
        MeasurementType.PRESSURE   -> MeasurementRanges.pressure(record.value, record.value2 ?: 0)
        MeasurementType.HEART_RATE -> MeasurementRanges.heartRate(record.value)
    }

    fun unit(context: Context, type: MeasurementType): String = context.getString(
        when (type) {
            MeasurementType.GLUCOSE    -> R.string.measure_unit_glucose
            MeasurementType.PRESSURE   -> R.string.measure_unit_pressure
            MeasurementType.HEART_RATE -> R.string.measure_unit_bpm
        }
    )

    // "118 mg/dL", "120/80 mmHg", "72 bpm"
    fun valueText(context: Context, record: MeasurementEntity): String {
        val type = MeasurementType.fromCode(record.type)
        return if (type == MeasurementType.PRESSURE) "${record.value}/${record.value2 ?: "-"} ${unit(context, type)}"
        else "${record.value} ${unit(context, type)}"
    }

    // Média (inteira) de uma lista do mesmo tipo; pressão sai como "135/87 mmHg"
    fun averageText(context: Context, type: MeasurementType, list: List<MeasurementEntity>): String {
        if (list.isEmpty()) return "—"
        val u = unit(context, type)
        return if (type == MeasurementType.PRESSURE)
            "${list.map { it.value }.average().toInt()}/${list.map { it.value2 ?: 0 }.average().toInt()} $u"
        else "${list.map { it.value }.average().toInt()} $u"
    }

    // Contexto da glicemia e batimentos da pressão, quando houver: "Em jejum", "72 bpm"
    fun extras(context: Context, record: MeasurementEntity): List<String> = buildList {
        record.pulse?.let { add("$it ${context.getString(R.string.measure_unit_bpm)}") }
        if (MeasurementType.fromCode(record.type) == MeasurementType.GLUCOSE) {
            add(context.getString(GlucoseContext.fromCode(record.context).labelRes))
        }
    }
}
