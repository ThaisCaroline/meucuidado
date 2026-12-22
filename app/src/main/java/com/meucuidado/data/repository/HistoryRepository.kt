package com.meucuidado.data.repository

import androidx.room.withTransaction
import com.meucuidado.data.db.AppDatabase
import com.meucuidado.data.db.dao.HistoryDao
import com.meucuidado.domain.ReportArea
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

// Limpeza do histórico que aparece nos relatórios, por área e por período.
// Só apaga registros de histórico; perfis, medicamentos, planos, eventos e lembretes ficam como estão.
@Singleton
class HistoryRepository @Inject constructor(
    private val database: AppDatabase,
    private val dao: HistoryDao
) {

    // Áreas que têm histórico para limpar (Eventos não: são registros que a pessoa criou)
    val areas: List<ReportArea> = listOf(
        ReportArea.MEDICATION, ReportArea.MEALS, ReportArea.WATER,
        ReportArea.MEASUREMENTS, ReportArea.WEIGHT, ReportArea.DIARY
    )

    suspend fun count(area: ReportArea, petIds: List<Long>, before: Long): Int {
        if (petIds.isEmpty()) return 0
        return when (area) {
            ReportArea.MEDICATION   -> dao.countMedicationLogs(petIds, before)
            ReportArea.MEALS        -> dao.countMealLogs(petIds, before) + dao.countSporadicLogs(petIds, before)
            ReportArea.WATER        -> dao.countWaterLogs(petIds, before)
            ReportArea.MEASUREMENTS -> dao.countMeasurements(petIds, before)
            ReportArea.WEIGHT       -> dao.countWeights(petIds, before)
            ReportArea.DIARY        -> dao.countDiaryEntries(petIds, before) + dao.countDiaryPhotos(petIds, before)
            ReportArea.EVENTS       -> 0
        }
    }

    // Data do registro mais antigo (ou null se não houver)
    suspend fun oldest(area: ReportArea, petIds: List<Long>): Long? {
        if (petIds.isEmpty()) return null
        return when (area) {
            ReportArea.MEDICATION   -> dao.oldestMedicationLog(petIds)
            ReportArea.MEALS        -> listOfNotNull(dao.oldestMealLog(petIds), dao.oldestSporadicLog(petIds)).minOrNull()
            ReportArea.WATER        -> dao.oldestWaterLog(petIds)
            ReportArea.MEASUREMENTS -> dao.oldestMeasurement(petIds)
            ReportArea.WEIGHT       -> dao.oldestWeight(petIds)
            ReportArea.DIARY        -> listOfNotNull(dao.oldestDiaryEntry(petIds), dao.oldestDiaryPhoto(petIds)).minOrNull()
            ReportArea.EVENTS       -> null
        }
    }

    // Apaga e devolve quantos registros saíram. Tudo numa transação; os arquivos das fotos do diário
    // só são removidos depois que o banco confirmou.
    suspend fun clear(areas: List<ReportArea>, petIds: List<Long>, before: Long): Int {
        if (petIds.isEmpty()) return 0
        val photoFiles = mutableListOf<String>()
        val deleted = database.withTransaction {
            var total = 0
            areas.forEach { area ->
                total += when (area) {
                    ReportArea.MEDICATION   -> dao.deleteMedicationLogs(petIds, before)
                    ReportArea.MEALS        -> dao.deleteMealLogs(petIds, before) + dao.deleteSporadicLogs(petIds, before)
                    ReportArea.WATER        -> dao.deleteWaterLogs(petIds, before)
                    ReportArea.MEASUREMENTS -> dao.deleteMeasurements(petIds, before)
                    ReportArea.WEIGHT       -> dao.deleteWeights(petIds, before)
                    ReportArea.DIARY        -> {
                        photoFiles += dao.diaryPhotoPaths(petIds, before)
                        dao.deleteDiaryEntries(petIds, before) + dao.deleteDiaryPhotos(petIds, before)
                    }
                    ReportArea.EVENTS       -> 0
                }
            }
            total
        }
        photoFiles.forEach { runCatching { File(it).delete() } }
        return deleted
    }
}
