package com.meucuidado.ui.navigation

import android.content.Context
import androidx.compose.runtime.Composable
import android.app.Activity
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.meucuidado.ui.screens.dashboard.PetDashboardScreen
import com.meucuidado.ui.screens.feeding.MealPlanFormScreen
import com.meucuidado.ui.screens.home.HomeScreen
import com.meucuidado.ui.screens.medication.MedicationFormScreen
import com.meucuidado.ui.screens.medication.PrescriptionScanScreen
import com.meucuidado.ui.screens.onboarding.OnboardingScreen
import com.meucuidado.ui.screens.pet.PetFormScreen
import com.meucuidado.ui.screens.health.HealthEntryFormScreen
import com.meucuidado.ui.screens.settings.PrivacyPolicyScreen
import com.meucuidado.ui.screens.settings.SettingsScreen
import com.meucuidado.ui.screens.health.WeightHistoryScreen
import com.meucuidado.ui.screens.measurements.MeasurementsScreen
import com.meucuidado.ui.screens.report.ReportScreen
import com.meucuidado.ui.screens.settings.ManageDataScreen
import com.meucuidado.ui.screens.measurements.MeasurementChartScreen
import com.meucuidado.ui.screens.report.ReportHubScreen
import com.meucuidado.domain.ReportArea
import com.meucuidado.ui.components.SubScreen
import com.meucuidado.ui.screens.feeding.FeedingTabContent
import com.meucuidado.ui.screens.water.WaterTabContent
import com.meucuidado.ui.screens.health.HealthTabContent
import androidx.compose.ui.res.stringResource
import com.meucuidado.R
import com.meucuidado.ui.screens.vaccine.VaccineFormScreen
import com.meucuidado.ui.screens.documents.PetDocumentsScreen
import com.meucuidado.ui.screens.vaccine.VaccineListScreen
// import com.meucuidado.ui.screens.partners.PartnersScreen  // PAUSADO
// PAUSADO: import do paywall comentado junto com a tela (ver PaywallScreen.kt)
// import com.meucuidado.ui.screens.paywall.PaywallScreen
import com.meucuidado.ui.screens.water.WaterConfigFormScreen

private const val PREFS_NAME       = "app_prefs"
private const val KEY_ONBOARDING   = "onboarding_done"

object Routes {
    const val ONBOARDING    = "onboarding"
    const val HOME          = "home"
    const val PET_FORM      = "pet_form?petId={petId}"
    const val DASHBOARD     = "dashboard/{petId}"
    const val MED_FORM      = "med_form/{petId}?medicationId={medicationId}"
    const val PRESCRIPTION_SCAN = "prescription_scan/{petId}"   // leitura de receita (OCR)
    const val MEAL_PLAN     = "meal_plan/{petId}?planId={planId}"    // formulário de plano alimentar
    const val WATER_CONFIG   = "water_config/{petId}"   // configuração de hidratação
    const val HEALTH_ENTRY   = "health_entry/{petId}?entryId={entryId}" // diário saúde
    const val WEIGHT_HISTORY = "weight_history/{petId}" // histórico de peso
    const val MEASUREMENTS   = "measurements/{petId}"   // glicemia, pressão, batimentos
    const val REPORT         = "report/{petId}"          // tela inicial dos relatórios
    const val REPORT_AREA    = "report/{petId}/{area}"   // relatório de uma área
    const val MEALS          = "meals/{petId}"           // plano e consumo das refeições
    const val WATER          = "water/{petId}"           // água
    const val HEALTH         = "health/{petId}"          // peso, exames e diário
    const val MEASUREMENT_CHART = "measurement_chart/{petId}/{type}"   // gráfico de medições em tela cheia
    const val PRIVACY_POLICY = "privacy_policy"           // política de privacidade
    const val SETTINGS       = "settings"                  // configurações / backup
    const val MANAGE_DATA    = "manage_data"               // limpar histórico dos relatórios
    const val PAYWALL        = "paywall"                   // assinatura premium
    const val PARTNERS       = "partners"                  // parceiros
    const val VACCINE_LIST   = "vaccine_list/{petId}"
    const val VACCINE_FORM   = "vaccine_form/{petId}?vaccineId={vaccineId}"
    const val PET_DOCUMENTS  = "pet_documents/{petId}"   // exames e documentos em PDF

