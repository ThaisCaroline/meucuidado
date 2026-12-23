package com.meucuidado.notification

import android.app.AlarmManager
import android.app.KeyguardManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.glance.appwidget.updateAll
import com.meucuidado.data.db.entity.MealLogEntity
import com.meucuidado.data.db.entity.MedicationLogEntity
import com.meucuidado.data.repository.FeedingRepository
import com.meucuidado.data.repository.MedicationRepository
import com.meucuidado.widget.TodayWidget
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import com.meucuidado.R
import com.meucuidado.ui.theme.MeuCuidadoTheme
import java.util.Calendar

@AndroidEntryPoint
class SuperReminderActivity : ComponentActivity() {

    @Inject lateinit var medicationRepository: MedicationRepository
    @Inject lateinit var feedingRepository: FeedingRepository

    companion object {
        const val EXTRA_TYPE            = "super_type"
        const val EXTRA_ID              = "super_id"
        const val EXTRA_NOTIFICATION_ID = "super_notification_id"
        const val EXTRA_PROFILE_NAME        = "super_profile_name"
        const val EXTRA_LABEL           = "super_label"
        const val EXTRA_DOSE            = "super_dose"
        const val EXTRA_SCHEDULED_AT    = "super_scheduled_at"
        const val EXTRA_AMOUNT          = "super_amount"
        const val EXTRA_OPEN_TODAY      = "super_open_today"

        const val TYPE_MEDICATION = "MEDICATION"
        const val TYPE_WATER      = "WATER"
        const val TYPE_MEAL       = "MEAL"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        super.onCreate(savedInstanceState)

        val type        = intent.getStringExtra(EXTRA_TYPE) ?: TYPE_MEDICATION
        val id          = intent.getLongExtra(EXTRA_ID, -1L)
        val notifId     = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        val profileName     = intent.getStringExtra(EXTRA_PROFILE_NAME) ?: ""
        val label       = intent.getStringExtra(EXTRA_LABEL) ?: ""
        val dose        = intent.getStringExtra(EXTRA_DOSE) ?: ""
        val scheduledAt = intent.getLongExtra(EXTRA_SCHEDULED_AT, System.currentTimeMillis())
        val amount      = intent.getDoubleExtra(EXTRA_AMOUNT, 0.0)

        if (intent.getBooleanExtra(EXTRA_OPEN_TODAY, false)) {
            cancelNotif(notifId)
            openToday(id)
            return
        }

        setContent {
            MeuCuidadoTheme {
                if (deviceLocked) LockedReminderScreen(
                    onUnlock = { getSystemService(KeyguardManager::class.java).requestDismissKeyguard(this, unlockCallback) },
                    onSnooze = {
                        cancelNotif(notifId)
                        scheduleSnooze(type, id, notifId, profileName, label, dose, scheduledAt, amount)
                        finish()
                    }
                ) else SuperReminderScreen(
                    type     = type,
                    profileName  = profileName,
                    label    = label,
                    dose     = dose,
                    onAdministered = {
                        cancelNotif(notifId)
                        if (id != -1L) {
                            CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
                                try {
                                    when (type) {
                                        TYPE_MEDICATION -> {
                                            medicationRepository.saveLog(
                                                MedicationLogEntity(
                                                    medicationId = id,
                                                    scheduledAt  = scheduledAt,
                                                    registeredAt = System.currentTimeMillis(),
                                                    status       = "TAKEN"
                                                )
                                            )
                                            TodayWidget().updateAll(applicationContext)
                                        }
                                        TYPE_MEAL -> {
                                            val midnight = Calendar.getInstance().apply {
                                                timeInMillis = scheduledAt
                                                set(Calendar.HOUR_OF_DAY, 0)
                                                set(Calendar.MINUTE, 0)
                                                set(Calendar.SECOND, 0)
                                                set(Calendar.MILLISECOND, 0)
                                            }.timeInMillis
                                            feedingRepository.saveMealLogIfAbsent(
                                                MealLogEntity(
                                                    mealId          = id,
                                                    date            = midnight,
                                                    eatenPercentage = 100,
                                                    appetiteStatus  = "ALL"
                                                )
                                            )
                                        }
                                    }
                                } catch (_: Exception) {}
                            }
                        }
                        finish()
                    },
                    onGoToToday = {
                        cancelNotif(notifId)
                        openToday(id)
                    },
                    onSnooze = {
                        cancelNotif(notifId)
                        scheduleSnooze(type, id, notifId, profileName, label, dose, scheduledAt, amount)
                        finish()
                    },
                    onDismiss = { finish() }
                )
            }
        }
    }

    // Com o aparelho bloqueado, nome e remédio não aparecem
    private var deviceLocked by mutableStateOf(false)

    private val unlockCallback = object : KeyguardManager.KeyguardDismissCallback() {
        override fun onDismissSucceeded() { deviceLocked = false }
    }

    override fun onResume() {
        super.onResume()
        deviceLocked = getSystemService(KeyguardManager::class.java).isKeyguardLocked
    }

    private fun openToday(profileId: Long) {
        packageManager.getLaunchIntentForPackage(packageName)?.let {
            it.putExtra("open_today_profile_id", profileId)
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            startActivity(it)
        }
        finish()
    }

    private fun cancelNotif(notifId: Int) {
        if (notifId != -1) NotificationManagerCompat.from(this).cancel(notifId)
    }

    private fun scheduleSnooze(
        type: String, id: Long, notifId: Int,
        profileName: String, label: String, dose: String, scheduledAt: Long, amount: Double
    ) {
        val snoozeIntent = Intent(this, SuperReminderSnoozeReceiver::class.java).apply {
            putExtra(EXTRA_TYPE, type)
            putExtra(EXTRA_ID, id)
            putExtra(EXTRA_NOTIFICATION_ID, notifId)
            putExtra(EXTRA_PROFILE_NAME, profileName)
            putExtra(EXTRA_LABEL, label)
            putExtra(EXTRA_DOSE, dose)
            putExtra(EXTRA_SCHEDULED_AT, scheduledAt)
            putExtra(EXTRA_AMOUNT, amount)
        }
        val pending = PendingIntent.getBroadcast(
            this,
            50000 + notifId,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerAt = System.currentTimeMillis() + 10 * 60 * 1000L
        try {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                    if (alarmManager.canScheduleExactAlarms())
                        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
                    else alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAt, pending)
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ->
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
                else -> alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            }
        } catch (e: SecurityException) {
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        }
    }
}

