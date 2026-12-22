package com.meucuidado.data.repository

import com.meucuidado.data.db.dao.MeasurementDao
import com.meucuidado.data.db.entity.MeasurementEntity
import com.meucuidado.data.db.entity.MeasurementReminderEntity
import com.meucuidado.notification.MeasurementReminderScheduler
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

// Medições (glicemia, pressão, batimentos) e os lembretes diários de medir.
@Singleton
class MeasurementRepository @Inject constructor(
    private val dao: MeasurementDao,
    private val scheduler: MeasurementReminderScheduler
) {

    fun getByType(petId: Long, type: String): Flow<List<MeasurementEntity>> = dao.getByType(petId, type)

    fun getRecent(petId: Long, type: String, since: Long): Flow<List<MeasurementEntity>> = dao.getByTypeSince(petId, type, since)

    fun countBefore(petId: Long, type: String, before: Long): Flow<Int> = dao.countBefore(petId, type, before)

    suspend fun getForPeriod(petId: Long, startDate: Long, endDate: Long): List<MeasurementEntity> =
        dao.getForPeriod(petId, startDate, endDate)

    fun getForRange(petId: Long, start: Long, end: Long): Flow<List<MeasurementEntity>> = dao.getForDayFlow(petId, start, end)

    fun getEnabledRemindersFor(petId: Long): Flow<List<MeasurementReminderEntity>> = dao.getEnabledRemindersFor(petId)

    suspend fun save(measurement: MeasurementEntity): Long = dao.insert(measurement)

    suspend fun delete(id: Long) = dao.delete(id)

    // ─── Lembretes ──────────────────────────────────────────────────────────

    fun getReminders(petId: Long, type: String): Flow<List<MeasurementReminderEntity>> =
        dao.getReminders(petId, type)

    suspend fun getReminderById(id: Long): MeasurementReminderEntity? = dao.getReminderById(id)

    suspend fun getEnabledReminders(): List<MeasurementReminderEntity> = dao.getEnabledReminders()

    suspend fun addReminder(petId: Long, type: String, timeOfDay: String) {
        val id = dao.insertReminder(MeasurementReminderEntity(petId = petId, type = type, timeOfDay = timeOfDay))
        scheduler.schedule(MeasurementReminderEntity(id = id, petId = petId, type = type, timeOfDay = timeOfDay))
    }

    suspend fun setReminderEnabled(reminder: MeasurementReminderEntity, enabled: Boolean) {
        val updated = reminder.copy(enabled = enabled)
        dao.updateReminder(updated)
        if (enabled) scheduler.schedule(updated) else scheduler.cancel(updated.id)
    }

    suspend fun deleteReminder(id: Long) {
        dao.deleteReminder(id)
        scheduler.cancel(id)
    }
}
