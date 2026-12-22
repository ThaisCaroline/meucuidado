package com.meucuidado.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.meucuidado.data.db.entity.MeasurementReminderEntity
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

// Agenda e cancela os lembretes diários de medição (glicemia, pressão, batimentos).
// Mesma ideia do MealAlarmScheduler: um alarme por lembrete, reagendado pelo receiver a cada disparo.
@Singleton
class MeasurementReminderScheduler @Inject constructor(
    private val context: Context
) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun schedule(reminder: MeasurementReminderEntity) {
        if (!reminder.enabled) { cancel(reminder.id); return }
        val triggerTime = nextOccurrenceOf(reminder.timeOfDay)
        if (triggerTime <= 0L) return

        val intent = Intent(context, MeasurementReminderReceiver::class.java).apply {
            putExtra(MeasurementReminderReceiver.EXTRA_REMINDER_ID, reminder.id)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context, requestCode(reminder.id), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
            }
        } catch (e: SecurityException) {
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
        }
    }

    fun cancel(reminderId: Long) {
        val intent = Intent(context, MeasurementReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context, requestCode(reminderId), intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        pendingIntent?.let { alarmManager.cancel(it) }
    }

    // Offset alto para não colidir com os códigos de medicamento (id), refeição (10000+id) etc.
    private fun requestCode(reminderId: Long): Int = (3_000_000 + reminderId).toInt()

    // Próximo "HH:mm": hoje se ainda não passou, senão amanhã
    private fun nextOccurrenceOf(timeString: String): Long {
        val parts = timeString.split(":")
        if (parts.size != 2) return 0L
        val hour = parts[0].toIntOrNull() ?: return 0L
        val minute = parts[1].toIntOrNull() ?: return 0L
        if (hour !in 0..23 || minute !in 0..59) return 0L

        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (calendar.timeInMillis <= System.currentTimeMillis()) calendar.add(Calendar.DAY_OF_YEAR, 1)
        return calendar.timeInMillis
    }
}
