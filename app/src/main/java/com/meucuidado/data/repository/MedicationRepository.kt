package com.meucuidado.data.repository

import android.content.Context
import com.meucuidado.domain.inZone
import com.meucuidado.data.db.dao.MedicationDao
import com.meucuidado.data.db.entity.MedicationEntity
import com.meucuidado.data.db.entity.MedicationLogEntity
import com.meucuidado.notification.AlarmScheduler
import com.meucuidado.notification.DoseAlarmZones
import com.meucuidado.widget.TodayWidget
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import android.util.Log
import javax.inject.Singleton

private const val TAG = "MedicationRepository"

@Singleton
private const val ZONE_MARGIN_MS = 2 * 86_400_000L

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
        // Busca com folga e filtra depois de converter: o fuso pode ter mudado desde o registro
        medicationDao.getLogsForProfileInPeriod(
            profileId,
            startDate - ZONE_MARGIN_MS,
            if (endDate > Long.MAX_VALUE - ZONE_MARGIN_MS) Long.MAX_VALUE else endDate + ZONE_MARGIN_MS
        ).map { rows ->
            rows.map { it.log.inZone(it.frequencyType) }
                .filter { it.scheduledAt in startDate..endDate }
                .sortedBy { it.scheduledAt }
        }

    // O registro de uma dose, comparando pelo horário já convertido para o fuso atual
    private suspend fun findDoseLog(medication: MedicationEntity, scheduledAt: Long): MedicationLogEntity? =
        medicationDao.getLogsForMedication(medication.id).first()
            .find { it.inZone(medication.frequencyType).scheduledAt == scheduledAt }

    // Uma dose tem um registro só: marcar de novo (app ou notificação) atualiza o que já existe.
    // Devolve 0 se o medicamento não existe mais (notificação antiga de um perfil excluído).
    suspend fun saveLog(log: MedicationLogEntity): Long {
        val medication = medicationDao.getMedicationById(log.medicationId).first() ?: return 0L
        // Notificação que ficou de outro fuso: vale o fuso em que o alarme foi agendado
        val entry = DoseAlarmZones.offsetOf(context, medication.id, log.scheduledAt)
            ?.let { log.copy(zoneOffsetMs = it) } ?: log
        val existing = findDoseLog(medication, entry.inZone(medication.frequencyType).scheduledAt)
        val id = if (existing == null) medicationDao.insertLog(entry)
                 else existing.id.also { medicationDao.updateLog(entry.copy(id = it)) }
        // O widget mostra a próxima dose: atualiza depois de qualquer marcação
        try { TodayWidget.refresh(context) } catch (_: Exception) {}
        return id
    }

    suspend fun isDoseRegistered(medicationId: Long, scheduledAt: Long): Boolean {
        val medication = medicationDao.getMedicationById(medicationId).first() ?: return false
        return findDoseLog(medication, scheduledAt) != null
    }

    suspend fun updateLog(log: MedicationLogEntity) {
        medicationDao.updateLog(log)
        TodayWidget.refresh(context)
    }

    suspend fun deleteLog(logId: Long) {
        medicationDao.deleteLog(logId)
        TodayWidget.refresh(context)
    }
}
