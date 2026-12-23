package com.meucuidado.data.db.dao

import androidx.room.Dao
import androidx.room.Query

// Contagem e limpeza do HISTÓRICO que alimenta os relatórios (doses, refeições, água, medições, peso, diário).
// Nunca mexe em perfis, medicamentos, planos, eventos, documentos nem lembretes.
// profileIds = perfis escolhidos; before = só registros anteriores a esse instante (ms).
@Dao
interface HistoryDao {

    // Total de linhas dos registros que mais crescem com o tempo (para estimar o tamanho do arquivo de dados do backup)
    @Query("SELECT (SELECT COUNT(*) FROM medication_logs) + (SELECT COUNT(*) FROM meal_logs) + (SELECT COUNT(*) FROM sporadic_meal_logs) + (SELECT COUNT(*) FROM water_logs) + (SELECT COUNT(*) FROM measurements) + (SELECT COUNT(*) FROM weight_records) + (SELECT COUNT(*) FROM health_entries)")
    suspend fun countHistoryRows(): Int

    // ── Medicação (doses) ───────────────────────────────────────────
    @Query("SELECT COUNT(*) FROM medication_logs WHERE medicationId IN (SELECT id FROM medications WHERE profileId IN (:profileIds)) AND scheduledAt < :before")
    suspend fun countMedicationLogs(profileIds: List<Long>, before: Long): Int

    @Query("SELECT MIN(scheduledAt) FROM medication_logs WHERE medicationId IN (SELECT id FROM medications WHERE profileId IN (:profileIds))")
    suspend fun oldestMedicationLog(profileIds: List<Long>): Long?

    @Query("DELETE FROM medication_logs WHERE medicationId IN (SELECT id FROM medications WHERE profileId IN (:profileIds)) AND scheduledAt < :before")
    suspend fun deleteMedicationLogs(profileIds: List<Long>, before: Long): Int

    // ── Refeições (consumo e extras) ────────────────────────────────
    @Query("SELECT COUNT(*) FROM meal_logs WHERE mealId IN (SELECT m.id FROM meals m JOIN meal_plans p ON m.mealPlanId = p.id WHERE p.profileId IN (:profileIds)) AND date < :before")
    suspend fun countMealLogs(profileIds: List<Long>, before: Long): Int

    @Query("SELECT COUNT(*) FROM sporadic_meal_logs WHERE profileId IN (:profileIds) AND registeredAt < :before")
    suspend fun countSporadicLogs(profileIds: List<Long>, before: Long): Int

    @Query("SELECT MIN(date) FROM meal_logs WHERE mealId IN (SELECT m.id FROM meals m JOIN meal_plans p ON m.mealPlanId = p.id WHERE p.profileId IN (:profileIds))")
    suspend fun oldestMealLog(profileIds: List<Long>): Long?

    @Query("SELECT MIN(registeredAt) FROM sporadic_meal_logs WHERE profileId IN (:profileIds)")
    suspend fun oldestSporadicLog(profileIds: List<Long>): Long?

    @Query("DELETE FROM meal_logs WHERE mealId IN (SELECT m.id FROM meals m JOIN meal_plans p ON m.mealPlanId = p.id WHERE p.profileId IN (:profileIds)) AND date < :before")
    suspend fun deleteMealLogs(profileIds: List<Long>, before: Long): Int

    @Query("DELETE FROM sporadic_meal_logs WHERE profileId IN (:profileIds) AND registeredAt < :before")
    suspend fun deleteSporadicLogs(profileIds: List<Long>, before: Long): Int

    // ── Água ────────────────────────────────────────────────────────
    @Query("SELECT COUNT(*) FROM water_logs WHERE profileId IN (:profileIds) AND registeredAt < :before")
    suspend fun countWaterLogs(profileIds: List<Long>, before: Long): Int

    @Query("SELECT MIN(registeredAt) FROM water_logs WHERE profileId IN (:profileIds)")
    suspend fun oldestWaterLog(profileIds: List<Long>): Long?

    @Query("DELETE FROM water_logs WHERE profileId IN (:profileIds) AND registeredAt < :before")
    suspend fun deleteWaterLogs(profileIds: List<Long>, before: Long): Int

    // ── Medições ────────────────────────────────────────────────────
    @Query("SELECT COUNT(*) FROM measurements WHERE profileId IN (:profileIds) AND measuredAt < :before")
    suspend fun countMeasurements(profileIds: List<Long>, before: Long): Int

    @Query("SELECT MIN(measuredAt) FROM measurements WHERE profileId IN (:profileIds)")
    suspend fun oldestMeasurement(profileIds: List<Long>): Long?

    @Query("DELETE FROM measurements WHERE profileId IN (:profileIds) AND measuredAt < :before")
    suspend fun deleteMeasurements(profileIds: List<Long>, before: Long): Int

    // ── Peso ────────────────────────────────────────────────────────
    @Query("SELECT COUNT(*) FROM weight_records WHERE profileId IN (:profileIds) AND date < :before")
    suspend fun countWeights(profileIds: List<Long>, before: Long): Int

    @Query("SELECT MIN(date) FROM weight_records WHERE profileId IN (:profileIds)")
    suspend fun oldestWeight(profileIds: List<Long>): Long?

    @Query("DELETE FROM weight_records WHERE profileId IN (:profileIds) AND date < :before")
    suspend fun deleteWeights(profileIds: List<Long>, before: Long): Int

    // ── Diário de saúde (anotações e fotos) ─────────────────────────
    @Query("SELECT COUNT(*) FROM health_entries WHERE profileId IN (:profileIds) AND registeredAt < :before")
    suspend fun countDiaryEntries(profileIds: List<Long>, before: Long): Int

    @Query("SELECT COUNT(*) FROM health_photos WHERE profileId IN (:profileIds) AND entryDate < :before")
    suspend fun countDiaryPhotos(profileIds: List<Long>, before: Long): Int

    @Query("SELECT MIN(registeredAt) FROM health_entries WHERE profileId IN (:profileIds)")
    suspend fun oldestDiaryEntry(profileIds: List<Long>): Long?

    @Query("SELECT MIN(entryDate) FROM health_photos WHERE profileId IN (:profileIds)")
    suspend fun oldestDiaryPhoto(profileIds: List<Long>): Long?

    @Query("SELECT filePath FROM health_photos WHERE profileId IN (:profileIds) AND entryDate < :before")
    suspend fun diaryPhotoPaths(profileIds: List<Long>, before: Long): List<String>

    @Query("DELETE FROM health_entries WHERE profileId IN (:profileIds) AND registeredAt < :before")
    suspend fun deleteDiaryEntries(profileIds: List<Long>, before: Long): Int

    @Query("DELETE FROM health_photos WHERE profileId IN (:profileIds) AND entryDate < :before")
    suspend fun deleteDiaryPhotos(profileIds: List<Long>, before: Long): Int
}
