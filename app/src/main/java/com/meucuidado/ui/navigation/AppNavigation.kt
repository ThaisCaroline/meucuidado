package com.meucuidado.ui.navigation

import android.content.Context
import androidx.compose.runtime.Composable
import android.app.Activity
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.meucuidado.ui.screens.dashboard.ProfileDashboardScreen
import com.meucuidado.ui.screens.feeding.MealPlanFormScreen
import com.meucuidado.ui.screens.home.HomeScreen
import com.meucuidado.ui.screens.medication.MedicationFormScreen
import com.meucuidado.ui.screens.medication.PrescriptionScanScreen
import com.meucuidado.ui.screens.onboarding.OnboardingScreen
import com.meucuidado.ui.screens.profile.ProfileFormScreen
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
import com.meucuidado.ui.screens.documents.ProfileDocumentsScreen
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
    const val PROFILE_FORM      = "profile_form?profileId={profileId}"
    const val DASHBOARD     = "dashboard/{profileId}"
    const val MED_FORM      = "med_form/{profileId}?medicationId={medicationId}"
    const val PRESCRIPTION_SCAN = "prescription_scan/{profileId}"   // leitura de receita (OCR)
    const val MEAL_PLAN     = "meal_plan/{profileId}?planId={planId}"    // formulário de plano alimentar
    const val WATER_CONFIG   = "water_config/{profileId}"   // configuração de hidratação
    const val HEALTH_ENTRY   = "health_entry/{profileId}?entryId={entryId}" // diário saúde
    const val WEIGHT_HISTORY = "weight_history/{profileId}" // histórico de peso
    const val MEASUREMENTS   = "measurements/{profileId}"   // glicemia, pressão, batimentos
    const val REPORT         = "report/{profileId}"          // tela inicial dos relatórios
    const val REPORT_AREA    = "report/{profileId}/{area}"   // relatório de uma área
    const val MEALS          = "meals/{profileId}"           // plano e consumo das refeições
    const val WATER          = "water/{profileId}"           // água
    const val HEALTH         = "health/{profileId}"          // peso, exames e diário
    const val MEASUREMENT_CHART = "measurement_chart/{profileId}/{type}"   // gráfico de medições em tela cheia
    const val PRIVACY_POLICY = "privacy_policy"           // política de privacidade
    const val SETTINGS       = "settings"                  // configurações / backup
    const val MANAGE_DATA    = "manage_data"               // limpar histórico dos relatórios
    const val PAYWALL        = "paywall"                   // assinatura premium
    const val PARTNERS       = "partners"                  // parceiros
    const val VACCINE_LIST   = "vaccine_list/{profileId}"
    const val VACCINE_FORM   = "vaccine_form/{profileId}?vaccineId={vaccineId}"
    const val PROFILE_DOCUMENTS  = "profile_documents/{profileId}"   // exames e documentos em PDF

    // Funções auxiliares para montar rotas com parâmetros reais
    fun profileForm(profileId: Long? = null)  = if (profileId != null) "profile_form?profileId=$profileId" else "profile_form"
    fun dashboard(profileId: Long)        = "dashboard/$profileId"
    fun medForm(profileId: Long, medicationId: Long? = null) =
        if (medicationId != null) "med_form/$profileId?medicationId=$medicationId"
        else "med_form/$profileId"
    fun prescriptionScan(profileId: Long) = "prescription_scan/$profileId"
    fun profileDocuments(profileId: Long) = "profile_documents/$profileId"
    fun mealPlan(profileId: Long, planId: Long? = null) =
        if (planId != null) "meal_plan/$profileId?planId=$planId" else "meal_plan/$profileId"
    fun waterConfig(profileId: Long)      = "water_config/$profileId"
    fun healthEntry(profileId: Long, entryId: Long? = null) =
        if (entryId != null) "health_entry/$profileId?entryId=$entryId"
        else "health_entry/$profileId"
    fun weightHistory(profileId: Long)    = "weight_history/$profileId"
    fun measurements(profileId: Long)     = "measurements/$profileId"
    fun report(profileId: Long)           = "report/$profileId"
    fun reportArea(profileId: Long, area: String) = "report/$profileId/$area"
    fun meals(profileId: Long)            = "meals/$profileId"
    fun water(profileId: Long)            = "water/$profileId"
    fun health(profileId: Long)           = "health/$profileId"
    fun measurementChart(profileId: Long, type: String) = "measurement_chart/$profileId/$type"
    fun vaccineList(profileId: Long)      = "vaccine_list/$profileId"
    fun vaccineForm(profileId: Long, vaccineId: Long? = null) =
        if (vaccineId != null) "vaccine_form/$profileId?vaccineId=$vaccineId"
        else "vaccine_form/$profileId"
}