    // Funções auxiliares para montar rotas com parâmetros reais
    fun petForm(petId: Long? = null)  = if (petId != null) "pet_form?petId=$petId" else "pet_form"
    fun dashboard(petId: Long)        = "dashboard/$petId"
    fun medForm(petId: Long, medicationId: Long? = null) =
        if (medicationId != null) "med_form/$petId?medicationId=$medicationId"
        else "med_form/$petId"
    fun prescriptionScan(petId: Long) = "prescription_scan/$petId"
    fun petDocuments(petId: Long) = "pet_documents/$petId"
    fun mealPlan(petId: Long, planId: Long? = null) =
        if (planId != null) "meal_plan/$petId?planId=$planId" else "meal_plan/$petId"
    fun waterConfig(petId: Long)      = "water_config/$petId"
    fun healthEntry(petId: Long, entryId: Long? = null) =
        if (entryId != null) "health_entry/$petId?entryId=$entryId"
        else "health_entry/$petId"
    fun weightHistory(petId: Long)    = "weight_history/$petId"
    fun measurements(petId: Long)     = "measurements/$petId"
    fun report(petId: Long)           = "report/$petId"
    fun reportArea(petId: Long, area: String) = "report/$petId/$area"
    fun meals(petId: Long)            = "meals/$petId"
    fun water(petId: Long)            = "water/$petId"
    fun health(petId: Long)           = "health/$petId"
    fun measurementChart(petId: Long, type: String) = "measurement_chart/$petId/$type"
    fun vaccineList(petId: Long)      = "vaccine_list/$petId"
    fun vaccineForm(petId: Long, vaccineId: Long? = null) =
        if (vaccineId != null) "vaccine_form/$petId?vaccineId=$vaccineId"
        else "vaccine_form/$petId"
}

