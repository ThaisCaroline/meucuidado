package com.meucuidado.domain

import androidx.annotation.StringRes
import com.meucuidado.R

// Áreas do relatório: cada uma gera o seu próprio relatório (tela, texto e PDF).
enum class ReportArea(
    val code: String,
    @StringRes val labelRes: Int,
    @StringRes val descRes: Int
) {
    MEDICATION("medication", R.string.report_area_medication, R.string.report_area_medication_desc),
    MEALS("meals", R.string.report_area_meals, R.string.report_area_meals_desc),
    WATER("water", R.string.report_area_water, R.string.report_area_water_desc),
    MEASUREMENTS("measurements", R.string.report_area_measurements, R.string.report_area_measurements_desc),
    WEIGHT("weight", R.string.report_area_weight, R.string.report_area_weight_desc),
    DIARY("diary", R.string.report_area_diary, R.string.report_area_diary_desc),
    EVENTS("events", R.string.report_area_events, R.string.report_area_events_desc);

    companion object {
        fun fromCode(code: String?): ReportArea = entries.firstOrNull { it.code == code } ?: MEDICATION
    }
}
