package com.meucuidado.ui.screens.dashboard

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meucuidado.ui.components.ProfileAvatar
import com.meucuidado.ui.screens.feeding.FeedingTabContent
import com.meucuidado.ui.screens.health.HealthTabContent
import com.meucuidado.ui.screens.medication.MedicationListScreen
import com.meucuidado.ui.screens.today.TodayTabContent
import com.meucuidado.ui.screens.water.WaterTabContent
import com.meucuidado.ui.utils.isTablet
import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.meucuidado.R
import com.meucuidado.domain.ReportArea
import com.meucuidado.ui.screens.measurements.MeasurementsScreen
import com.meucuidado.ui.screens.report.ReportHubScreen
import com.meucuidado.ui.screens.vaccine.VaccineListScreen
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material.icons.filled.Event
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.Box

private data class DashboardTab(
    val index: Int,
    @StringRes val labelRes: Int,
    val icon: @Composable () -> Unit
)

// Barra de baixo: o que é o diferencial do app (medições, lembretes, relatórios) fica à vista.
// Refeições, água e saúde (peso, exames, diário) abrem a partir da aba Hoje e da aba Medições.
private val dashboardTabs = listOf(
    DashboardTab(0, R.string.tab_today,        { Icon(Icons.Default.Home,         contentDescription = stringResource(R.string.tab_today)) }),
    DashboardTab(1, R.string.tab_medication,   { Icon(Icons.Default.Medication,   contentDescription = stringResource(R.string.tab_medication)) }),
    DashboardTab(2, R.string.tab_measurements, { Icon(Icons.Default.MonitorHeart, contentDescription = stringResource(R.string.tab_measurements)) }),
    DashboardTab(3, R.string.tab_reminders,    { Icon(Icons.Default.Event,        contentDescription = stringResource(R.string.tab_reminders)) }),
    DashboardTab(4, R.string.tab_reports,      { Icon(Icons.Default.Summarize,    contentDescription = stringResource(R.string.tab_reports)) })
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileDashboardScreen(
    profileId: Long,
    onNavigateBack: () -> Unit,
    onEditProfile: (Long) -> Unit,
    onAddMedication: () -> Unit = {},
    onScanPrescription: () -> Unit = {},
    onEditMedication: (Long) -> Unit = {},
    onOpenMeals: () -> Unit = {},
    onOpenWater: () -> Unit = {},
    onOpenHealth: () -> Unit = {},
    onAddVaccine: () -> Unit = {},
    onEditVaccine: (Long) -> Unit = {},
    onOpenReportArea: (ReportArea) -> Unit = {},
    onOpenMeasurementChart: (String) -> Unit = {},
    onOpenPaywall: () -> Unit = {},
    viewModel: ProfileDashboardViewModel = hiltViewModel()
) {
    LaunchedEffect(profileId) { viewModel.loadProfile(profileId) }

    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tablet = isTablet()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ProfileAvatar(photoPath = profile?.photoPath, profileName = profile?.name ?: "", size = 32.dp)
                        Column {
                            Text(
                                text  = "  ${profile?.name ?: stringResource(R.string.loading)}",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            profile?.birthDate?.let { birthDateMs ->
                                Text(
                                    text  = "  ${profileAgeLabel(context, birthDateMs)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back),
                            tint = MaterialTheme.colorScheme.onPrimary)
                    }
                },
                actions = {
                    // Saúde (peso, exames e diário): sempre à mão, mesmo fora da aba Medições
                    IconButton(onClick = onOpenHealth) {
                        Icon(Icons.Default.Favorite, contentDescription = stringResource(R.string.tab_health),
                            tint = MaterialTheme.colorScheme.onPrimary)
                    }
                    IconButton(onClick = { onEditProfile(profileId) }) {
                        Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.dashboard_edit_profile_cd),
                            tint = MaterialTheme.colorScheme.onPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor    = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        },
        bottomBar = {
            if (!tablet) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    dashboardTabs.forEach { tab ->
                        NavigationBarItem(
                            selected = selectedTab == tab.index,
                            onClick  = { selectedTab = tab.index },
                            icon     = tab.icon,
                            label    = {
                                // Limita a escala de fonte só do rótulo: com fonte grande o texto era cortado ("Medica…")
                                val d = LocalDensity.current
                                CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale = minOf(d.fontScale, 1.0f))) {
                                    Text(stringResource(tab.labelRes), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), maxLines = 1, softWrap = false)
                                }
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        if (tablet) {
            Row(
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // Menu lateral rolável: em paisagem a tela é baixa e o NavigationRail comum cortava a aba "Saúde"
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(80.dp)
                        .background(MaterialTheme.colorScheme.surface)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    dashboardTabs.forEach { tab ->
                        NavigationRailItem(
                            selected = selectedTab == tab.index,
                            onClick  = { selectedTab = tab.index },
                            icon     = tab.icon,
                            label    = { Text(stringResource(tab.labelRes), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), maxLines = 1, softWrap = false) }
                        )
                    }
                }
                Box(Modifier.weight(1f)) {
                    DashboardTabContent(
                        selectedTab = selectedTab, profileId = profileId, modifier = Modifier.fillMaxSize(),
                        onSelectTab = { selectedTab = it },
                        onAddMedication = onAddMedication, onScanPrescription = onScanPrescription,
                        onEditMedication = onEditMedication, onOpenMeals = onOpenMeals, onOpenWater = onOpenWater,
                        onOpenHealth = onOpenHealth, onAddVaccine = onAddVaccine, onEditVaccine = onEditVaccine,
                        onOpenReportArea = onOpenReportArea, onOpenMeasurementChart = onOpenMeasurementChart, onOpenPaywall = onOpenPaywall
                    )
                }
            }
        } else {
            DashboardTabContent(
                selectedTab = selectedTab, profileId = profileId, modifier = Modifier.padding(innerPadding),
                onSelectTab = { selectedTab = it },
                onAddMedication = onAddMedication, onScanPrescription = onScanPrescription,
                onEditMedication = onEditMedication, onOpenMeals = onOpenMeals, onOpenWater = onOpenWater,
                onOpenHealth = onOpenHealth, onAddVaccine = onAddVaccine, onEditVaccine = onEditVaccine,
                onOpenReportArea = onOpenReportArea, onOpenMeasurementChart = onOpenMeasurementChart, onOpenPaywall = onOpenPaywall
            )
        }
    }
}

