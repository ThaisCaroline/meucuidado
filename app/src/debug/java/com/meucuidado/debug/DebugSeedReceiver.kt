package com.meucuidado.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.meucuidado.data.db.AppDatabase
import com.meucuidado.data.db.entity.HealthEntryEntity
import com.meucuidado.data.db.entity.MealEntity
import com.meucuidado.data.db.entity.MealLogEntity
import com.meucuidado.data.db.entity.MealPlanEntity
import com.meucuidado.data.db.entity.MeasurementEntity
import com.meucuidado.data.db.entity.MedicationEntity
import com.meucuidado.data.db.entity.MedicationLogEntity
import com.meucuidado.data.db.entity.VaccineEntity
import com.meucuidado.data.db.entity.WaterLogEntity
import com.meucuidado.data.db.entity.WeightRecordEntity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject
import kotlin.random.Random

// SÓ NO BUILD DEBUG. Cria 30 dias de dados de teste no primeiro perfil, para ver os relatórios cheios.
// Uso: adb shell am broadcast -n com.meucuidado.debug/com.meucuidado.debug.DebugSeedReceiver
// Para repetir do zero: limpar os dados do app (adb shell pm clear com.meucuidado.debug).
@AndroidEntryPoint
class DebugSeedReceiver : BroadcastReceiver() {

    @Inject lateinit var db: AppDatabase

