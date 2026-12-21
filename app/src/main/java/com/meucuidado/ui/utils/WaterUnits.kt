package com.meucuidado.ui.utils

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormatSymbols

// O banco guarda a água em mililitros (ml); a interface mostra e recebe em LITROS (L).
// Assim não precisa de migração e o histórico continua valendo.
object WaterUnits {

    private val separator: Char get() = DecimalFormatSymbols.getInstance().decimalSeparator

    // 2500.0 → "2,5" · 250.0 → "0,25" · 2000.0 → "2" (sem a unidade)
    fun formatLiters(ml: Double): String =
        BigDecimal(ml / 1000.0).setScale(2, RoundingMode.HALF_UP)
            .stripTrailingZeros().toPlainString().replace('.', separator)

    // Texto digitado em litros ("2,5" ou "2.5") → ml. Null se vazio ou inválido.
    fun parseLitersToMl(text: String): Double? =
        text.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }?.times(1000.0)

    // Filtro de digitação: só dígitos e UM separador decimal, até 2 casas, máx. 5 caracteres.
    fun filterLitersInput(raw: String): String {
        val sb = StringBuilder()
        var hasSep = false
        for (c in raw) {
            when {
                c.isDigit() -> {
                    val decimals = if (hasSep) sb.length - sb.indexOf(separator.toString()) - 1 else 0
                    if (!hasSep || decimals < 2) sb.append(c)
                }
                (c == ',' || c == '.') && !hasSep && sb.isNotEmpty() -> { sb.append(separator); hasSep = true }
            }
        }
        return sb.toString().take(5)
    }
}
