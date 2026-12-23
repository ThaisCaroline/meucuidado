package com.meucuidado.notification

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.meucuidado.R
import com.meucuidado.data.repository.MeasurementRepository
import com.meucuidado.data.repository.ProfileRepository
import com.meucuidado.domain.MeasurementType
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

// Recebe o alarme diário de medição, mostra a notificação e reagenda o próximo dia.
@AndroidEntryPoint
class MeasurementReminderReceiver : BroadcastReceiver() {

    @Inject lateinit var measurementRepository: MeasurementRepository
    @Inject lateinit var profileRepository: ProfileRepository
    @Inject lateinit var scheduler: MeasurementReminderScheduler

    companion object {
        const val EXTRA_REMINDER_ID = "measurement_reminder_id"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
        if (reminderId == -1L) return

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                // Lembrete apagado ou desligado: não notifica nem reagenda
                val reminder = measurementRepository.getReminderById(reminderId) ?: return@launch
                if (!reminder.enabled) return@launch
                val profile = profileRepository.getProfileById(reminder.profileId).first() ?: return@launch

                val typeName = context.getString(MeasurementType.fromCode(reminder.type).labelRes)
                val body = if (profile.isSelf) context.getString(R.string.notif_measure_body_self)
                           else context.getString(R.string.notif_measure_body_other, profile.name)

                val openApp = context.packageManager.getLaunchIntentForPackage(context.packageName)
                val contentIntent = PendingIntent.getActivity(
                    context, (NotificationChannels.NOTIFICATION_BASE_MEASURE + reminderId).toInt(), openApp,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val notification = NotificationCompat.Builder(context, NotificationChannels.CHANNEL_MEASUREMENTS)
                    .setSmallIcon(R.drawable.ic_notification)
                    .privateOnLockScreen(context)
                    .setContentTitle(context.getString(R.string.notif_measure_title, typeName))
                    .setContentText(body)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setDefaults(NotificationCompat.DEFAULT_ALL)
                    .setContentIntent(contentIntent)
                    .setAutoCancel(true)
                    .build()
                try {
                    NotificationManagerCompat.from(context)
                        .notify((NotificationChannels.NOTIFICATION_BASE_MEASURE + reminderId).toInt(), notification)
                } catch (_: SecurityException) {}

                scheduler.schedule(reminder)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
