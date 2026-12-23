package com.meucuidado.notification

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.meucuidado.MainActivity
import com.meucuidado.R
import com.meucuidado.data.repository.ProfileRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class BirthdayAlarmReceiver : BroadcastReceiver() {

    @Inject lateinit var profileRepository: ProfileRepository
    @Inject lateinit var birthdayAlarmScheduler: BirthdayAlarmScheduler

    companion object {
        const val EXTRA_PROFILE_ID   = "profile_id"
        const val EXTRA_PROFILE_NAME = "profile_name"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val profileId   = intent.getLongExtra(EXTRA_PROFILE_ID, -1L)
        val profileName = intent.getStringExtra(EXTRA_PROFILE_NAME) ?: return
        if (profileId == -1L) return

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val tapIntent = PendingIntent.getActivity(
            context,
            NotificationChannels.NOTIFICATION_BASE_BIRTHDAY + profileId.toInt(),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, NotificationChannels.CHANNEL_BIRTHDAYS)
            .setSmallIcon(R.drawable.ic_notification)
            .privateOnLockScreen(context)
            .setContentTitle(context.getString(R.string.notif_birthday_title))
            .setContentText(context.getString(R.string.notif_birthday_body, profileName))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setContentIntent(tapIntent)
            .setAutoCancel(true)
            .build()

        // Sem permissão de notificação não há o que mostrar, mas o próximo ano ainda é agendado
        try {
            NotificationManagerCompat.from(context).notify(
                NotificationChannels.NOTIFICATION_BASE_BIRTHDAY + profileId.toInt(),
                notification
            )
        } catch (_: SecurityException) {}

        // Reagenda para o próximo ano
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val profile = profileRepository.getProfileById(profileId).first()
                if (profile != null) {
                    birthdayAlarmScheduler.scheduleBirthday(profile)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}