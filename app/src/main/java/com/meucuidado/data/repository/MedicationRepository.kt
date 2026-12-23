package com.meucuidado.data.repository

import android.content.Context
import com.meucuidado.data.db.dao.MedicationDao
import com.meucuidado.data.db.entity.MedicationEntity
import com.meucuidado.data.db.entity.MedicationLogEntity
import com.meucuidado.notification.AlarmScheduler
import com.meucuidado.widget.TodayWidget
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import android.util.Log
import javax.inject.Singleton

private const val TAG = "MedicationRepository"

@Singleton
class MedicationRepository @Inject constructor(
    private val medicationDao: MedicationDao,
    private val alarmScheduler: AlarmScheduler,
    @ApplicationContext private val context: Context
) {

    // Busca medicamentos ativos de um perfil
    fun getActiveMedications(profileId: Long): Flow<List<MedicationEntity>> =
        medicationDao.getActiveMedications(profileId)

    // Busca todos (ativos + encerrados) — para histórico
    fun getAllMedications(profileId: Long): Flow<List<MedicationEntity>> =
        medicationDao.getAllMedications(profileId)

    fun getMedicationById(id: Long): Flow<MedicationEntity?> =
        medicationDao.getMedicationById(id)

    // Insere medicamento E agenda o alarme
    // profileName é necessário para personalizar o texto da notificação
    suspend fun insertMedication(medication: MedicationEntity, profileName: String): Long {
        val id = medicationDao.insertMedication(medication)
        // Agenda com o id real gerado pelo banco
        alarmScheduler.scheduleMedication(medication.copy(id = id), profileName)
        return id
    }

    // Insere vários medicamentos de uma vez (ex.: leitura de receita).
    // Grava tudo numa transação e só agenda os alarmes depois que todas as linhas estiverem salvas.
    suspend fun insertMedications(medications: List<MedicationEntity>, profileName: String): List<Long> {
        val ids = medicationDao.insertMedications(medications)
        // Os registros já estão salvos. Se um alarme falhar, não tratamos como erro de salvamento:
        // o usuário tentaria de novo e duplicaria os medicamentos.
        medications.zip(ids).forEach { (medication, id) ->
            try {
                alarmScheduler.scheduleMedication(medication.copy(id = id), profileName, refreshWidget = false)
            } catch (e: Exception) {
                Log.w(TAG, "Falha ao agendar alarme do medicamento $id", e)
            }
        }
        // Uma única atualização do widget para o lote inteiro
        try { TodayWidget.refresh(context) } catch (_: Exception) {}
        return ids
    }

    // Atualiza medicamento E reagenda o alarme
    suspend fun updateMedication(medication: MedicationEntity, profileName: String) {
        medicationDao.updateMedication(medication)
        // Cancela o alarme antigo e agenda o novo com os horários atualizados
        alarmScheduler.cancelMedication(medication.id)
        alarmScheduler.scheduleMedication(medication, profileName)
    }

    // Desativa medicamento E cancela o alarme
    suspend fun deactivateMedication(medicationId: Long) {
        medicationDao.deactivateMedication(medicationId)
        alarmScheduler.cancelMedication(medicationId)
        // Atualiza o widget para não mostrar mais a dose deste medicamento
        try { TodayWidget.refresh(context) } catch (_: Exception) {}
    }

    // ── Logs ──────────────────────────────────────────────────────────

    fun getLogsForMedication(medicationId: Long): Flow<List<MedicationLogEntity>> =
        medicationDao.getLogsForMedication(medicationId)

    fun getLogsForProfileInPeriod(
        profileId: Long,
        startDate: Long,
        endDate: Long
    ): Flow<List<MedicationLogEntity>> =
        medicationDao.getLogsForProfileInPeriod(profileId, startDate, endDate)

    // Uma dose tem um registro só: marcar de novo (app ou notificação) atualiza o que já existe.
    // Devolve 0 se o medicamento não existe mais (notificação antiga de um perfil excluído).
    suspend fun saveLog(log: MedicationLogEntity): Long {
        if (medicationDao.getMedicationById(log.medicationId).first() == null) return 0L
        val existing = medicationDao.getLogForScheduledDose(log.medicationId, log.scheduledAt)
        val id = if (existing == null) medicationDao.insertLog(log)
                 else existing.id.also { medicationDao.updateLog(log.copy(id = it)) }
        // O widget mostra a próxima dose: atualiza depois de qualquer marcação
        try { TodayWidget.refresh(context) } catch (_: Exception) {}
        return id
    }

    suspend fun isDoseRegistered(medicationId: Long, scheduledAt: Long): Boolean =
        medicationDao.getLogForScheduledDose(medicationId, scheduledAt) != null

    suspend fun updateLog(log: MedicationLogEntity) {
        medicationDao.updateLog(log)
        TodayWidget.refresh(context)
    }

    suspend fun deleteLog(logId: Long) {
        medicationDao.deleteLog(logId)
        TodayWidget.refresh(context)
    }
}
