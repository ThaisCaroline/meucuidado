package com.meucuidado.domain

import android.content.Context
import com.meucuidado.R

// Avaliação da alimentação do dia.
// O app NÃO calcula meta calórica automática: a meta (opcional) é digitada pela pessoa
// ou definida por nutricionista/médico.
object EnergyCalculator {
    // Avalia o consumo diário em relação à meta
    // Retorna um status para exibir no resumo do dia
    fun evaluateDailyIntake(eatenPercentageAvg: Int): FeedingStatus = when {
        eatenPercentageAvg == 0   -> FeedingStatus.DID_NOT_EAT
        eatenPercentageAvg < 50   -> FeedingStatus.BELOW_MINIMUM
        eatenPercentageAvg > 110  -> FeedingStatus.ABOVE_RECOMMENDED
        else                      -> FeedingStatus.SUFFICIENT
    }
}

// Status de alimentação do dia — usado na tela de resumo
enum class FeedingStatus {
    SUFFICIENT,          // ✅ Comeu o suficiente
    BELOW_MINIMUM,       // ⚠️ Comeu abaixo do mínimo
    ABOVE_RECOMMENDED,   // ⚠️ Comeu acima do recomendado
    DID_NOT_EAT          // ❌ Não comeu
}

// Retorna o texto e emoji de cada status para exibir na tela
fun FeedingStatus.toDisplayText(context: Context): String = when (this) {
    FeedingStatus.SUFFICIENT         -> context.getString(R.string.form_energy_sufficient)
    FeedingStatus.BELOW_MINIMUM      -> context.getString(R.string.form_energy_below_min)
    FeedingStatus.ABOVE_RECOMMENDED  -> context.getString(R.string.form_energy_above)
    FeedingStatus.DID_NOT_EAT        -> context.getString(R.string.form_energy_did_not_eat)
}
