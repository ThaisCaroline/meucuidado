package com.meucuidado.domain

import androidx.annotation.StringRes
import com.meucuidado.R

// Tipos de medição suportados e seus limites de digitação.
enum class MeasurementType(
    val code: String,
    @StringRes val labelRes: Int
) {
    GLUCOSE("GLUCOSE", R.string.measure_type_glucose),
    PRESSURE("PRESSURE", R.string.measure_type_pressure),
    HEART_RATE("HEART_RATE", R.string.measure_type_heart_rate);

    companion object {
        fun fromCode(code: String): MeasurementType = entries.firstOrNull { it.code == code } ?: GLUCOSE
    }
}

// Contexto da glicemia: o mesmo valor significa coisas diferentes em jejum e depois de comer.
enum class GlucoseContext(val code: String, @StringRes val labelRes: Int) {
    FASTING("FASTING", R.string.measure_ctx_fasting),
    BEFORE_MEAL("BEFORE_MEAL", R.string.measure_ctx_before_meal),
    AFTER_MEAL("AFTER_MEAL", R.string.measure_ctx_after_meal),
    OTHER("OTHER", R.string.measure_ctx_other);

    companion object {
        fun fromCode(code: String?): GlucoseContext = entries.firstOrNull { it.code == code } ?: OTHER
    }
}

// Limites aceitos na digitação (valores fisiologicamente possíveis; protege contra erro de digitação).
object MeasurementLimits {
    const val GLUCOSE_MIN = 20;   const val GLUCOSE_MAX = 600   // mg/dL
    const val SYSTOLIC_MIN = 50;  const val SYSTOLIC_MAX = 260  // mmHg
    const val DIASTOLIC_MIN = 30; const val DIASTOLIC_MAX = 160 // mmHg
    const val HEART_MIN = 20;     const val HEART_MAX = 250     // bpm
    const val NOTES_MAX = 100
    const val MAX_DIGITS = 3
}

// Situação de um valor em relação à faixa de referência. É só informativa:
// o app NÃO diagnostica; a orientação do médico é sempre a que vale.
enum class RangeStatus(@StringRes val labelRes: Int, @StringRes val shortRes: Int) {
    LOW(R.string.measure_status_low, R.string.measure_status_low_short),
    NORMAL(R.string.measure_status_normal, R.string.measure_status_normal_short),
    ELEVATED(R.string.measure_status_elevated, R.string.measure_status_elevated_short),
    HIGH(R.string.measure_status_high, R.string.measure_status_high_short)
}

object MeasurementRanges {

    // Glicemia em mg/dL. Depois de comer (2 h) a referência é mais alta do que em jejum.
    fun glucose(value: Int, context: GlucoseContext): RangeStatus = when {
        value < 70 -> RangeStatus.LOW
        context == GlucoseContext.AFTER_MEAL -> when {
            value < 140 -> RangeStatus.NORMAL
            value < 200 -> RangeStatus.ELEVATED
            else -> RangeStatus.HIGH
        }
        else -> when {
            value < 100 -> RangeStatus.NORMAL
            value < 126 -> RangeStatus.ELEVATED
            else -> RangeStatus.HIGH
        }
    }

    // Pressão em mmHg (faixas das diretrizes brasileiras para adultos).
    fun pressure(systolic: Int, diastolic: Int): RangeStatus = when {
        systolic < 90 || diastolic < 60 -> RangeStatus.LOW
        systolic >= 140 || diastolic >= 90 -> RangeStatus.HIGH
        systolic >= 130 || diastolic >= 85 -> RangeStatus.ELEVATED
        else -> RangeStatus.NORMAL
    }

    // Batimentos em repouso (bpm), adultos.
    fun heartRate(bpm: Int): RangeStatus = when {
        bpm < 60 -> RangeStatus.LOW
        bpm <= 100 -> RangeStatus.NORMAL
        bpm <= 120 -> RangeStatus.ELEVATED
        else -> RangeStatus.HIGH
    }
}

// Regra de validação única (tela de Medições e seção "Medições hoje" usam a mesma)
object MeasurementRules {
    fun isValid(type: MeasurementType, value: Int?, value2: Int?, pulse: Int?): Boolean {
        if (value == null) return false
        return when (type) {
            MeasurementType.GLUCOSE ->
                value in MeasurementLimits.GLUCOSE_MIN..MeasurementLimits.GLUCOSE_MAX
            MeasurementType.PRESSURE ->
                value in MeasurementLimits.SYSTOLIC_MIN..MeasurementLimits.SYSTOLIC_MAX &&
                    value2 != null && value2 in MeasurementLimits.DIASTOLIC_MIN..MeasurementLimits.DIASTOLIC_MAX &&
                    value2 < value &&
                    (pulse == null || pulse in MeasurementLimits.HEART_MIN..MeasurementLimits.HEART_MAX)
            MeasurementType.HEART_RATE ->
                value in MeasurementLimits.HEART_MIN..MeasurementLimits.HEART_MAX
        }
    }
}