@Composable
private fun LockedReminderScreen(onUnlock: () -> Unit, onSnooze: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.75f)),
        contentAlignment = Alignment.Center
    ) {
        Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp), shape = RoundedCornerShape(20.dp)) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(stringResource(R.string.notif_hidden_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Button(onClick = onUnlock, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.super_reminder_see_details))
                }
                OutlinedButton(onClick = onSnooze, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.super_reminder_snooze))
                }
            }
        }
    }
}

@Composable
private fun SuperReminderScreen(
    type: String,
    profileName: String,
    label: String,
    dose: String,
    onAdministered: () -> Unit,
    onGoToToday: () -> Unit,
    onSnooze: () -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.75f)),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier  = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            shape     = RoundedCornerShape(20.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier              = Modifier.padding(24.dp),
                horizontalAlignment   = Alignment.CenterHorizontally,
                verticalArrangement   = Arrangement.spacedBy(12.dp)
            ) {
                Text(text = "🔔", fontSize = 48.sp, textAlign = TextAlign.Center)

                if (profileName.isNotBlank()) {
                    Text(
                        text  = profileName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text        = label,
                    style       = MaterialTheme.typography.headlineSmall,
                    fontWeight  = FontWeight.Bold,
                    textAlign   = TextAlign.Center
                )

                if (dose.isNotBlank()) {
                    Text(
                        text      = dose,
                        style     = MaterialTheme.typography.bodyLarge,
                        color     = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(Modifier.height(4.dp))

                if (type == SuperReminderActivity.TYPE_WATER) {
                    Button(
                        onClick  = onGoToToday,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(stringResource(R.string.super_reminder_water_ok)) }
                } else {
                    val administeredLabel = when (type) {
                        SuperReminderActivity.TYPE_MEAL -> stringResource(R.string.super_reminder_meal_given)
                        else                            -> stringResource(R.string.super_reminder_administered)
                    }
                    Button(
                        onClick  = onAdministered,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(administeredLabel) }
                }

                OutlinedButton(
                    onClick  = onSnooze,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.super_reminder_snooze)) }

                TextButton(
                    onClick  = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.action_dismiss)) }
            }
        }
    }
}
