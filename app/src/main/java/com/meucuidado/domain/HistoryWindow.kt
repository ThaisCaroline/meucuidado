package com.meucuidado.domain

import java.util.Calendar

// Quanto do histórico aparece nas LISTAS e GRÁFICOS do app: os últimos 12 meses.
// Nada é apagado: o que for mais antigo continua no banco, no backup e nos relatórios.
object HistoryWindow {
    const val MONTHS = 12

    // Início da janela: meia-noite de 12 meses atrás
    fun cutoff(now: Long = System.currentTimeMillis()): Long = Calendar.getInstance().apply {
        timeInMillis = now
        add(Calendar.MONTH, -MONTHS)
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}
