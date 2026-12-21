package com.meucuidado.ui.utils

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormatSymbols

// 62.0 → "62" · 62.5 → "62,5" · 62.35 → "62,35" (separador conforme o idioma do aparelho)
fun formatKg(kg: Double): String =
    BigDecimal(kg).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
        .replace('.', DecimalFormatSymbols.getInstance().decimalSeparator)
