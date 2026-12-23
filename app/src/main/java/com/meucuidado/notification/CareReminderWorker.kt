package com.meucuidado.notification

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.meucuidado.R
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.first
import java.util.Calendar

class CareReminderWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    companion object {
        const val WORK_NAME = "care_reminder"
    }

    override suspend fun doWork(): Result {
        val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        val lastOpen = prefs.getLong("last_app_open", 0L)
        if (System.currentTimeMillis() - lastOpen > 48L * 60 * 60 * 1000L) return Result.success()

        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            CareReminderEntryPoint::class.java
        )

        val midnightToday = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val midnightTomorrow = midnightToday + 24 * 60 * 60 * 1000L

        val profiles = entryPoint.profileRepository().getAllProfiles().first()

        profiles.forEach { profile ->
            val activeMeds = entryPoint.medicationRepository()
                .getActiveMedications(profile.id).first()
            if (activeMeds.isEmpty()) return@forEach

            val logsToday = entryPoint.medicationRepository()
                .getLogsForProfileInPeriod(profile.id, midnightToday, midnightTomorrow)
                .first()

            if (logsToday.isEmpty()) {
                val hasWater  = entryPoint.waterDao().hasLogSince(profile.id, midnightToday)
                val hasHealth = entryPoint.healthDao().hasEntrySince(profile.id, midnightToday)
                if (!hasWater && !hasHealth) {
                    showCareReminder(profile.name, profile.id, profile.sex, profile.isSelf)
                }
            }
        }

        return Result.success()
    }

    private fun showCareReminder(profileName: String, profileId: Long, sex: String, isSelf: Boolean) {
        // Perfil "Você": texto próprio, sem "dele/dela" nem o nome na frase
        val variant = if (isSelf) 0 else (1..4).random()

        val titleRes = when (variant) {
            0 -> R.string.notif_care_self_title
            1 -> R.string.notif_care_1_title
            2 -> R.string.notif_care_2_title
            3 -> R.string.notif_care_3_title
            else -> R.string.notif_care_4_title
        }
        val bodyRes = when (variant) {
            0 -> R.string.notif_care_self_body
            4 -> R.string.notif_care_4_body
            else -> if (sex == "MALE") when (variant) {
                1 -> R.string.notif_care_m1_body
                2 -> R.string.notif_care_m2_body
                else -> R.string.notif_care_m3_body
            } else when (variant) {
                1 -> R.string.notif_care_f1_body
                2 -> R.string.notif_care_f2_body
                else -> R.string.notif_care_f3_body
            }
        }

        val openIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val pendingIntent = PendingIntent.getActivity(
            context,
            NotificationChannels.NOTIFICATION_BASE_CARE + profileId.toInt(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, NotificationChannels.CHANNEL_DAILY)
            .setSmallIcon(R.drawable.ic_notification)
            .privateOnLockScreen(context)
            .setContentTitle(context.getString(titleRes, profileName))
            .setContentText(context.getString(bodyRes, profileName))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(
                NotificationChannels.NOTIFICATION_BASE_CARE + profileId.toInt(),
                notification
            )
        } catch (_: SecurityException) { }
    }
}