package com.meucuidado.notification

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.glance.appwidget.updateAll
import com.meucuidado.data.db.dao.FeedingDao
import com.meucuidado.data.db.dao.MeasurementDao
import com.meucuidado.data.db.dao.MedicationDao
import com.meucuidado.data.db.dao.VaccineDao
import com.meucuidado.data.db.dao.WaterDao
import com.meucuidado.data.db.entity.ProfileEntity
import com.meucuidado.data.repository.VaccineRepository
import com.meucuidado.data.repository.WaterRepository
import com.meucuidado.widget.TodayWidget
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

// Todos os lembretes de um perfil num lugar só: cancelar (ao excluir) e reagendar (ao renomear).
@Singleton
class ProfileReminders @Inject constructor(
    private val medicationDao: MedicationDao,
    private val feedingDao: FeedingDao,
    private val measurementDao: MeasurementDao,
    private val vaccineDao: VaccineDao,
    private val waterDao: WaterDao,
    private val alarmScheduler: AlarmScheduler,
    private val mealAlarmScheduler: MealAlarmScheduler,
    private val measurementReminderScheduler: MeasurementReminderScheduler,
    private val waterRepository: WaterRepository,
    private val vaccineRepository: VaccineRepository,
    @ApplicationContext private val context: Context
) {

    // Precisa rodar ANTES de apagar o perfil: depois da cascata não há como saber os IDs.
    suspend fun cancel(profileId: Long) {
        val notifications = NotificationManagerCompat.from(context)

        medicationDao.getAllForBackup().filter { it.profileId == profileId }.forEach {
            alarmScheduler.cancelMedication(it.id)
            notifications.cancel(NotificationChannels.NOTIFICATION_BASE_MEDICATION + it.id.toInt())
            notifications.cancel(NotificationChannels.NOTIFICATION_BASE_SUPER + it.id.toInt())
        }

        val planIds = feedingDao.getAllMealPlansForBackup().filter { it.profileId == profileId }.map { it.id }.toSet()
        feedingDao.getAllMealsForBackup().filter { it.mealPlanId in planIds }.forEach {
            mealAlarmScheduler.cancelMeal(it.id)
            notifications.cancel(NotificationChannels.NOTIFICATION_BASE_MEAL + it.id.toInt())
            notifications.cancel(NotificationChannels.NOTIFICATION_BASE_SUPER + it.id.toInt() + 10000)
        }

        measurementDao.getAllRemindersForBackup().filter { it.profileId == profileId }.forEach {
            measurementReminderScheduler.cancel(it.id)
            notifications.cancel(NotificationChannels.NOTIFICATION_BASE_MEASURE + it.id.toInt())
        }

        vaccineDao.getAllForBackup().filter { it.profileId == profileId }.forEach {
            vaccineRepository.cancelReminder(it.id)
            notifications.cancel(NotificationChannels.NOTIFICATION_BASE_VACCINE + it.id.toInt())
        }

        waterRepository.cancelWaterReminder(profileId)
        notifications.cancel(NotificationChannels.NOTIFICATION_BASE_WATER + profileId.toInt())
        notifications.cancel(NotificationChannels.NOTIFICATION_BASE_SUPER + profileId.toInt() + 20000)
        notifications.cancel(NotificationChannels.NOTIFICATION_BASE_CARE + profileId.toInt())
    }

    // Os alarmes carregam o nome do perfil: ao renomear, precisam ser refeitos.
    suspend fun reschedule(profile: ProfileEntity) {
        val now = System.currentTimeMillis()

        medicationDao.getAllForBackup()
            .filter { it.profileId == profile.id && it.isActive && it.reminderEnabled }
            .filter { it.endDate == null || it.endDate > now }
            .forEach { alarmScheduler.scheduleMedication(it, profile.name, refreshWidget = false) }

        feedingDao.getActiveMealPlansOnce(profile.id)
            .filter { it.reminderEnabled }
            .forEach { plan ->
                feedingDao.getMealsForPlanOnce(plan.id).forEach {
                    mealAlarmScheduler.scheduleMeal(it, profile.name, plan.isSuperReminder)
                }
            }

        vaccineDao.getAllForBackup().filter { it.profileId == profile.id }.forEach {
            vaccineRepository.scheduleReminderFor(it, profile.name)
        }

        waterDao.getAllConfigsForBackup().filter { it.profileId == profile.id }.forEach {
            waterRepository.restoreReminder(it, profile.name)
        }

        try { TodayWidget().updateAll(context) } catch (_: Exception) {}
    }
}
