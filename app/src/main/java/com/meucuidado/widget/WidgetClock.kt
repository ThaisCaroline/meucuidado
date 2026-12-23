package com.meucuidado.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

// O widget tem o próprio despertador: cada vez que é desenhado, marca o próximo instante em que o
// texto dele deixa de valer. Não depende do lembrete do remédio estar ligado.
object WidgetClock {

    fun scheduleAt(context: Context, time: Long) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val pending = PendingIntent.getBroadcast(
            context, 0, Intent(context, WidgetUpdateReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        // RTC (sem WAKEUP): com o celular dormindo, atualiza assim que ele acordar, sem gastar bateria
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()
        try {
            if (exact) alarms.setExact(AlarmManager.RTC, time, pending) else alarms.set(AlarmManager.RTC, time, pending)
        } catch (_: SecurityException) {
            alarms.set(AlarmManager.RTC, time, pending)
        }
    }
}

// Recebe o despertador acima e as mudanças de hora e de fuso do aparelho
class WidgetUpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try { TodayWidget.refresh(context.applicationContext) } finally { pendingResult.finish() }
        }
    }
}
