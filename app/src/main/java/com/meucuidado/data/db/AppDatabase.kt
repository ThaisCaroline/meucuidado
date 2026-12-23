package com.meucuidado.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.meucuidado.data.db.dao.BackupRestoreDao
import com.meucuidado.data.db.dao.FeedingDao
import com.meucuidado.data.db.dao.HealthDao
import com.meucuidado.data.db.dao.HealthPhotoDao
import com.meucuidado.data.db.dao.HistoryDao
import com.meucuidado.data.db.dao.MeasurementDao
import com.meucuidado.data.db.dao.MedicationDao
import com.meucuidado.data.db.entity.MeasurementEntity
import com.meucuidado.data.db.entity.MeasurementReminderEntity
import com.meucuidado.data.db.dao.ProfileDao
import com.meucuidado.data.db.dao.ProfileDocumentDao
import com.meucuidado.data.db.dao.VaccineDao
import com.meucuidado.data.db.entity.ProfileDocumentEntity
import com.meucuidado.data.db.dao.WaterDao
import com.meucuidado.data.db.entity.HealthEntryEntity
import com.meucuidado.data.db.entity.MealEntity
import com.meucuidado.data.db.entity.MealLogEntity
import com.meucuidado.data.db.entity.MealPlanEntity
import com.meucuidado.data.db.entity.MedicationEntity
import com.meucuidado.data.db.entity.MedicationLogEntity
import com.meucuidado.data.db.entity.ProfileEntity
import com.meucuidado.data.db.entity.VaccineEntity
import com.meucuidado.data.db.entity.WaterConfigEntity
import com.meucuidado.data.db.entity.WaterLogEntity
import com.meucuidado.data.db.entity.HealthPhotoEntity
import com.meucuidado.data.db.entity.WeightRecordEntity
import com.meucuidado.data.db.entity.SporadicMealLogEntity

// @Database é a anotação que define o banco de dados Room.
//
// entities: lista de todas as tabelas do banco — cada classe @Entity vira uma tabela
// version: número da versão do banco. MUITO IMPORTANTE:
//   - Toda vez que você mudar a estrutura de uma tabela (adicionar coluna,
//     renomear, etc.), precisa incrementar este número E criar uma Migration
//     (script que atualiza o banco sem apagar os dados do usuário).
//   - Começamos em 1. Se um dia adicionar uma coluna, vira 2, e assim por diante.
// exportSchema: salva um arquivo JSON com o esquema do banco para controle de versão.
//   Em produção deve ser true — deixamos false por simplicidade no desenvolvimento inicial.
@Database(
    entities = [
        ProfileEntity::class,
        MedicationEntity::class,
        MedicationLogEntity::class,
        MealPlanEntity::class,
        MealEntity::class,
        MealLogEntity::class,
        WaterConfigEntity::class,
        WaterLogEntity::class,
        HealthEntryEntity::class,
        SporadicMealLogEntity::class,
        WeightRecordEntity::class,
        HealthPhotoEntity::class,
        VaccineEntity::class,
        ProfileDocumentEntity::class,
        MeasurementEntity::class,
        MeasurementReminderEntity::class
    ],
    version = 1,
    exportSchema = true
)
// RoomDatabase é a classe base que o Room exige.
// abstract porque o Room gera a implementação real — você nunca instancia AppDatabase diretamente.
abstract class AppDatabase : RoomDatabase() {

    // Cada função abstrata aqui "entrega" o DAO correspondente.
    // O Room gera a implementação automaticamente.
    // Você pede o DAO, o Room devolve pronto para usar.
    abstract fun profileDao(): ProfileDao
    abstract fun medicationDao(): MedicationDao
    abstract fun feedingDao(): FeedingDao
    abstract fun waterDao(): WaterDao
    abstract fun healthDao(): HealthDao
    abstract fun healthPhotoDao(): HealthPhotoDao
    abstract fun vaccineDao(): VaccineDao
    abstract fun profileDocumentDao(): ProfileDocumentDao
    abstract fun measurementDao(): MeasurementDao
    abstract fun historyDao(): HistoryDao
    abstract fun backupRestoreDao(): BackupRestoreDao
}
