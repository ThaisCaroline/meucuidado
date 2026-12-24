package com.meucuidado.data.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.util.TimeZone
import com.meucuidado.data.db.AppDatabase
import com.meucuidado.data.security.DatabaseKeyManager
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import com.meucuidado.data.db.dao.FeedingDao
import com.meucuidado.data.db.dao.HealthDao
import com.meucuidado.data.db.dao.HealthPhotoDao
import com.meucuidado.data.db.dao.HistoryDao
import com.meucuidado.data.db.dao.MeasurementDao
import com.meucuidado.data.db.dao.MedicationDao
import com.meucuidado.data.db.dao.BackupRestoreDao
import com.meucuidado.data.db.dao.ProfileDao
import com.meucuidado.data.db.dao.ProfileDocumentDao
import com.meucuidado.data.db.dao.VaccineDao
import com.meucuidado.data.db.dao.WaterDao
import com.meucuidado.data.repository.FeedingRepository
import com.meucuidado.data.repository.VaccineRepository
import com.meucuidado.data.repository.WaterRepository
import com.meucuidado.notification.MealAlarmScheduler
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton



// @Module indica ao Hilt que esta classe é um "manual de instruções":
// ela ensina o Hilt como criar objetos que não podem ser anotados diretamente
// (como o Room, que é uma biblioteca de terceiros).
// v2: fuso de cada registro de dose. O que já existia foi feito no fuso atual do aparelho.
private val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE medication_logs ADD COLUMN zoneOffsetMs INTEGER")
        val offset = TimeZone.getDefault().getOffset(System.currentTimeMillis())
        db.execSQL("UPDATE medication_logs SET zoneOffsetMs = $offset")
    }
}

@Module
// @InstallIn define o "escopo de vida" do módulo.
// SingletonComponent = os objetos criados aqui existem enquanto o app estiver aberto.
// Isso é correto para o banco de dados — queremos uma única instância durante toda a sessão.
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    // @Provides ensina ao Hilt como criar o AppDatabase.
    // @Singleton garante que só exista UMA instância do banco em todo o app.
    // Múltiplas instâncias do banco causariam conflitos e inconsistência de dados.
    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
        keyManager: DatabaseKeyManager
    ): AppDatabase {
        // A biblioteca nativa precisa ser carregada antes de abrir o banco
        System.loadLibrary("sqlcipher")
        val passphrase = String(keyManager.getOrCreateKey()).toByteArray(Charsets.UTF_8)
        val factory    = SupportOpenHelperFactory(passphrase)
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "MeuCuidado_database"
        )
            .openHelperFactory(factory)
            .addMigrations(MIGRATION_1_2)
            .build()
    }

    // As funções abaixo ensinam o Hilt como obter cada DAO a partir do banco.
    // São simples: apenas chamam a função correspondente do AppDatabase.
    // O Hilt injeta o AppDatabase automaticamente (já sabe criar graças ao @Provides acima).

    @Provides
    @Singleton
    fun provideProfileDao(database: AppDatabase): ProfileDao = database.profileDao()

    @Provides
    @Singleton
    fun provideMedicationDao(database: AppDatabase): MedicationDao = database.medicationDao()

    @Provides
    @Singleton
    fun provideFeedingDao(database: AppDatabase): FeedingDao = database.feedingDao()

    @Provides
    @Singleton
    fun provideWaterDao(database: AppDatabase): WaterDao = database.waterDao()

    @Provides
    @Singleton
    fun provideHealthDao(database: AppDatabase): HealthDao = database.healthDao()

    @Provides
    @Singleton
    fun provideMeasurementDao(database: AppDatabase): MeasurementDao = database.measurementDao()

    @Provides
    @Singleton
    fun provideHistoryDao(database: AppDatabase): HistoryDao = database.historyDao()

    @Provides
    @Singleton
    fun provideHealthPhotoDao(database: AppDatabase): HealthPhotoDao = database.healthPhotoDao()

    @Provides
    @Singleton
    fun provideVaccineDao(database: AppDatabase): VaccineDao = database.vaccineDao()

    @Provides
    @Singleton
    fun provideProfileDocumentDao(database: AppDatabase): ProfileDocumentDao = database.profileDocumentDao()

    @Provides
    @Singleton
    fun provideBackupRestoreDao(database: AppDatabase): BackupRestoreDao = database.backupRestoreDao()

    // MealAlarmScheduler precisa do Context para acessar o AlarmManager do sistema
    @Provides
    @Singleton
    fun provideMealAlarmScheduler(
        @ApplicationContext context: Context
    ): MealAlarmScheduler = MealAlarmScheduler(context)

    // FeedingRepository une o DAO e o scheduler em um único ponto de acesso
    @Provides
    @Singleton
    fun provideFeedingRepository(
        feedingDao: FeedingDao,
        mealAlarmScheduler: MealAlarmScheduler
    ): FeedingRepository = FeedingRepository(feedingDao, mealAlarmScheduler)

    // WaterRepository usa o Context para acessar o WorkManager (lembretes periódicos)
    @Provides
    @Singleton
    fun provideWaterRepository(
        waterDao: WaterDao,
        @ApplicationContext context: Context
    ): WaterRepository = WaterRepository(waterDao, context)
}
