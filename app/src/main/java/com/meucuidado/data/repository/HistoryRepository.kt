package com.meucuidado.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.meucuidado.data.db.AppDatabase
import com.meucuidado.data.db.dao.HistoryDao
import com.meucuidado.domain.ReportArea
import com.meucuidado.widget.TodayWidget
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

// Limpeza do histórico que aparece nos relatórios, por área e por período.
// Só apaga registros de histórico; perfis, medicamentos, planos, eventos e lembretes ficam como estão.
@Singleton
class HistoryRepository @Inject constructor(
    private val database: AppDatabase,
    private val dao: HistoryDao,
    @ApplicationContext private val context: Context
) {

    // Áreas que têm histórico para limpar (Eventos não: são registros que a pessoa criou)
    val areas: List<ReportArea> = listOf(
        ReportArea.MEDICATION, ReportArea.MEALS, ReportArea.WATER,
        ReportArea.MEASUREMENTS, ReportArea.WEIGHT, ReportArea.DIARY
    )

    suspend fun count(area: ReportArea, profileIds: List<Long>, before: Long): Int {
        if (profileIds.isEmpty()) return 0
        return when (area) {
            ReportArea.MEDICATION   -> dao.countMedicationLogs(profileIds, before)
            ReportArea.MEALS        -> dao.countMealLogs(profileIds, before) + dao.countSporadicLogs(profileIds, before)
            ReportArea.WATER        -> dao.countWaterLogs(profileIds, before)
            ReportArea.MEASUREMENTS -> dao.countMeasurements(profileIds, before)
            ReportArea.WEIGHT       -> dao.countWeights(profileIds, before)
            ReportArea.DIARY        -> dao.countDiaryEntries(profileIds, before) + dao.countDiaryPhotos(profileIds, before)
            ReportArea.EVENTS       -> 0
        }
    }

    // Data do registro mais antigo (ou null se não houver)
    suspend fun oldest(area: ReportArea, profileIds: List<Long>): Long? {
        if (profileIds.isEmpty()) return null
        return when (area) {
            ReportArea.MEDICATION   -> dao.oldestMedicationLog(profileIds)
            ReportArea.MEALS        -> listOfNotNull(dao.oldestMealLog(profileIds), dao.oldestSporadicLog(profileIds)).minOrNull()
            ReportArea.WATER        -> dao.oldestWaterLog(profileIds)
            ReportArea.MEASUREMENTS -> dao.oldestMeasurement(profileIds)
            ReportArea.WEIGHT       -> dao.oldestWeight(profileIds)
            ReportArea.DIARY        -> listOfNotNull(dao.oldestDiaryEntry(profileIds), dao.oldestDiaryPhoto(profileIds)).minOrNull()
            ReportArea.EVENTS       -> null
        }
    }

    // Apaga e devolve quantos registros saíram. Tudo numa transação; os arquivos das fotos do diário
    // só são removidos depois que o banco confirmou.
    suspend fun clear(areas: List<ReportArea>, profileIds: List<Long>, before: Long): Int {
        if (profileIds.isEmpty()) return 0
        val photoFiles = mutableListOf<String>()
        val deleted = database.withTransaction {
            var total = 0
            areas.forEach { area ->
                total += when (area) {
                    ReportArea.MEDICATION   -> dao.deleteMedicationLogs(profileIds, before)
                    ReportArea.MEALS        -> dao.deleteMealLogs(profileIds, before) + dao.deleteSporadicLogs(profileIds, before)
                    ReportArea.WATER        -> dao.deleteWaterLogs(profileIds, before)
                    ReportArea.MEASUREMENTS -> dao.deleteMeasurements(profileIds, before)
                    ReportArea.WEIGHT       -> dao.deleteWeights(profileIds, before)
                    ReportArea.DIARY        -> {
                        photoFiles += dao.diaryPhotoPaths(profileIds, before)
                        dao.deleteDiaryEntries(profileIds, before) + dao.deleteDiaryPhotos(profileIds, before)
                    }
                    ReportArea.EVENTS       -> 0
                }
            }
            total
        }
        photoFiles.forEach { runCatching { File(it).delete() } }
        TodayWidget.refresh(context)
        return deleted
    }
}
