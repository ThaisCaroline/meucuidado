package com.meucuidado.notification

import android.content.Context
import java.util.TimeZone

// Anota em que fuso cada alarme de remédio foi agendado. Serve para dois casos de viagem:
// marcar como tomada uma notificação que ficou do fuso antigo, e avisar a dose cujo horário
// ficou para trás quando o relógio local adiantou.
object DoseAlarmZones {

    data class Alarm(val medicationId: Long, val time: Long, val offsetMs: Int)

    private const val KEEP_MS = 3 * 86_400_000L

    private fun prefs(context: Context) = context.getSharedPreferences("dose_alarm_zones", Context.MODE_PRIVATE)

    fun all(context: Context): List<Alarm> = prefs(context).all.mapNotNull { (key, value) ->
        val parts = key.split(":")
        val id = parts.getOrNull(0)?.toLongOrNull()
        val time = parts.getOrNull(1)?.toLongOrNull()
        if (id == null || time == null || value !is Int) null else Alarm(id, time, value)
    }

    fun offsetOf(context: Context, medicationId: Long, time: Long): Int? =
        prefs(context).all["$medicationId:$time"] as? Int

    fun remember(context: Context, medicationId: Long, time: Long) {
        prefs(context).edit().putInt("$medicationId:$time", TimeZone.getDefault().getOffset(time)).apply()
    }

    // Troca os alarmes futuros do remédio pelos novos; os que já tocaram ficam por alguns dias
    fun replace(context: Context, medicationId: Long, times: List<Long>) {
        val now = System.currentTimeMillis()
        val editor = prefs(context).edit()
        all(context)
            .filter { it.time < now - KEEP_MS || (it.medicationId == medicationId && it.time > now) }
            .forEach { editor.remove("${it.medicationId}:${it.time}") }
        times.forEach { editor.putInt("$medicationId:$it", TimeZone.getDefault().getOffset(it)) }
        editor.apply()
    }
}
