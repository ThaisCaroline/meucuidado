package com.meucuidado.data.repository

import com.meucuidado.domain.ProfileReport
import kotlinx.coroutines.flow.first
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

// Agrega dados de todos os repositórios para montar o ProfileReport.
// É um repositório "orquestrador" — não tem DAO próprio, apenas combina os outros.
// O Hilt injeta todos os repositórios automaticamente porque todos têm @Inject constructor.
@Singleton
class ReportRepository @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val medicationRepository: MedicationRepository,
    private val feedingRepository: FeedingRepository,
    private val waterRepository: WaterRepository,
    private val healthRepository: HealthRepository,
    private val photoRepository: HealthPhotoRepository,
    private val vaccineRepository: VaccineRepository,
    private val measurementRepository: MeasurementRepository
) {

    // Coleta todos os dados do perfil para o período informado e retorna o ProfileReport.
    // suspend = deve ser chamado dentro de uma coroutine (o ViewModel faz isso).
    // .first() pega o valor atual do Flow e cancela a coleta — é uma consulta pontual,
    // não um listener reativo. Perfeito para gerar um relatório snapshot.
    suspend fun buildReport(profileId: Long, period: com.meucuidado.domain.ReportPeriod = com.meucuidado.domain.ReportPeriod.Days(7)): ProfileReport? {
        // Define o intervalo: de meia-noite de `periodDays` dias atrás até agora
        val (startDate, endDate) = period.resolve()

        val profile = profileRepository.getProfileById(profileId).first() ?: return null

        // Medicamentos ativos (independente de período — são os que estão em uso agora)
        val meds = medicationRepository.getActiveMedications(profileId).first()
        val medLogs = medicationRepository.getLogsForProfileInPeriod(profileId, startDate, endDate).first()

        // Planos alimentares ativos (pode haver mais de um)
        val plan = feedingRepository.getActiveMealPlans(profileId).first()
        // Carrega refeições de TODOS os planos do perfil — os logs podem referenciar
        // refeições de planos anteriores (desativados ao editar o plano)
        val meals = feedingRepository.getAllMealsForProfile(profileId).first()

        // Logs de refeição no período
        val mealLogs = feedingRepository.getLogsForProfileInPeriod(profileId, startDate, endDate).first()

        // Extras esporádicos no período
        val sporadicLogs = feedingRepository.getSporadicLogsForPeriod(profileId, startDate, endDate)

        // Logs de água no período
        val waterLogs = waterRepository.getLogsForPeriod(profileId, startDate, endDate).first()

        // Entradas do diário de saúde no período
        val healthEntries = healthRepository.getEntriesForPeriod(profileId, startDate, endDate).first()

        // Todo o histórico de peso — útil para ver tendência além do período selecionado
        val weightRecords = healthRepository.getAllWeightRecords(profileId).first()

        val photos = photoRepository.getForPeriod(profileId, startDate, endDate)

        val lastVaccineDoses = vaccineRepository.getLastDosesPerVaccine(profileId)

        val measurements = measurementRepository.getForPeriod(profileId, startDate, endDate)

        return ProfileReport(
            profile               = profile,
            periodStart       = startDate,
            periodEnd         = endDate,
            activeMedications = meds,
            medicationLogs    = medLogs,
            mealPlans         = plan,
            meals             = meals,
            mealLogs          = mealLogs,
            sporadicLogs      = sporadicLogs,
            waterLogs         = waterLogs,
            healthEntries     = healthEntries,
            weightRecords     = weightRecords,
            photos            = photos,
            lastVaccineDoses  = lastVaccineDoses,
            measurements      = measurements
        )
    }

}
