package com.meucuidado.data.repository

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.meucuidado.data.db.dao.WaterDao
import com.meucuidado.data.db.entity.WaterConfigEntity
import com.meucuidado.data.db.entity.WaterLogEntity
import com.meucuidado.notification.WaterReminderWorker
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

// Repositório de hidratação — centraliza o acesso ao banco para configuração de água
// e logs de ingestão, além de gerenciar os lembretes periódicos via WorkManager.
@Singleton
class WaterRepository @Inject constructor(
    private val waterDao: WaterDao,
    private val context: Context
) {

    // WorkManager é o componente do Android para tarefas periódicas em segundo plano.
    // Sobrevive a reinicializações do app — ideal para lembretes recorrentes.
    private val workManager = WorkManager.getInstance(context)

    // ─── Configuração ────────────────────────────────────────────────────────

    fun getWaterConfig(profileId: Long): Flow<WaterConfigEntity?> =
        waterDao.getWaterConfig(profileId)

    // Salva a configuração e atualiza o lembrete do WorkManager conforme as preferências
    suspend fun saveWaterConfig(config: WaterConfigEntity, profileName: String) {
        // Reutiliza o id existente para que REPLACE atualize a linha correta
        val existing = waterDao.getWaterConfig(config.profileId).first()
        val toSave = if (existing != null) config.copy(id = existing.id) else config

        waterDao.insertWaterConfig(toSave)

        if (config.remindersEnabled) {
            scheduleWaterReminder(config, profileName)
        } else {
            cancelWaterReminder(config.profileId)
        }
    }

    // Reagenda ou cancela o lembrete de água de uma configuração já salva (usado na restauração de backup)
    fun restoreReminder(config: WaterConfigEntity, profileName: String) {
        if (config.remindersEnabled) {
            scheduleWaterReminder(config, profileName)
        } else {
            cancelWaterReminder(config.profileId)
        }
    }

    suspend fun deleteWaterConfig(profileId: Long) {
        cancelWaterReminder(profileId)
        waterDao.deleteWaterConfig(profileId)
    }

    // ─── Logs de ingestão ────────────────────────────────────────────────────

    // Registros de água de um perfil em um dia específico
    // dayStart = meia-noite do dia (00:00:00), dayEnd = 23:59:59 do mesmo dia
    fun getLogsForDay(profileId: Long, dayStart: Long, dayEnd: Long): Flow<List<WaterLogEntity>> =
        waterDao.getLogsForDay(profileId, dayStart, dayEnd)

    // Total em ml bebido no dia — SQL faz a soma direto no banco (mais eficiente)
    fun getTotalForDay(profileId: Long, dayStart: Long, dayEnd: Long): Flow<Double> =
        waterDao.getTotalForDay(profileId, dayStart, dayEnd)

    // Histórico de um período para o relatório
    fun getLogsForPeriod(
        profileId: Long,
        startDate: Long,
        endDate: Long
    ): Flow<List<WaterLogEntity>> =
        waterDao.getLogsForPeriod(profileId, startDate, endDate)

    // Registra o consumo de água — cada toque no botão "+Xml" cria um novo log
    suspend fun addWaterLog(log: WaterLogEntity): Long =
        waterDao.insertLog(log)

    suspend fun updateWaterLog(log: WaterLogEntity) =
        waterDao.updateLog(log)

    // Remove um registro (caso o usuário tenha errado o valor)
    suspend fun deleteWaterLog(logId: Long) =
        waterDao.deleteLog(logId)

    // ─── WorkManager — lembretes periódicos ──────────────────────────────────

    // Agenda um lembrete periódico de água para o perfil.
    // O WorkManager garante que o lembrete seja disparado mesmo após o app ser fechado.
    private fun scheduleWaterReminder(config: WaterConfigEntity, profileName: String) {
        val inputData = Data.Builder()
            .putString(WaterReminderWorker.KEY_PROFILE_NAME,           profileName)
            .putLong(WaterReminderWorker.KEY_PROFILE_ID,               config.profileId)
            .putDouble(WaterReminderWorker.KEY_TARGET_ML,          config.dailyTargetMl)
            .putString(WaterReminderWorker.KEY_START_TIME,         config.reminderStartTime)
            .putString(WaterReminderWorker.KEY_END_TIME,           config.reminderEndTime)
            .putBoolean(WaterReminderWorker.KEY_IS_SUPER_REMINDER,  config.isSuperReminder)
            .putLong(WaterReminderWorker.KEY_INTERVAL_HOURS,       config.reminderIntervalHours.toLong())
            .build()

        val intervalHours = config.reminderIntervalHours.toLong().coerceAtLeast(1L)
        val initialDelay  = calcInitialDelayMs(config.reminderStartTime, intervalHours)

        val workRequest = PeriodicWorkRequestBuilder<WaterReminderWorker>(
            repeatInterval = intervalHours,
            repeatIntervalTimeUnit = TimeUnit.HOURS
        )
            .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
            .setInputData(inputData)
            .addTag(WaterReminderWorker.workTag(config.profileId))
            .build()

        workManager.enqueueUniquePeriodicWork(
            WaterReminderWorker.workTag(config.profileId),
            ExistingPeriodicWorkPolicy.REPLACE,
            workRequest
        )
    }

    // Calcula quantos ms faltam até a próxima ocorrência do lembrete.
    // Exemplo: início=13:00, intervalo=2h, agora=14:30 → próxima=15:00 → delay=30min
    private fun calcInitialDelayMs(startTime: String, intervalHours: Long): Long {
        val parts   = startTime.split(":")
        val hour    = parts.getOrNull(0)?.toIntOrNull() ?: 8
        val minute  = parts.getOrNull(1)?.toIntOrNull() ?: 0

        val now = System.currentTimeMillis()
        val intervalMs = intervalHours * 3_600_000L

        // Âncora = horário de início configurado hoje
        val anchor = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        // Se o horário já passou, avança pelo número mínimo de intervalos para ficar no futuro
        var next = anchor
        if (next <= now) {
            val elapsed        = now - next
            val intervalsToSkip = (elapsed + intervalMs - 1) / intervalMs  // divisão com teto
            next += intervalsToSkip * intervalMs
        }

        return (next - now).coerceAtLeast(0L)
    }

    // Cancela os lembretes de água de um perfil — chamado quando remindersEnabled = false
    fun cancelWaterReminder(profileId: Long) {
        workManager.cancelAllWorkByTag(WaterReminderWorker.workTag(profileId))
    }
}
