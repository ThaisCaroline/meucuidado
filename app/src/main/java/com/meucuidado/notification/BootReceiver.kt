package com.meucuidado.notification

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.meucuidado.data.repository.FeedingRepository
import com.meucuidado.data.repository.MeasurementRepository
import com.meucuidado.data.repository.MedicationRepository
import com.meucuidado.data.repository.ProfileRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.TimeZone
import javax.inject.Inject

// BootReceiver reagenda os alarmes após reiniciar o celular e quando o fuso horário muda.
// Por que é necessário: o AlarmManager não persiste os alarmes após reinicializações.
// Todo alarme agendado com setExactAndAllowWhileIdle() é apagado quando o dispositivo
// desliga. Este receiver recria todos os alarmes ao religar o celular.
//
// Obs: O WorkManager (usado pelos lembretes de água) já persiste sozinho após reboot —
// o Android reagenda seus workers automaticamente. Por isso, água não precisa ser tratada aqui.
@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {

    // Hilt injeta os repositórios automaticamente graças ao @AndroidEntryPoint acima.
    // Em BroadcastReceiver, a injeção usa lateinit var (não construtor).
    @Inject lateinit var profileRepository: ProfileRepository
    @Inject lateinit var medicationRepository: MedicationRepository
    @Inject lateinit var feedingRepository: FeedingRepository
    @Inject lateinit var measurementRepository: MeasurementRepository
    @Inject lateinit var measurementReminderScheduler: MeasurementReminderScheduler
    @Inject lateinit var alarmScheduler: AlarmScheduler
    @Inject lateinit var mealAlarmScheduler: MealAlarmScheduler
    @Inject lateinit var birthdayAlarmScheduler: BirthdayAlarmScheduler

    override fun onReceive(context: Context, intent: Intent) {
        // Filtra para garantir que só processamos o boot — o receiver pode receber
        // outros broadcasts dependendo da configuração do sistema
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED &&
            // "08:00" é hora local: em outro fuso o alarme já agendado tocaria na hora errada
            intent.action != Intent.ACTION_TIMEZONE_CHANGED
        ) return

        ReEngagementReceiver.schedule(context)

        // onReceive() roda na thread principal e tem limite de tempo (~10s).
        // goAsync() estende esse limite e libera a thread principal imediatamente.
        // O Android só "mata" o processo depois que pendingResult.finish() for chamado.
        val pendingResult = goAsync()

        // SupervisorJob garante que uma falha em um filho não cancela os outros.
        // Dispatchers.IO usa threads otimizadas para operações de banco de dados.
        val zoneChanged = intent.action == Intent.ACTION_TIMEZONE_CHANGED
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                // Antes de reagendar, que substitui os alarmes pendentes
                if (zoneChanged) avisarDosesPuladas(context)
                reagendarTodosOsAlarmes()
            } finally {
                // SEMPRE chamar finish() para liberar o BroadcastReceiver,
                // mesmo se ocorrer uma exceção
                pendingResult.finish()
            }
        }
    }

    // Percorre todos os perfis e reagenda medicamentos, refeições e aniversários de cada um.
    private suspend fun reagendarTodosOsAlarmes() {
        measurementRepository.getEnabledReminders().forEach { measurementReminderScheduler.schedule(it) }

        val profiles = profileRepository.getAllProfiles().first()

        profiles.forEach { profile ->
            reagendarMedicamentos(profile.id, profile.name)
            reagendarRefeicoes(profile.id, profile.name)
            if (profile.birthDate != null) birthdayAlarmScheduler.scheduleBirthday(profile)
        }
    }

    // Viajando para leste, o relógio adianta e um "08:00" ainda não avisado pode já ter passado.
    // O receiver do alarme confere se a dose já foi marcada antes de mostrar o aviso.
    private suspend fun avisarDosesPuladas(context: Context) {
        val now = System.currentTimeMillis()
        val profileNames = profileRepository.getAllProfiles().first().associate { it.id to it.name }
        DoseAlarmZones.all(context).filter { it.time > now }.forEach { alarm ->
            val med = medicationRepository.getMedicationById(alarm.medicationId).first() ?: return@forEach
            if (med.frequencyType != "FIXED_TIMES") return@forEach
            val wall = alarm.time + alarm.offsetMs
            val newTime = wall - TimeZone.getDefault().getOffset(wall)
            if (newTime <= now) alarmScheduler.notifyNow(med, profileNames[med.profileId].orEmpty(), newTime)
        }
    }

    private suspend fun reagendarMedicamentos(profileId: Long, profileName: String) {
        val medications = medicationRepository.getActiveMedications(profileId).first()
        val now = System.currentTimeMillis()

        medications.forEach { med ->
            // Não reagenda tratamentos já encerrados pela data de fim
            if (med.endDate != null && med.endDate < now) return@forEach
            alarmScheduler.scheduleMedication(med, profileName)
        }
    }

    private suspend fun reagendarRefeicoes(profileId: Long, profileName: String) {
        val plans = feedingRepository.getActiveMealPlans(profileId).first()
        plans.filter { it.reminderEnabled }.forEach { plan ->
            val meals = feedingRepository.getMealsForPlan(plan.id).first()
            meals.forEach { meal -> mealAlarmScheduler.scheduleMeal(meal, profileName, plan.isSuperReminder) }
        }
    }
}
