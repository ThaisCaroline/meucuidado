package com.meucuidado.data.backup

import com.meucuidado.data.db.entity.HealthEntryEntity
import com.meucuidado.data.db.entity.MealEntity
import com.meucuidado.data.db.entity.MeasurementEntity
import com.meucuidado.data.db.entity.MeasurementReminderEntity
import com.meucuidado.data.db.entity.MealLogEntity
import com.meucuidado.data.db.entity.MealPlanEntity
import com.meucuidado.data.db.entity.MedicationEntity
import com.meucuidado.data.db.entity.MedicationLogEntity
import com.meucuidado.data.db.entity.SporadicMealLogEntity
import com.meucuidado.data.db.entity.WaterConfigEntity
import com.meucuidado.data.db.entity.WaterLogEntity
import com.meucuidado.data.db.entity.VaccineEntity
import com.meucuidado.data.db.entity.WeightRecordEntity

data class BackupData(
    val version: Int = 1,
    val exportedAt: Long = 0L,
    val profiles: List<ProfileBackup> = emptyList(),
    val medications: List<MedicationEntity> = emptyList(),
    val medicationLogs: List<MedicationLogEntity> = emptyList(),
    val mealPlans: List<MealPlanEntity> = emptyList(),
    val meals: List<MealEntity> = emptyList(),
    val mealLogs: List<MealLogEntity> = emptyList(),
    val sporadicMealLogs: List<SporadicMealLogEntity> = emptyList(),
    val waterConfigs: List<WaterConfigEntity> = emptyList(),
    val waterLogs: List<WaterLogEntity> = emptyList(),
    val healthEntries: List<HealthEntryEntity> = emptyList(),
    val weightRecords: List<WeightRecordEntity> = emptyList(),
    val healthPhotos: List<HealthPhotoBackup> = emptyList(),
    val vaccines: List<VaccineEntity> = emptyList(),
    val profileDocuments: List<ProfileDocumentBackup> = emptyList(),
    // default vazio: backups antigos (sem medições) continuam restaurando
    val measurements: List<MeasurementEntity> = emptyList(),
    val measurementReminders: List<MeasurementReminderEntity> = emptyList()
)

// Versão de ProfileDocumentEntity para backup: filePath é substituído por fileName (nome do PDF dentro de documents/ no ZIP)
data class ProfileDocumentBackup(
    val id: Long,
    val profileId: Long,
    val title: String,
    val documentDate: Long,
    val fileName: String,
    val createdAt: Long
)

// Versão de ProfileEntity para backup: photoPath é substituído por photoFile (nome do arquivo no ZIP)
data class ProfileBackup(
    val id: Long,
    val name: String,
    val species: String,
    val breed: String?,
    val birthDate: Long?,
    val weightKg: Double,
    val sex: String,
    val isNeutered: Boolean,
    val clinicalStates: String,
    val photoFile: String?,
    val createdAt: Long,
    // default false: backups antigos (sem o campo) continuam restaurando
    val isSelf: Boolean = false,
    val customSpecies: String? = null
)

// Versão de HealthPhotoEntity para backup: filePath é substituído por imageFile (nome no ZIP)
data class HealthPhotoBackup(
    val id: Long,
    val profileId: Long,
    val entryDate: Long,
    val imageFile: String,
    val caption: String
)
