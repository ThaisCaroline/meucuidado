package com.meucuidado.domain

import android.content.Context
import com.meucuidado.R

// Avaliação da hidratação do dia em relação à meta que a própria pessoa (ou o médico) definiu.
// O app NÃO sugere meta automática: cada pessoa tem uma necessidade diferente (peso, clima,
// atividade, doenças) e a orientação do médico prevalece.
object WaterCalculator {

    // Calcula o percentual de hidratação do dia em relação à meta
    // Retorna 0–100+ (pode ultrapassar 100 se a pessoa bebeu mais que a meta)
    fun hydrationPercentage(consumedMl: Double, targetMl: Double): Int {
        if (targetMl <= 0) return 0
        return ((consumedMl / targetMl) * 100).toInt()
    }

    // Avalia o status de hidratação do dia
    fun evaluateHydration(consumedMl: Double, targetMl: Double): HydrationStatus {
        val pct = hydrationPercentage(consumedMl, targetMl)
        return when {
            consumedMl == 0.0 -> HydrationStatus.NO_RECORD
            pct < 50          -> HydrationStatus.BELOW_MINIMUM
            pct < 80          -> HydrationStatus.PARTIAL
            pct > 120         -> HydrationStatus.ABOVE_RECOMMENDED
            else              -> HydrationStatus.SUFFICIENT
        }
    }
}

// Status de hidratação do dia — usado no card de resumo
enum class HydrationStatus {
    SUFFICIENT,          // Hidratação adequada
    PARTIAL,             // Bebeu, mas ainda abaixo da meta
    BELOW_MINIMUM,       // Muito abaixo — alerta
    ABOVE_RECOMMENDED,   // Acima da meta
    NO_RECORD            // Nenhum registro no dia
}

// Texto de exibição para cada status
fun HydrationStatus.toDisplayText(context: Context): String = when (this) {
    HydrationStatus.SUFFICIENT        -> context.getString(R.string.hydration_sufficient)
    HydrationStatus.PARTIAL           -> context.getString(R.string.hydration_partial)
    HydrationStatus.BELOW_MINIMUM     -> context.getString(R.string.hydration_below_minimum)
    HydrationStatus.ABOVE_RECOMMENDED -> context.getString(R.string.hydration_above_recommended)
    HydrationStatus.NO_RECORD         -> context.getString(R.string.hydration_no_record)
}
