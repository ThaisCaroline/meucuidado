package com.meucuidado.data.db.dao

import androidx.room.Dao
import androidx.room.Query

// Contagem e limpeza do HISTÓRICO que alimenta os relatórios (doses, refeições, água, medições, peso, diário).
// Nunca mexe em perfis, medicamentos, planos, eventos, documentos nem lembretes.
// petIds = perfis escolhidos; before = só registros anteriores a esse instante (ms).
@Dao
interface HistoryDao {

    // Total de linhas dos registros que mais crescem com o tempo (para estimar o tamanho do arquivo de dados do backup)
    @Query("SELECT (SELECT COUNT(*) FROM medication_logs) + (SELECT COUNT(*) FROM meal_logs) + (SELECT COUNT(*) FROM sporadic_meal_logs) + (SELECT COUNT(*) FROM water_logs) + (SELECT COUNT(*) FROM measurements) + (SELECT COUNT(*) FROM weight_records) + (SELECT COUNT(*) FROM health_entries)")
    suspend fun countHistoryRows(): Int

    // ── Medicação (doses) ───────────────────────────────────────────
    @Query("SELECT COUNT(*) FROM medication_logs WHERE medicationId IN (SELECT id FROM medications WHERE petId IN (:petIds)) AND scheduledAt < :before")
    suspend fun countMedicationLogs(petIds: List<Long>, before: Long): Int

    @Query("SELECT MIN(scheduledAt) FROM medication_logs WHERE medicationId IN (SELECT id FROM medications WHERE petId IN (:petIds))")
    suspend fun oldestMedicationLog(petIds: List<Long>): Long?

    @Query("DELETE FROM medication_logs WHERE medicationId IN (SELECT id FROM medications WHERE petId IN (:petIds)) AND scheduledAt < :before")
    suspend fun deleteMedicationLogs(petIds: List<Long>, before: Long): Int

    // ── Refeições (consumo e extras) ────────────────────────────────
    @Query("SELECT COUNT(*) FROM meal_logs WHERE mealId IN (SELECT m.id FROM meals m JOIN meal_plans p ON m.mealPlanId = p.id WHERE p.petId IN (:petIds)) AND date < :before")
    suspend fun countMealLogs(petIds: List<Long>, before: Long): Int

    @Query("SELECT COUNT(*) FROM sporadic_meal_logs WHERE petId IN (:petIds) AND registeredAt < :before")
    suspend fun countSporadicLogs(petIds: List<Long>, before: Long): Int

    @Query("SELECT MIN(date) FROM meal_logs WHERE mealId IN (SELECT m.id FROM meals m JOIN meal_plans p ON m.mealPlanId = p.id WHERE p.petId IN (:petIds))")
    suspend fun oldestMealLog(petIds: List<Long>): Long?

    @Query("SELECT MIN(registeredAt) FROM sporadic_meal_logs WHERE petId IN (:petIds)")
    suspend fun oldestSporadicLog(petIds: List<Long>): Long?

    @Query("DELETE FROM meal_logs WHERE mealId IN (SELECT m.id FROM meals m JOIN meal_plans p ON m.mealPlanId = p.id WHERE p.petId IN (:petIds)) AND date < :before")
    suspend fun deleteMealLogs(petIds: List<Long>, before: Long): Int

    @Query("DELETE FROM sporadic_meal_logs WHERE petId IN (:petIds) AND registeredAt < :before")
    suspend fun deleteSporadicLogs(petIds: List<Long>, before: Long): Int

    // ── Água ────────────────────────────────────────────────────────
    @Query("SELECT COUNT(*) FROM water_logs WHERE petId IN (:petIds) AND registeredAt < :before")
    suspend fun countWaterLogs(petIds: List<Long>, before: Long): Int

    @Query("SELECT MIN(registeredAt) FROM water_logs WHERE petId IN (:petIds)")
    suspend fun oldestWaterLog(petIds: List<Long>): Long?

    @Query("DELETE FROM water_logs WHERE petId IN (:petIds) AND registeredAt < :before")
    suspend fun deleteWaterLogs(petIds: List<Long>, before: Long): Int

    // ── Medições ────────────────────────────────────────────────────
    @Query("SELECT COUNT(*) FROM measurements WHERE petId IN (:petIds) AND measuredAt < :before")
    suspend fun countMeasurements(petIds: List<Long>, before: Long): Int

    @Query("SELECT MIN(measuredAt) FROM measurements WHERE petId IN (:petIds)")
    suspend fun oldestMeasurement(petIds: List<Long>): Long?

    @Query("DELETE FROM measurements WHERE petId IN (:petIds) AND measuredAt < :before")
    suspend fun deleteMeasurements(petIds: List<Long>, before: Long): Int

    // ── Peso ────────────────────────────────────────────────────────
    @Query("SELECT COUNT(*) FROM weight_records WHERE petId IN (:petIds) AND date < :before")
    suspend fun countWeights(petIds: List<Long>, before: Long): Int

    @Query("SELECT MIN(date) FROM weight_records WHERE petId IN (:petIds)")
    suspend fun oldestWeight(petIds: List<Long>): Long?

    @Query("DELETE FROM weight_records WHERE petId IN (:petIds) AND date < :before")
    suspend fun deleteWeights(petIds: List<Long>, before: Long): Int

    // ── Diário de saúde (anotações e fotos) ─────────────────────────
    @Query("SELECT COUNT(*) FROM health_entries WHERE petId IN (:petIds) AND registeredAt < :before")
    suspend fun countDiaryEntries(petIds: List<Long>, before: Long): Int

    @Query("SELECT COUNT(*) FROM health_photos WHERE petId IN (:petIds) AND entryDate < :before")
    suspend fun countDiaryPhotos(petIds: List<Long>, before: Long): Int

    @Query("SELECT MIN(registeredAt) FROM health_entries WHERE petId IN (:petIds)")
    suspend fun oldestDiaryEntry(petIds: List<Long>): Long?

    @Query("SELECT MIN(entryDate) FROM health_photos WHERE petId IN (:petIds)")
    suspend fun oldestDiaryPhoto(petIds: List<Long>): Long?

    @Query("SELECT filePath FROM health_photos WHERE petId IN (:petIds) AND entryDate < :before")
    suspend fun diaryPhotoPaths(petIds: List<Long>, before: Long): List<String>

    @Query("DELETE FROM health_entries WHERE petId IN (:petIds) AND registeredAt < :before")
    suspend fun deleteDiaryEntries(petIds: List<Long>, before: Long): Int

    @Query("DELETE FROM health_photos WHERE petId IN (:petIds) AND entryDate < :before")
    suspend fun deleteDiaryPhotos(petIds: List<Long>, before: Long): Int
}
