package com.meucuidado.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.meucuidado.data.db.entity.HealthEntryEntity
import com.meucuidado.data.db.entity.WeightRecordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HealthDao {

    // ─── Diário de saúde ────────────────────────────────────────────

    // Busca todas as entradas do diário, da mais recente para a mais antiga
    // DESC = decrescente (mais novo primeiro)
    @Query("SELECT * FROM health_entries WHERE profileId = :profileId ORDER BY registeredAt DESC")
    fun getAllEntries(profileId: Long): Flow<List<HealthEntryEntity>>

    // Janela recente do diário (lista do app) e quantas entradas existem antes dela
    @Query("SELECT * FROM health_entries WHERE profileId = :profileId AND registeredAt >= :since ORDER BY registeredAt DESC")
    fun getEntriesSince(profileId: Long, since: Long): Flow<List<HealthEntryEntity>>

    @Query("SELECT COUNT(*) FROM health_entries WHERE profileId = :profileId AND registeredAt < :before")
    fun countEntriesBefore(profileId: Long, before: Long): Flow<Int>

    // Busca entradas de um período específico — para o relatório
    @Query("""
        SELECT * FROM health_entries
        WHERE profileId = :profileId
        AND registeredAt BETWEEN :startDate AND :endDate
        ORDER BY registeredAt ASC
    """)
    fun getEntriesForPeriod(
        profileId: Long,
        startDate: Long,
        endDate: Long
    ): Flow<List<HealthEntryEntity>>

    @Query("SELECT * FROM health_entries")
    suspend fun getAllEntriesForBackup(): List<HealthEntryEntity>

    @Query("SELECT * FROM weight_records")
    suspend fun getAllWeightRecordsForBackup(): List<WeightRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntry(entry: HealthEntryEntity): Long

    @Update
    suspend fun updateEntry(entry: HealthEntryEntity)

    @Query("DELETE FROM health_entries WHERE id = :entryId")
    suspend fun deleteEntry(entryId: Long)

    @Query("SELECT COUNT(*) > 0 FROM health_entries WHERE profileId = :profileId AND registeredAt >= :since")
    suspend fun hasEntrySince(profileId: Long, since: Long): Boolean

    // ─── Histórico de peso ──────────────────────────────────────────

    // Busca todos os registros de peso em ordem cronológica
    // ASC = crescente (mais antigo primeiro) — necessário para o gráfico
    // mostrar a evolução da esquerda para a direita
    @Query("SELECT * FROM weight_records WHERE profileId = :profileId ORDER BY date ASC")
    fun getAllWeightRecords(profileId: Long): Flow<List<WeightRecordEntity>>

    // Janela recente do histórico de peso (tela do app) e quantos registros existem antes dela
    @Query("SELECT * FROM weight_records WHERE profileId = :profileId AND date >= :since ORDER BY date ASC")
    fun getWeightRecordsSince(profileId: Long, since: Long): Flow<List<WeightRecordEntity>>

    @Query("SELECT COUNT(*) FROM weight_records WHERE profileId = :profileId AND date < :before")
    fun countWeightsBefore(profileId: Long, before: Long): Flow<Int>

    // Busca o peso mais recente — exibido no perfil do perfil
    @Query("SELECT * FROM weight_records WHERE profileId = :profileId ORDER BY date DESC, id DESC LIMIT 1")
    fun getLatestWeight(profileId: Long): Flow<WeightRecordEntity?>

    // Busca o registro de peso de um dia específico — usado na sincronização do saveProfile
    @Query("SELECT * FROM weight_records WHERE profileId = :profileId AND date = :date LIMIT 1")
    suspend fun getWeightRecordForDate(profileId: Long, date: Long): WeightRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWeightRecord(record: WeightRecordEntity): Long

    @Update
    suspend fun updateWeightRecord(record: WeightRecordEntity)

    @Query("DELETE FROM weight_records WHERE id = :recordId")
    suspend fun deleteWeightRecord(recordId: Long)
}