@Composable
private fun DashboardTabContent(
    selectedTab: Int,
    profileId: Long,
    modifier: Modifier = Modifier,
    onSelectTab: (Int) -> Unit,
    onAddMedication: () -> Unit,
    onScanPrescription: () -> Unit,
    onEditMedication: (Long) -> Unit,
    onOpenMeals: () -> Unit,
    onOpenWater: () -> Unit,
    onOpenHealth: () -> Unit,
    onAddVaccine: () -> Unit,
    onEditVaccine: (Long) -> Unit,
    onOpenReportArea: (ReportArea) -> Unit,
    onOpenMeasurementChart: (String) -> Unit,
    onOpenPaywall: () -> Unit
) {
    when (selectedTab) {
        0 -> TodayTabContent(
            profileId                 = profileId,
            modifier              = modifier,
            onOpenMeals           = onOpenMeals,
            onOpenWater           = onOpenWater
        )
        1 -> MedicationListScreen(
            profileId         = profileId,
            modifier      = modifier,
            onAddClick    = onAddMedication,
            onScanClick   = onScanPrescription,
            onEditClick   = onEditMedication,
            onOpenPaywall = onOpenPaywall
        )
        2 -> Box(modifier) {
            MeasurementsScreen(
                profileId          = profileId,
                embedded       = true,
                onOpenHealth   = onOpenHealth,
                onOpenChart    = { onOpenMeasurementChart(it.code) }
            )
        }
        3 -> Box(modifier) {
            VaccineListScreen(
                profileId         = profileId,
                embedded      = true,
                onAddVaccine  = onAddVaccine,
                onEditVaccine = onEditVaccine
            )
        }
        4 -> Box(modifier) {
            ReportHubScreen(embedded = true, onOpenArea = onOpenReportArea)
        }
    }
}

private fun profileAgeLabel(context: Context, birthDateMs: Long): String {
    val birth = Calendar.getInstance().also { it.timeInMillis = birthDateMs }
    val today = Calendar.getInstance()
    var years  = today.get(Calendar.YEAR)  - birth.get(Calendar.YEAR)
    var months = today.get(Calendar.MONTH) - birth.get(Calendar.MONTH)
    if (months < 0) { years--; months += 12 }
    if (today.get(Calendar.DAY_OF_MONTH) < birth.get(Calendar.DAY_OF_MONTH)) {
        if (months == 0) { years--; months = 11 } else months--
    }
    return when {
        years > 0 && months > 0 -> "$years ${context.getString(if (years == 1) R.string.age_year else R.string.age_years)} e $months ${context.getString(if (months == 1) R.string.age_month else R.string.age_months)}"
        years > 0               -> "$years ${context.getString(if (years == 1) R.string.age_year else R.string.age_years)}"
        months > 0              -> "$months ${context.getString(if (months == 1) R.string.age_month else R.string.age_months)}"
        else                    -> context.getString(R.string.age_less_than_1_month)
    }
}
