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

    fun getByType(profileId: Long, type: String): Flow<List<MeasurementEntity>> = dao.getByType(profileId, type)

    fun getRecent(profileId: Long, type: String, since: Long): Flow<List<MeasurementEntity>> = dao.getByTypeSince(profileId, type, since)

    fun countBefore(profileId: Long, type: String, before: Long): Flow<Int> = dao.countBefore(profileId, type, before)

    suspend fun getForPeriod(profileId: Long, startDate: Long, endDate: Long): List<MeasurementEntity> =
        dao.getForPeriod(profileId, startDate, endDate)

    fun getForRange(profileId: Long, start: Long, end: Long): Flow<List<MeasurementEntity>> = dao.getForDayFlow(profileId, start, end)

    fun getEnabledRemindersFor(profileId: Long): Flow<List<MeasurementReminderEntity>> = dao.getEnabledRemindersFor(profileId)

    suspend fun save(measurement: MeasurementEntity): Long = dao.insert(measurement)

    suspend fun delete(id: Long) = dao.delete(id)

    // ─── Lembretes ──────────────────────────────────────────────────────────

    fun getReminders(profileId: Long, type: String): Flow<List<MeasurementReminderEntity>> =
        dao.getReminders(profileId, type)

    suspend fun getReminderById(id: Long): MeasurementReminderEntity? = dao.getReminderById(id)

    suspend fun getEnabledReminders(): List<MeasurementReminderEntity> = dao.getEnabledReminders()

    suspend fun addReminder(profileId: Long, type: String, timeOfDay: String) {
        val id = dao.insertReminder(MeasurementReminderEntity(profileId = profileId, type = type, timeOfDay = timeOfDay))
        scheduler.schedule(MeasurementReminderEntity(id = id, profileId = profileId, type = type, timeOfDay = timeOfDay))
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
