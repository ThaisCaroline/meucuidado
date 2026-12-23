package com.meucuidado.data.repository

import com.meucuidado.data.db.dao.HealthDao
import com.meucuidado.data.db.entity.HealthEntryEntity
import com.meucuidado.data.db.entity.WeightRecordEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

// Repositório de saúde — centraliza o acesso ao diário de sintomas e ao histórico de peso.
// O Hilt injeta o HealthDao automaticamente (já provido pelo DatabaseModule).
@Singleton
class HealthRepository @Inject constructor(
    private val healthDao: HealthDao
) {

    // ─── Diário de saúde ─────────────────────────────────────────────────────

    // Lista todas as entradas do diário, da mais recente para a mais antiga
    fun getAllEntries(profileId: Long): Flow<List<HealthEntryEntity>> =
        healthDao.getAllEntries(profileId)

    // Entradas de um período específico — usado no relatório
    fun getEntriesForPeriod(
        profileId: Long,
        startDate: Long,
        endDate: Long
    ): Flow<List<HealthEntryEntity>> =
        healthDao.getEntriesForPeriod(profileId, startDate, endDate)

    fun getEntriesSince(profileId: Long, since: Long): Flow<List<HealthEntryEntity>> = healthDao.getEntriesSince(profileId, since)

    fun countEntriesBefore(profileId: Long, before: Long): Flow<Int> = healthDao.countEntriesBefore(profileId, before)

    suspend fun saveEntry(entry: HealthEntryEntity): Long =
        healthDao.insertEntry(entry)

    suspend fun updateEntry(entry: HealthEntryEntity) =
        healthDao.updateEntry(entry)

    suspend fun deleteEntry(entryId: Long) =
        healthDao.deleteEntry(entryId)

    // ─── Histórico de peso ───────────────────────────────────────────────────

    // Todos os registros de peso em ordem cronológica — necessário para o gráfico
    fun getAllWeightRecords(profileId: Long): Flow<List<WeightRecordEntity>> =
        healthDao.getAllWeightRecords(profileId)

    fun getWeightRecordsSince(profileId: Long, since: Long): Flow<List<WeightRecordEntity>> = healthDao.getWeightRecordsSince(profileId, since)

    fun countWeightsBefore(profileId: Long, before: Long): Flow<Int> = healthDao.countWeightsBefore(profileId, before)

    fun getLatestWeight(profileId: Long): Flow<WeightRecordEntity?> =
        healthDao.getLatestWeight(profileId)

    suspend fun getWeightRecordForDate(profileId: Long, date: Long): WeightRecordEntity? =
        healthDao.getWeightRecordForDate(profileId, date)

    suspend fun saveWeightRecord(record: WeightRecordEntity): Long =
        healthDao.insertWeightRecord(record)

    suspend fun updateWeightRecord(record: WeightRecordEntity) =
        healthDao.updateWeightRecord(record)

    suspend fun deleteWeightRecord(recordId: Long) =
        healthDao.deleteWeightRecord(recordId)
}