@Composable
fun AppNavigation(
    navController: NavHostController = rememberNavController()
) {
    val context        = LocalContext.current
    val prefs          = remember { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
    val activity = LocalContext.current as? Activity
    val startDestination = remember {
        if (prefs.getBoolean(KEY_ONBOARDING, false)) Routes.HOME else Routes.ONBOARDING
    }

    // Atalho de notificação: abre o perfil POR CIMA da lista, para o botão Voltar ter para onde ir
    var shortcutHandled by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val openProfileId = activity?.intent?.getLongExtra("open_today_profile_id", -1L) ?: -1L
        if (!shortcutHandled && openProfileId != -1L && startDestination == Routes.HOME) {
            shortcutHandled = true
            navController.navigate(Routes.dashboard(openProfileId))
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

        // ── Home — lista de perfis ─────────────────────────────────────────
        composable(Routes.HOME) {
            HomeScreen(
                onAddProfileClick   = { navController.navigate(Routes.profileForm()) },
                onProfileClick      = { profileId -> navController.navigate(Routes.dashboard(profileId)) },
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

        // ── Cadastro / Edição de perfil ─────────────────────────────────────
        composable(
            route = Routes.PROFILE_FORM,
            arguments = listOf(navArgument("profileId") {
                type = NavType.LongType; defaultValue = -1L
            })
        ) { entry ->
            val profileId = entry.arguments?.getLong("profileId")?.takeIf { it != -1L }
            ProfileFormScreen(
                profileId          = profileId,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // ── Dashboard do perfil (abas: Hoje, Medicamentos, Alimentação, Saúde...) ─
        composable(
            route = Routes.DASHBOARD,
            arguments = listOf(navArgument("profileId") { type = NavType.LongType })
        ) { entry ->
            val profileId = entry.arguments!!.getLong("profileId")
            ProfileDashboardScreen(
                profileId                = profileId,
                onNavigateBack       = { navController.popBackStack() },
                onEditProfile            = { navController.navigate(Routes.profileForm(it)) },
                onAddMedication      = { navController.navigate(Routes.medForm(profileId)) },
                onScanPrescription   = { navController.navigate(Routes.prescriptionScan(profileId)) },
                onEditMedication     = { medId -> navController.navigate(Routes.medForm(profileId, medId)) },
                onOpenMeals          = { navController.navigate(Routes.meals(profileId)) },
                onOpenWater          = { navController.navigate(Routes.water(profileId)) },
                onOpenHealth         = { navController.navigate(Routes.health(profileId)) },
                onAddVaccine         = { navController.navigate(Routes.vaccineForm(profileId)) },
                onEditVaccine        = { vaccineId -> navController.navigate(Routes.vaccineForm(profileId, vaccineId)) },
                onOpenReportArea     = { area -> navController.navigate(Routes.reportArea(profileId, area.code)) },
                onOpenMeasurementChart = { type -> navController.navigate(Routes.measurementChart(profileId, type)) },
                onOpenPaywall        = {}
            )
        }

        // ── Formulário de vacina / vermífugo ──────────────────────────────────
        composable(
            route = Routes.VACCINE_FORM,
            arguments = listOf(
                navArgument("profileId")    { type = NavType.LongType },
                navArgument("vaccineId"){ type = NavType.LongType; defaultValue = -1L }
            )
        ) { entry ->
            val profileId     = entry.arguments!!.getLong("profileId")
            val vaccineId = entry.arguments!!.getLong("vaccineId").takeIf { it != -1L }
            VaccineFormScreen(
                profileId          = profileId,
                vaccineId      = vaccineId,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // ── Cadastro / Edição de medicamento ─────────────────────────────
        composable(
            route = Routes.MED_FORM,
            arguments = listOf(
                navArgument("profileId")       { type = NavType.LongType },
                navArgument("medicationId"){ type = NavType.LongType; defaultValue = -1L }
            )
        ) { entry ->
            val profileId        = entry.arguments!!.getLong("profileId")
            val medicationId = entry.arguments!!.getLong("medicationId").takeIf { it != -1L }
            MedicationFormScreen(
                profileId          = profileId,
                medicationId   = medicationId,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // ── Exames e documentos (PDF) ─────────────────────────────────────
        composable(
            route = Routes.PROFILE_DOCUMENTS,
            arguments = listOf(navArgument("profileId") { type = NavType.LongType })
        ) { entry ->
            ProfileDocumentsScreen(
                profileId          = entry.arguments!!.getLong("profileId"),
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // ── Leitura de receita (OCR) ──────────────────────────────────────
        composable(
            route = Routes.PRESCRIPTION_SCAN,
            arguments = listOf(navArgument("profileId") { type = NavType.LongType })
        ) { entry ->
            PrescriptionScanScreen(
                profileId          = entry.arguments!!.getLong("profileId"),
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // ── Plano alimentar ───────────────────────────────────────────────
        composable(
            route = Routes.MEAL_PLAN,
            arguments = listOf(
                navArgument("profileId")  { type = NavType.LongType },
                navArgument("planId") { type = NavType.LongType; defaultValue = -1L }
            )
        ) { entry ->
            val profileId  = entry.arguments!!.getLong("profileId")
            val planId = entry.arguments!!.getLong("planId").takeIf { it != -1L }
            MealPlanFormScreen(
                profileId          = profileId,
                planId         = planId,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // ── Configuração de água ──────────────────────────────────────────
        composable(
            route = Routes.WATER_CONFIG,
            arguments = listOf(navArgument("profileId") { type = NavType.LongType })
        ) { entry ->
            val profileId = entry.arguments!!.getLong("profileId")
            WaterConfigFormScreen(
                profileId          = profileId,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // ── Formulário de entrada do diário de saúde ──────────────────────
        composable(
            route = Routes.HEALTH_ENTRY,
            arguments = listOf(
                navArgument("profileId")   { type = NavType.LongType },
                navArgument("entryId") { type = NavType.LongType; defaultValue = -1L }
            )
        ) { entry ->
            val profileId   = entry.arguments!!.getLong("profileId")
            val entryId = entry.arguments!!.getLong("entryId").takeIf { it != -1L }
            HealthEntryFormScreen(
                profileId          = profileId,
                entryId        = entryId,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // ── Histórico de peso com gráfico ─────────────────────────────────
        composable(
            route = Routes.WEIGHT_HISTORY,
            arguments = listOf(navArgument("profileId") { type = NavType.LongType })
        ) { entry ->
            val profileId = entry.arguments!!.getLong("profileId")
            WeightHistoryScreen(
                profileId          = profileId,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // ── Gráfico de medições ampliado ──────────────────────────────────────
        composable(
            route = Routes.MEASUREMENT_CHART,
            arguments = listOf(
                navArgument("profileId") { type = NavType.LongType },
                navArgument("type")  { type = NavType.StringType }
            )
        ) { entry ->
            MeasurementChartScreen(
                profileId          = entry.arguments!!.getLong("profileId"),
                typeCode       = entry.arguments!!.getString("type").orEmpty(),
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // ── Refeições, água e saúde (peso, exames, diário): deixaram de ser abas ──
        composable(
            route = Routes.MEALS,
            arguments = listOf(navArgument("profileId") { type = NavType.LongType })
        ) { entry ->
            val profileId = entry.arguments!!.getLong("profileId")
            SubScreen(title = stringResource(R.string.tab_meals), onBack = { navController.popBackStack() }) { mod ->
                FeedingTabContent(
                    profileId = profileId,
                    onConfigurePlan = { planId -> navController.navigate(Routes.mealPlan(profileId, planId)) },
                    onOpenPaywall = {},
                    modifier = mod
                )
            }
        }

        composable(
            route = Routes.WATER,
            arguments = listOf(navArgument("profileId") { type = NavType.LongType })
        ) { entry ->
            val profileId = entry.arguments!!.getLong("profileId")
            SubScreen(title = stringResource(R.string.tab_water), onBack = { navController.popBackStack() }) { mod ->
                WaterTabContent(
                    profileId = profileId,
                    onConfigureWater = { navController.navigate(Routes.waterConfig(profileId)) },
                    modifier = mod
                )
            }
        }

        composable(
            route = Routes.HEALTH,
            arguments = listOf(navArgument("profileId") { type = NavType.LongType })
        ) { entry ->
            val profileId = entry.arguments!!.getLong("profileId")
            SubScreen(title = stringResource(R.string.tab_health), onBack = { navController.popBackStack() }) { mod ->
                HealthTabContent(
                    profileId = profileId,
                    onNewEntry = { navController.navigate(Routes.healthEntry(profileId)) },
                    onEditEntry = { navController.navigate(Routes.healthEntry(profileId, it)) },
                    onWeightHistory = { navController.navigate(Routes.weightHistory(profileId)) },
                    onDocuments = { navController.navigate(Routes.profileDocuments(profileId)) },
                    onMeasurements = null,
                    modifier = mod
                )
            }
        }

        // ── Relatório de uma área (medicação, água, medições...) ──────────────
        composable(
            route = Routes.REPORT_AREA,
            arguments = listOf(
                navArgument("profileId") { type = NavType.LongType },
                navArgument("area")  { type = NavType.StringType }
            )
        ) { entry ->
            val profileId = entry.arguments!!.getLong("profileId")
            val area  = ReportArea.fromCode(entry.arguments!!.getString("area"))
            ReportScreen(
                profileId          = profileId,
                area           = area,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
