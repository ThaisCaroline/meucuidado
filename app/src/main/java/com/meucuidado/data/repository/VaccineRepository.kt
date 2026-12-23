package com.meucuidado.data.repository

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.meucuidado.data.db.dao.VaccineDao
import com.meucuidado.data.db.entity.VaccineEntity
import com.meucuidado.notification.VaccineReminderWorker
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class VaccineRepository @Inject constructor(
    private val vaccineDao: VaccineDao,
    @ApplicationContext private val context: Context
) {

    fun getVaccinesForProfile(profileId: Long): Flow<List<VaccineEntity>> =
        vaccineDao.getVaccinesForProfile(profileId)

    fun getById(id: Long): Flow<VaccineEntity?> = vaccineDao.getById(id)

    suspend fun getLastDosesPerVaccine(profileId: Long): List<VaccineEntity> =
        vaccineDao.getLastDosesPerVaccine(profileId)

    suspend fun insert(vaccine: VaccineEntity, profileName: String): Long {
        val id = vaccineDao.insert(vaccine)
        scheduleReminderIfNeeded(vaccine.copy(id = id), profileName)
        return id
    }

    suspend fun update(vaccine: VaccineEntity, profileName: String) {
        vaccineDao.update(vaccine)
        cancelReminder(vaccine.id)
        scheduleReminderIfNeeded(vaccine, profileName)
    }

    suspend fun delete(id: Long) {
        cancelReminder(id)
        vaccineDao.delete(id)
    }

    // Agenda os avisos de uma vacina (usado também na restauração de backup)
    fun scheduleReminderFor(vaccine: VaccineEntity, profileName: String) {
        scheduleReminderIfNeeded(vaccine, profileName)
    }

    private fun scheduleReminderIfNeeded(vaccine: VaccineEntity, profileName: String) {
        val nextDue = vaccine.nextDueDate ?: return
        if (!vaccine.reminderEnabled) return

        val now = System.currentTimeMillis()
        val wm  = WorkManager.getInstance(context)

        listOf(7, 3, 0).forEach { daysBefore ->
            val triggerAt = nextDue - daysBefore * 86_400_000L
            val delayMs   = triggerAt - now
            if (delayMs <= 0) return@forEach

            val data = workDataOf(
                VaccineReminderWorker.KEY_VACCINE_ID   to vaccine.id,
                VaccineReminderWorker.KEY_VACCINE_NAME to vaccine.name,
                VaccineReminderWorker.KEY_VACCINE_TYPE to vaccine.type,
                VaccineReminderWorker.KEY_PROFILE_NAME     to profileName,
                VaccineReminderWorker.KEY_DAYS_BEFORE  to daysBefore
            )

            val request = OneTimeWorkRequestBuilder<VaccineReminderWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .setInputData(data)
                .build()

            wm.enqueueUniqueWork(
                "vaccine_${daysBefore}d_${vaccine.id}",
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }

    fun cancelReminder(vaccineId: Long) {
        val wm = WorkManager.getInstance(context)
        listOf(7, 3, 0).forEach { daysBefore ->
            wm.cancelUniqueWork("vaccine_${daysBefore}d_$vaccineId")
        }
    }
}