@Composable
fun AppNavigation(
    navController: NavHostController = rememberNavController()
) {
    val context        = LocalContext.current
    val prefs          = remember { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
    val activity = LocalContext.current as? Activity
    val startDestination = remember {
        val openPetId = activity?.intent?.getLongExtra("open_today_pet_id", -1L) ?: -1L
        when {
            openPetId != -1L -> Routes.dashboard(openPetId)
            prefs.getBoolean(KEY_ONBOARDING, false) -> Routes.HOME
            else -> Routes.ONBOARDING
        }
    }

    NavHost(
        navController    = navController,
        startDestination = startDestination
    ) {

        // ── Onboarding — exibido apenas no primeiro acesso ───────────────
        composable(Routes.ONBOARDING) {
            OnboardingScreen(
                onFinish = {
                    prefs.edit().putBoolean(KEY_ONBOARDING, true).apply()
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.ONBOARDING) { inclusive = true }
                    }
                }
            )
        }

        // ── Home — lista de pets ─────────────────────────────────────────
        composable(Routes.HOME) {
            HomeScreen(
                onAddPetClick   = { navController.navigate(Routes.petForm()) },
                onPetClick      = { petId -> navController.navigate(Routes.dashboard(petId)) },
                onPrivacyPolicy = { navController.navigate(Routes.PRIVACY_POLICY) },
                onSettings      = { navController.navigate(Routes.SETTINGS) },
                onOpenPaywall   = {}
                // PAUSADO: onPartnersClick removido (Parceiros fora do app por enquanto)
            )
        }

        // ── Parceiros ─────────────────────────────────────────────────────
        // PAUSADO: rota Parceiros desligada (PartnersScreen continua no projeto)
        // composable(Routes.PARTNERS) {
        //     PartnersScreen(onNavigateBack = { navController.popBackStack() })
        // }

        // ── Política de privacidade ───────────────────────────────────────
        composable(Routes.PRIVACY_POLICY) {
            PrivacyPolicyScreen(onNavigateBack = { navController.popBackStack() })
        }

        // ── Configurações / Backup ────────────────────────────────────────
        composable(Routes.SETTINGS) {
            SettingsScreen(
                onNavigateBack = { navController.popBackStack() },
                onOpenPaywall  = {},
                onManageData   = { navController.navigate(Routes.MANAGE_DATA) }
            )
        }

        composable(Routes.MANAGE_DATA) {
            ManageDataScreen(onNavigateBack = { navController.popBackStack() })
        }

        // ── Paywall — planos premium ──────────────────────────────────────
        // PAUSADO: rota do paywall comentada enquanto a cobrança estiver desligada
        /*
        composable(Routes.PAYWALL) {
            PaywallScreen(onNavigateBack = { navController.popBackStack() })
        }
        */

        // ── Cadastro / Edição de pet ─────────────────────────────────────
        composable(
            route = Routes.PET_FORM,
            arguments = listOf(navArgument("petId") {
                type = NavType.LongType; defaultValue = -1L
            })
        ) { entry ->
            val petId = entry.arguments?.getLong("petId")?.takeIf { it != -1L }
            PetFormScreen(
                petId          = petId,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // ── Dashboard do pet (abas: Hoje, Medicamentos, Alimentação, Saúde...) ─
        composable(
            route = Routes.DASHBOARD,
            arguments = listOf(navArgument("petId") { type = NavType.LongType })
        ) { entry ->
            val petId = entry.arguments!!.getLong("petId")
            PetDashboardScreen(
                petId                = petId,
                onNavigateBack       = { navController.popBackStack() },
                onEditPet            = { navController.navigate(Routes.petForm(it)) },
                onAddMedication      = { navController.navigate(Routes.medForm(petId)) },
                onScanPrescription   = { navController.navigate(Routes.prescriptionScan(petId)) },
                onEditMedication     = { medId -> navController.navigate(Routes.medForm(petId, medId)) },
                onOpenMeals          = { navController.navigate(Routes.meals(petId)) },
                onOpenWater          = { navController.navigate(Routes.water(petId)) },
                onOpenHealth         = { navController.navigate(Routes.health(petId)) },
                onAddVaccine         = { navController.navigate(Routes.vaccineForm(petId)) },
                onEditVaccine        = { vaccineId -> navController.navigate(Routes.vaccineForm(petId, vaccineId)) },
                onOpenReportArea     = { area -> navController.navigate(Routes.reportArea(petId, area.code)) },
                onOpenMeasurementChart = { type -> navController.navigate(Routes.measurementChart(petId, type)) },
                onOpenPaywall        = {}
            )
        }

        // ── Formulário de vacina / vermífugo ──────────────────────────────────
        composable(
            route = Routes.VACCINE_FORM,
            arguments = listOf(
                navArgument("petId")    { type = NavType.LongType },
                navArgument("vaccineId"){ type = NavType.LongType; defaultValue = -1L }
            )
        ) { entry ->
            val petId     = entry.arguments!!.getLong("petId")
            val vaccineId = entry.arguments!!.getLong("vaccineId").takeIf { it != -1L }
            VaccineFormScreen(
                petId          = petId,
                vaccineId      = vaccineId,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // ── Cadastro / Edição de medicamento ─────────────────────────────
        composable(
            route = Routes.MED_FORM,
            arguments = listOf(
                navArgument("petId")       { type = NavType.LongType },
                navArgument("medicationId"){ type = NavType.LongType; defaultValue = -1L }
            )
        ) { entry ->
            val petId        = entry.arguments!!.getLong("petId")
            val medicationId = entry.arguments!!.getLong("medicationId").takeIf { it != -1L }
            MedicationFormScreen(
                petId          = petId,
                medicationId   = medicationId,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // ── Exames e documentos (PDF) ─────────────────────────────────────
        composable(
            route = Routes.PET_DOCUMENTS,
            arguments = listOf(navArgument("petId") { type = NavType.LongType })
        ) { entry ->
            PetDocumentsScreen(
                petId          = entry.arguments!!.getLong("petId"),
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // ── Leitura de receita (OCR) ──────────────────────────────────────
        composable(
            route = Routes.PRESCRIPTION_SCAN,
            arguments = listOf(navArgument("petId") { type = NavType.LongType })
        ) { entry ->
            PrescriptionScanScreen(
                petId          = entry.arguments!!.getLong("petId"),
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // ── Plano alimentar ───────────────────────────────────────────────
        composable(
            route = Routes.MEAL_PLAN,
            arguments = listOf(
                navArgument("petId")  { type = NavType.LongType },
                navArgument("planId") { type = NavType.LongType; defaultValue = -1L }
            )
        ) { entry ->
            val petId  = entry.arguments!!.getLong("petId")
            val planId = entry.arguments!!.getLong("planId").takeIf { it != -1L }
            MealPlanFormScreen(
                petId          = petId,
                planId         = planId,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // ── Configuração de água ──────────────────────────────────────────
        composable(
            route = Routes.WATER_CONFIG,
            arguments = listOf(navArgument("petId") { type = NavType.LongType })
        ) { entry ->
            val petId = entry.arguments!!.getLong("petId")
            WaterConfigFormScreen(
                petId          = petId,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // ── Formulário de entrada do diário de saúde ──────────────────────
        composable(
            route = Routes.HEALTH_ENTRY,
            arguments = listOf(
                navArgument("petId")   { type = NavType.LongType },
                navArgument("entryId") { type = NavType.LongType; defaultValue = -1L }
            )
        ) { entry ->
            val petId   = entry.arguments!!.getLong("petId")
            val entryId = entry.arguments!!.getLong("entryId").takeIf { it != -1L }
            HealthEntryFormScreen(
                petId          = petId,
                entryId        = entryId,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // ── Histórico de peso com gráfico ─────────────────────────────────
        composable(
            route = Routes.WEIGHT_HISTORY,
            arguments = listOf(navArgument("petId") { type = NavType.LongType })
        ) { entry ->
            val petId = entry.arguments!!.getLong("petId")
            WeightHistoryScreen(
                petId          = petId,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // ── Gráfico de medições ampliado ──────────────────────────────────────
        composable(
            route = Routes.MEASUREMENT_CHART,
            arguments = listOf(
                navArgument("petId") { type = NavType.LongType },
                navArgument("type")  { type = NavType.StringType }
            )
        ) { entry ->
            MeasurementChartScreen(
                petId          = entry.arguments!!.getLong("petId"),
                typeCode       = entry.arguments!!.getString("type").orEmpty(),
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // ── Refeições, água e saúde (peso, exames, diário): deixaram de ser abas ──
        composable(
            route = Routes.MEALS,
            arguments = listOf(navArgument("petId") { type = NavType.LongType })
        ) { entry ->
            val petId = entry.arguments!!.getLong("petId")
            SubScreen(title = stringResource(R.string.tab_meals), onBack = { navController.popBackStack() }) { mod ->
                FeedingTabContent(
                    petId = petId,
                    onConfigurePlan = { planId -> navController.navigate(Routes.mealPlan(petId, planId)) },
                    onOpenPaywall = {},
                    modifier = mod
                )
            }
        }

        composable(
            route = Routes.WATER,
            arguments = listOf(navArgument("petId") { type = NavType.LongType })
        ) { entry ->
            val petId = entry.arguments!!.getLong("petId")
            SubScreen(title = stringResource(R.string.tab_water), onBack = { navController.popBackStack() }) { mod ->
                WaterTabContent(
                    petId = petId,
                    onConfigureWater = { navController.navigate(Routes.waterConfig(petId)) },
                    modifier = mod
                )
            }
        }

        composable(
            route = Routes.HEALTH,
            arguments = listOf(navArgument("petId") { type = NavType.LongType })
        ) { entry ->
            val petId = entry.arguments!!.getLong("petId")
            SubScreen(title = stringResource(R.string.tab_health), onBack = { navController.popBackStack() }) { mod ->
                HealthTabContent(
                    petId = petId,
                    onNewEntry = { navController.navigate(Routes.healthEntry(petId)) },
                    onEditEntry = { navController.navigate(Routes.healthEntry(petId, it)) },
                    onWeightHistory = { navController.navigate(Routes.weightHistory(petId)) },
                    onDocuments = { navController.navigate(Routes.petDocuments(petId)) },
                    onMeasurements = null,
                    modifier = mod
                )
            }
        }

        // ── Relatório de uma área (medicação, água, medições...) ──────────────
        composable(
            route = Routes.REPORT_AREA,
            arguments = listOf(
                navArgument("petId") { type = NavType.LongType },
                navArgument("area")  { type = NavType.StringType }
            )
        ) { entry ->
            val petId = entry.arguments!!.getLong("petId")
            val area  = ReportArea.fromCode(entry.arguments!!.getString("area"))
            ReportScreen(
                petId          = petId,
                area           = area,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
