package com.meucuidado.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.meucuidado.data.db.entity.MeasurementEntity
import com.meucuidado.data.db.entity.MeasurementReminderEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MeasurementDao {

    // ─── Medições ───────────────────────────────────────────────────

    // Ordem cronológica (mais antiga primeiro): é a que o gráfico precisa
    @Query("SELECT * FROM measurements WHERE profileId = :profileId AND type = :type ORDER BY measuredAt ASC, id ASC")
    fun getByType(profileId: Long, type: String): Flow<List<MeasurementEntity>>

    @Query("""
        SELECT * FROM measurements
        WHERE profileId = :profileId AND measuredAt BETWEEN :startDate AND :endDate
        ORDER BY measuredAt ASC, id ASC
    """)
    suspend fun getForPeriod(profileId: Long, startDate: Long, endDate: Long): List<MeasurementEntity>

    // Medições de um intervalo (ex.: hoje), de todos os tipos
    @Query("SELECT * FROM measurements WHERE profileId = :profileId AND measuredAt BETWEEN :start AND :end ORDER BY measuredAt ASC, id ASC")
    fun getForDayFlow(profileId: Long, start: Long, end: Long): Flow<List<MeasurementEntity>>

    // Só a janela recente (lista e gráfico do app) + quantos existem antes dela
    @Query("SELECT * FROM measurements WHERE profileId = :profileId AND type = :type AND measuredAt >= :since ORDER BY measuredAt ASC, id ASC")
    fun getByTypeSince(profileId: Long, type: String, since: Long): Flow<List<MeasurementEntity>>

    @Query("SELECT COUNT(*) FROM measurements WHERE profileId = :profileId AND type = :type AND measuredAt < :before")
    fun countBefore(profileId: Long, type: String, before: Long): Flow<Int>

    @Query("SELECT * FROM measurements")
    suspend fun getAllForBackup(): List<MeasurementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(measurement: MeasurementEntity): Long

    @Query("DELETE FROM measurements WHERE id = :id")
    suspend fun delete(id: Long)

    // ─── Lembretes ──────────────────────────────────────────────────

    @Query("SELECT * FROM measurement_reminders WHERE profileId = :profileId AND type = :type ORDER BY timeOfDay ASC")
    fun getReminders(profileId: Long, type: String): Flow<List<MeasurementReminderEntity>>

    @Query("SELECT * FROM measurement_reminders WHERE profileId = :profileId AND enabled = 1 ORDER BY timeOfDay ASC")
    fun getEnabledRemindersFor(profileId: Long): Flow<List<MeasurementReminderEntity>>

    @Query("SELECT * FROM measurement_reminders WHERE id = :id")
    suspend fun getReminderById(id: Long): MeasurementReminderEntity?

    @Query("SELECT * FROM measurement_reminders WHERE enabled = 1")
    suspend fun getEnabledReminders(): List<MeasurementReminderEntity>

    @Query("SELECT * FROM measurement_reminders")
    suspend fun getAllRemindersForBackup(): List<MeasurementReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminder(reminder: MeasurementReminderEntity): Long

    @Update
    suspend fun updateReminder(reminder: MeasurementReminderEntity)

    @Query("DELETE FROM measurement_reminders WHERE id = :id")
    suspend fun deleteReminder(id: Long)
}