    private companion object {
        const val TAG = "DebugSeed"
        const val MARK = "Losartana (teste)"
        const val DAYS = 30
    }

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                if (intent.getBooleanExtra("older", false)) seedOlder() else seed()
            } catch (e: Exception) {
                Log.e(TAG, "falhou", e)
            } finally {
                pending.finish()
            }
        }
    }

    private fun at(daysAgo: Int, hour: Int, minute: Int = 0): Long = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, -daysAgo)
        set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, minute); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private suspend fun seed() {
        val profile = db.profileDao().getAllOnce().firstOrNull() ?: run { Log.w(TAG, "sem perfil: crie um perfil antes"); return }
        if (db.medicationDao().getAllForBackup().any { it.name == MARK }) { Log.i(TAG, "já populado"); return }
        val rnd = Random(42)
        val now = System.currentTimeMillis()
        val pid = profile.id

        // Medicamento de uso contínuo, 2 doses por dia (08:00 e 20:00), ~88% tomadas
        val medId = db.medicationDao().insertMedication(
            MedicationEntity(
                profileId = pid, name = MARK, form = "TABLET", dose = "1", doseUnit = "comprimido",
                frequencyType = "FIXED_TIMES", fixedTimes = "[\"08:00\",\"20:00\"]",
                startDate = at(DAYS, 0), isContinuous = true, reminderEnabled = false
            )
        )
        for (d in DAYS downTo 0) for (h in listOf(8, 20)) {
            val t = at(d, h)
            if (t > now) continue
            val taken = rnd.nextInt(100) < 88
            db.medicationDao().insertLog(
                MedicationLogEntity(
                    medicationId = medId, scheduledAt = t,
                    registeredAt = if (taken) t + rnd.nextInt(5, 40) * 60_000L else null,
                    status = if (taken) "TAKEN" else "NOT_TAKEN"
                )
            )
        }

        // Água: 4 a 6 registros por dia, de 200 a 500 ml
        for (d in DAYS downTo 0) repeat(rnd.nextInt(4, 7)) { i ->
            val t = at(d, 8 + i * 2, rnd.nextInt(0, 50))
            if (t <= now) db.waterDao().insertLog(WaterLogEntity(profileId = pid, registeredAt = t, amountMl = (rnd.nextInt(2, 6) * 100).toDouble()))
        }

        // Refeições: plano com 3 refeições e consumo entre 50% e 100%
        val planId = db.feedingDao().insertMealPlan(
            MealPlanEntity(profileId = pid, foodType = "NATURAL", foodDetails = "Dieta da nutricionista (teste)", restrictions = "Sem açúcar refinado", reminderEnabled = false)
        )
        val mealTexts = mapOf("07:30" to "Café com pão integral e fruta", "12:30" to "Arroz, feijão e frango grelhado", "19:30" to "Sopa de legumes")
        val meals = listOf("07:30", "12:30", "19:30").map { time ->
            val id = db.feedingDao().insertMeal(MealEntity(mealPlanId = planId, timeOfDay = time, quantityGrams = 0.0, description = mealTexts[time]))
            id to time
        }
        for (d in DAYS downTo 0) meals.forEach { (mealId, time) ->
            val t = at(d, time.substringBefore(":").toInt(), time.substringAfter(":").toInt())
            if (t > now) return@forEach
            val pct = rnd.nextInt(50, 101)
            db.feedingDao().insertMealLog(
                MealLogEntity(mealId = mealId, date = at(d, 0), eatenPercentage = pct, appetiteStatus = if (pct >= 90) "ALL" else "PARTIAL", registeredAt = t)
            )
        }

        // Medições: glicemia (jejum todo dia; depois do almoço em dias alternados), pressão diária, batimentos a cada 2 dias
        for (d in DAYS downTo 0) {
            val morning = at(d, 7, rnd.nextInt(0, 30))
            if (morning <= now) {
                db.measurementDao().insert(MeasurementEntity(profileId = pid, type = "GLUCOSE", measuredAt = morning, value = rnd.nextInt(82, 128), context = "FASTING"))
                val sys = rnd.nextInt(110, 152)
                db.measurementDao().insert(
                    MeasurementEntity(profileId = pid, type = "PRESSURE", measuredAt = morning + 600_000, value = sys, value2 = (sys - rnd.nextInt(35, 58)).coerceAtLeast(60), pulse = rnd.nextInt(60, 88))
                )
            }
            val afterLunch = at(d, 14, rnd.nextInt(0, 30))
            if (d % 2 == 0 && afterLunch <= now) {
                db.measurementDao().insert(MeasurementEntity(profileId = pid, type = "GLUCOSE", measuredAt = afterLunch, value = rnd.nextInt(105, 175), context = "AFTER_MEAL"))
                db.measurementDao().insert(MeasurementEntity(profileId = pid, type = "HEART_RATE", measuredAt = afterLunch + 300_000, value = rnd.nextInt(58, 104)))
            }
        }

        // Peso: a cada 5 dias, caindo devagar
        var weight = 71.4
        for (d in DAYS downTo 0 step 5) {
            weight -= rnd.nextInt(0, 4) / 10.0
            db.healthDao().insertWeightRecord(WeightRecordEntity(profileId = pid, date = at(d, 0), weightKg = Math.round(weight * 10) / 10.0))
        }

        // Diário de saúde e eventos
        listOf(26 to "Dor de cabeça leve à tarde.", 19 to "Dormi mal, acordei cansada.", 12 to "Sem queixas.", 6 to "Pressão alta pela manhã, repousei.", 2 to "Disposição boa.").forEach { (d, text) ->
            db.healthDao().insertEntry(HealthEntryEntity(profileId = pid, registeredAt = at(d, 21), observations = text))
        }
        db.vaccineDao().insert(VaccineEntity(profileId = pid, type = "APPOINTMENT", name = "Consulta cardiologista (teste)", administeredAt = at(10, 15), nextDueDate = at(-20, 15), notes = "Manter a dose atual.", reminderEnabled = false))
        db.vaccineDao().insert(VaccineEntity(profileId = pid, type = "EXAM", name = "Hemograma (teste)", administeredAt = at(15, 8), nextDueDate = null, notes = null, reminderEnabled = false))

        // Horários de "Lembretes para medir" (sem alarme): alguns cumpridos pelos dados de hoje, outros pendentes
        listOf("GLUCOSE" to "07:00", "PRESSURE" to "07:30", "GLUCOSE" to "14:30", "HEART_RATE" to "21:00", "PRESSURE" to "23:00").forEach { (type, time) ->
            db.measurementDao().insertReminder(com.meucuidado.data.db.entity.MeasurementReminderEntity(profileId = pid, type = type, timeOfDay = time))
        }

        Log.i(TAG, "populado: 31 dias no perfil ${profile.name}")
    }

    // Registros ANTIGOS (13 a 18 meses atrás) para testar o limite de 12 meses das telas.
    // Uso: adb shell am broadcast -n com.meucuidado.debug/com.meucuidado.debug.DebugSeedReceiver --ez older true
    private suspend fun seedOlder() {
        val profile = db.profileDao().getAllOnce().firstOrNull() ?: return
        val rnd = Random(7)
        for (week in 0 until 24) {
            val daysAgo = 400 + week * 7   // ~13 a ~18 meses
            db.measurementDao().insert(MeasurementEntity(profileId = profile.id, type = "GLUCOSE", measuredAt = at(daysAgo, 7), value = rnd.nextInt(85, 140), context = "FASTING"))
            db.measurementDao().insert(MeasurementEntity(profileId = profile.id, type = "PRESSURE", measuredAt = at(daysAgo, 8), value = rnd.nextInt(112, 150), value2 = rnd.nextInt(70, 95)))
            if (week % 4 == 0) db.healthDao().insertEntry(HealthEntryEntity(profileId = profile.id, registeredAt = at(daysAgo, 21), observations = "Anotação antiga (teste)."))
            if (week % 3 == 0) db.healthDao().insertWeightRecord(WeightRecordEntity(profileId = profile.id, date = at(daysAgo, 0), weightKg = 74.0 - week * 0.1))
        }
        Log.i(TAG, "registros antigos criados")
    }
}
