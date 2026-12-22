package com.meucuidado.ui.screens.report

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.meucuidado.R
import com.meucuidado.domain.EventTypes
import com.meucuidado.ui.utils.WaterUnits
import com.meucuidado.data.db.entity.HealthPhotoEntity
import com.meucuidado.data.db.entity.MealLogEntity
import com.meucuidado.data.db.entity.MedicationLogEntity
import com.meucuidado.data.db.entity.SporadicMealLogEntity
import com.meucuidado.data.db.entity.WaterLogEntity
import com.meucuidado.data.db.entity.WeightRecordEntity
import java.io.File
import com.meucuidado.domain.PetReport
import com.meucuidado.domain.DiaryOptions
import com.meucuidado.domain.ReportPeriod
import com.meucuidado.domain.ReportArea
import com.meucuidado.domain.MeasurementType
import com.meucuidado.domain.ReportCharts
import com.meucuidado.domain.ReportGenerator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.meucuidado.ui.ads.InterstitialAdManager
import com.meucuidado.ui.utils.adaptiveHorizontalPadding

private data class FoodDayEditState(
    val day: String,
    val totalGrams: Double,
    val unit: String,
    val mealLogs: List<MealLogEntity>,
    val sporadicLogs: List<SporadicMealLogEntity>
)

private data class WaterDayEditState(
    val day: String,
    val totalMl: Double,
    val logs: List<WaterLogEntity>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportScreen(
    petId: Long,
    area: ReportArea,
    onNavigateBack: () -> Unit,
    viewModel: ReportViewModel = hiltViewModel()
) {
    LaunchedEffect(petId, area) {
        viewModel.setArea(area)
        viewModel.load(petId)
    }

    val state      by viewModel.state.collectAsStateWithLifecycle()
    val isPremium  by viewModel.isPremium.collectAsStateWithLifecycle()
    val context    = LocalContext.current
    val snackbarHost = remember { SnackbarHostState() }
    val interstitialAd = remember { InterstitialAdManager(context) }
    LaunchedEffect(petId) {
        if (!isPremium) {
            val activity = context as? android.app.Activity
            activity?.let { interstitialAd.show(it) }
        }
    }

    LaunchedEffect(state.pdfFile) {
        val file = state.pdfFile ?: return@LaunchedEffect
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type    = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.report_share_pdf_chooser)))
        viewModel.clearPdfFile()
    }

    LaunchedEffect(state.error) {
        state.error?.let {
            snackbarHost.showSnackbar(it)
            viewModel.clearError()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.report_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor          = MaterialTheme.colorScheme.primary,
                    titleContentColor       = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { innerPadding ->

        when {
            state.isLoading -> {
                Box(
                    modifier          = Modifier.fillMaxSize().padding(innerPadding),
                    contentAlignment  = Alignment.Center
                ) { CircularProgressIndicator() }
            }

            state.report != null -> {
                ReportContent(
                    report              = state.report!!,
                    area                = area,
                    measurementTypes    = state.measurementTypes,
                    onToggleType        = { viewModel.toggleMeasurementType(it) },
                    isPdfGenerating     = state.isPdfGenerating,
                    onShareText         = {
                        val text   = viewModel.getShareText() ?: return@ReportContent
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        context.startActivity(Intent.createChooser(intent, context.getString(R.string.report_share_chooser)))
                    },
                    onGeneratePdf       = { viewModel.generatePdf() },
                    period              = state.period,
                    onChangePeriod      = { viewModel.changePeriod(it) },
                    onUpdateMedicationLog    = { viewModel.updateMedicationLog(it) },
                    onDeleteMedicationLog    = { viewModel.deleteMedicationLog(it) },
                    onUpdateFoodDailyTotal   = { ml, sl, t -> viewModel.updateFoodDailyTotal(ml, sl, t) },
                    onUpdateWaterDailyTotal  = { logs, t -> viewModel.updateWaterDailyTotal(logs, t) },
                    onUpdateWeightRecord     = { viewModel.updateWeightRecord(it) },
                    onDeleteWeightRecord     = { viewModel.deleteWeightRecord(it) },
                    modifier            = Modifier.padding(innerPadding)
                )
            }

            else -> {
                Box(
                    modifier         = Modifier.fillMaxSize().padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        stringResource(R.string.report_loading_error),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun ReportContent(
    report: PetReport,
    area: ReportArea,
    measurementTypes: Set<MeasurementType>,
    onToggleType: (MeasurementType) -> Unit,
    isPdfGenerating: Boolean,
    onShareText: () -> Unit,
    onGeneratePdf: () -> Unit,
    period: ReportPeriod,
    onChangePeriod: (ReportPeriod) -> Unit,
    onUpdateMedicationLog: (MedicationLogEntity) -> Unit,
    onDeleteMedicationLog: (Long) -> Unit,
    onUpdateFoodDailyTotal: (List<MealLogEntity>, List<SporadicMealLogEntity>, Double) -> Unit,
    onUpdateWaterDailyTotal: (List<WaterLogEntity>, Double) -> Unit,
    onUpdateWeightRecord: (WeightRecordEntity) -> Unit,
    onDeleteWeightRecord: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val dateFmt  = remember { SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("pt-BR")) }
    val timeFmt  = remember { SimpleDateFormat("dd/MM HH:mm", Locale.forLanguageTag("pt-BR")) }

    var editingMedLog       by remember { mutableStateOf<MedicationLogEntity?>(null) }
    var editingFoodDay      by remember { mutableStateOf<FoodDayEditState?>(null) }
    var editingWaterDay     by remember { mutableStateOf<WaterDayEditState?>(null) }
    var editingWeightRecord by remember { mutableStateOf<WeightRecordEntity?>(null) }

    editingMedLog?.let { log ->
        EditMedicationLogDialog(
            log       = log,
            onConfirm = { updated -> onUpdateMedicationLog(updated); editingMedLog = null },
            onDelete  = { onDeleteMedicationLog(log.id); editingMedLog = null },
            onDismiss = { editingMedLog = null }
        )
    }
    editingFoodDay?.let { state ->
        EditFoodDayDialog(
            state     = state,
            onConfirm = { newTotal -> onUpdateFoodDailyTotal(state.mealLogs, state.sporadicLogs, newTotal); editingFoodDay = null },
            onDismiss = { editingFoodDay = null }
        )
    }
    editingWaterDay?.let { state ->
        EditWaterDayDialog(
            state     = state,
            onConfirm = { newTotal -> onUpdateWaterDailyTotal(state.logs, newTotal); editingWaterDay = null },
            onDismiss = { editingWaterDay = null }
        )
    }
    editingWeightRecord?.let { record ->
        EditWeightDialog(
            record    = record,
            onConfirm = { updated -> onUpdateWeightRecord(updated); editingWeightRecord = null },
            onDelete  = { onDeleteWeightRecord(record.id); editingWeightRecord = null },
            onDismiss = { editingWeightRecord = null }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = adaptiveHorizontalPadding()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(Modifier.height(8.dp))

        val periods = listOf(
            ReportPeriod.Days(7)   to stringResource(R.string.report_period_7d),
            ReportPeriod.Days(30)  to stringResource(R.string.report_period_30d),
            ReportPeriod.Days(90)  to stringResource(R.string.report_period_90d),
            ReportPeriod.Days(365) to stringResource(R.string.report_period_1y),
            ReportPeriod.All       to stringResource(R.string.report_period_all)
        )

        Text(stringResource(R.string.report_period_label), style = MaterialTheme.typography.labelMedium)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement   = Arrangement.spacedBy(4.dp)
        ) {
            periods.forEach { (p, label) ->
                FilterChip(
                    selected = period == p,
                    onClick  = { onChangePeriod(p) },
                    label    = { Text(label, style = MaterialTheme.typography.labelSmall) }
                )
            }
            FilterChip(
                selected = period is ReportPeriod.Custom,
                onClick  = {
                    if (period !is ReportPeriod.Custom) {
                        val (s, e) = period.resolve()
                        // Começa com o intervalo atual (limitado ao primeiro dado, se "Tudo")
                        onChangePeriod(ReportPeriod.Custom(if (period == ReportPeriod.All) e - 30L * 86_400_000 else s, e))
                    }
                },
                label    = { Text(stringResource(R.string.report_period_custom), style = MaterialTheme.typography.labelSmall) }
            )
        }

        // Datas livres: de... até... (não pode ser no futuro; se uma passar da outra, a outra acompanha)
        if (period is ReportPeriod.Custom) {
            var picking by remember { mutableStateOf<Boolean?>(null) }   // true = "De", false = "Até"
            val today = System.currentTimeMillis()
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement   = Arrangement.spacedBy(4.dp)
            ) {
                OutlinedButton(onClick = { picking = true }) {
                    Text(stringResource(R.string.report_period_from, dateFmt.format(Date(minOf(period.start, period.end)))))
                }
                OutlinedButton(onClick = { picking = false }) {
                    Text(stringResource(R.string.report_period_until, dateFmt.format(Date(maxOf(period.start, period.end)))))
                }
            }
            picking?.let { isFrom ->
                val current = if (isFrom) minOf(period.start, period.end) else maxOf(period.start, period.end)
                val state = rememberDatePickerState(
                    initialSelectedDateMillis = localDayToUtc(current),
                    selectableDates = object : SelectableDates {
                        override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= localDayToUtc(today)
                    }
                )
                DatePickerDialog(
                    onDismissRequest = { picking = null },
                    confirmButton = {
                        TextButton(onClick = {
                            state.selectedDateMillis?.let { utc ->
                                val picked = utcDayToLocal(utc)
                                val from = minOf(period.start, period.end)
                                val until = maxOf(period.start, period.end)
                                onChangePeriod(
                                    if (isFrom) ReportPeriod.Custom(picked, maxOf(picked, until))
                                    else ReportPeriod.Custom(minOf(picked, from), picked)
                                )
                            }
                            picking = null
                        }) { Text(stringResource(R.string.action_ok)) }
                    },
                    dismissButton = {
                        TextButton(onClick = { picking = null }) { Text(stringResource(R.string.action_cancel)) }
                    }
                ) { DatePicker(state = state) }
            }
        }

        val (actualStart, actualEnd) = remember(report) { actualDataDateRange(report) }
        val periodLabel = if (dateFmt.format(Date(actualStart)) == dateFmt.format(Date(actualEnd)))
            dateFmt.format(Date(actualStart))
        else
            stringResource(R.string.reportscreen_date_range, dateFmt.format(Date(actualStart)), dateFmt.format(Date(actualEnd)))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors   = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(R.string.report_header, report.pet.name),
                    style      = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    stringResource(area.labelRes),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    periodLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Medições: a pessoa marca quais tipos quer no relatório (um tipo precisa ficar marcado)
        if (area == ReportArea.MEASUREMENTS) {
            Text(stringResource(R.string.report_measure_types_label), style = MaterialTheme.typography.labelMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement   = Arrangement.spacedBy(4.dp)
            ) {
                MeasurementType.entries.forEach { t ->
                    FilterChip(
                        selected = t in measurementTypes,
                        onClick  = { onToggleType(t) },
                        label    = { Text(stringResource(t.labelRes), style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }

        // Gráficos da área (os mesmos que vão no PDF)
        val ctx = androidx.compose.ui.platform.LocalContext.current
        val charts = remember(report, area, measurementTypes) {
            ReportGenerator.buildDoc(ctx, report, area, measurementTypes)
                .blocks.filterIsInstance<ReportGenerator.Block.Chart>()
        }
        charts.forEach { chart ->
            SummaryCard(title = chart.title) {
                val bitmap = remember(chart) { ReportCharts.toBitmap(chart.spec, 1030).asImageBitmap() }
                androidx.compose.foundation.Image(
                    bitmap = bitmap,
                    contentDescription = chart.title,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (area == ReportArea.MEDICATION) {
        SummaryCard(title = stringResource(R.string.report_section_medications)) {
            if (report.activeMedications.isEmpty()) {
                Text(stringResource(R.string.report_no_medications), style = MaterialTheme.typography.bodySmall)
            } else {
                val timeFmtLocal = remember { SimpleDateFormat("dd/MM HH:mm", Locale.forLanguageTag("pt-BR")) }
                val dateFmtLocal = remember { SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("pt-BR")) }
                report.activeMedications.forEach { med ->
                    Text(
                        "• ${med.name} — ${med.dose} ${med.doseUnit}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    val freqText = if (med.frequencyType == "INTERVAL")
                        stringResource(R.string.reportscreen_med_every_hours, med.frequencyHours.toString())
                    else
                        stringResource(R.string.reportscreen_med_fixed_times, med.fixedTimes?.removeSurrounding("[", "]")?.replace("\"", "")?.replace(",", ", ") ?: "")
                    val periodLabel = if (med.isContinuous)
                        stringResource(R.string.reportscreen_med_since, dateFmtLocal.format(Date(med.startDate)))
                    else if (med.endDate != null)
                        stringResource(R.string.reportscreen_date_range, dateFmtLocal.format(Date(med.startDate)), dateFmtLocal.format(Date(med.endDate)))
                    else
                        stringResource(R.string.reportscreen_med_start, dateFmtLocal.format(Date(med.startDate)))
                    Text(
                        "  $freqText · $periodLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val logsThisMed = report.medicationLogs
                        .filter { it.medicationId == med.id }
                        .sortedBy { it.scheduledAt }
                    if (logsThisMed.isNotEmpty() && report.medicationLogs.size > 40) {
                        val dueLogs = logsThisMed.filter { it.scheduledAt <= System.currentTimeMillis() }
                        if (dueLogs.isNotEmpty()) {
                            val taken = dueLogs.count { it.status == "TAKEN" }
                            Text(
                                "  " + stringResource(R.string.report_med_adherence, taken, dueLogs.size, taken * 100 / dueLogs.size),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    if (logsThisMed.isNotEmpty() && report.medicationLogs.size <= 40) {
                        logsThisMed.forEach { log ->
                            val statusLabel = when (log.status) {
                                "TAKEN"     -> stringResource(R.string.dose_status_taken_icon)
                                "NOT_TAKEN" -> stringResource(R.string.dose_status_not_taken_icon)
                                "VOMITED"   -> stringResource(R.string.dose_status_vomited_icon)
                                else        -> stringResource(R.string.dose_status_pending)
                            }
                            Text(
                                "  ${timeFmtLocal.format(Date(log.scheduledAt))} — $statusLabel  ✏",
                                style    = MaterialTheme.typography.bodySmall,
                                color    = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.clickable { editingMedLog = log }
                            )
                        }
                    }
                }
            }
        }
        }

        if (area == ReportArea.MEALS) {
        SummaryCard(title = stringResource(R.string.report_section_feeding)) {
            if (report.mealPlans.isEmpty()) {
                Text(stringResource(R.string.report_no_plan), style = MaterialTheme.typography.bodySmall)
            } else {
                report.mealPlans.forEach { plan ->
                    val foodLabel = when (plan.foodType) {
                        "DRY_KIBBLE"  -> stringResource(R.string.food_type_dry_kibble)
                        "WET_FOOD"    -> stringResource(R.string.food_type_wet_food)
                        "NATURAL"     -> stringResource(R.string.food_type_natural)
                        "THERAPEUTIC" -> stringResource(R.string.food_type_therapeutic)
                        else          -> stringResource(R.string.food_type_other)
                    }
                    val unitForPlan = report.meals.firstOrNull { it.mealPlanId == plan.id }?.quantityUnit ?: "g"
                    Text(
                        "• $foodLabel${if (plan.dailyQuantityGrams != null) stringResource(R.string.reportscreen_plan_daily_qty, plan.dailyQuantityGrams!!.toInt(), unitForPlan) else ""}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (!plan.foodDetails.isNullOrBlank()) {
                        Text("  ${plan.foodDetails}", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (!plan.restrictions.isNullOrBlank()) {
                        Text(stringResource(R.string.report_restrictions, plan.restrictions!!), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        SummaryCard(title = stringResource(R.string.report_section_feeding_period)) {
            if (report.mealLogs.isEmpty() && report.sporadicLogs.isEmpty()) {
                Text(stringResource(R.string.report_no_meals), style = MaterialTheme.typography.bodySmall)
            } else {
                val mealsById     = report.meals.associateBy { it.id }
                val planById      = report.mealPlans.associateBy { it.id }
                val mealsByDay    = report.mealLogs.sortedBy { it.date }
                    .groupBy { dateFmt.format(Date(it.date)) }
                val sporadicByDay = report.sporadicLogs.sortedBy { it.registeredAt }
                    .groupBy { dateFmt.format(Date(it.registeredAt)) }
                val orderedDays   = (report.mealLogs.map { it.date } + report.sporadicLogs.map { it.registeredAt })
                    .sorted().map { dateFmt.format(Date(it)) }.distinct()

                if (orderedDays.size > 14) {
                    Text(stringResource(R.string.report_detail_omitted), style = MaterialTheme.typography.bodySmall)
                }
                (if (orderedDays.size <= 14) orderedDays else emptyList()).forEach { day ->
                    val dayMealLogs     = mealsByDay[day] ?: emptyList()
                    val daySporadicLogs = sporadicByDay[day] ?: emptyList()
                    val byUnit = dayMealLogs.groupBy { log ->
                        mealsById[log.mealId]?.quantityUnit ?: "g"
                    }
                    val unitLines = byUnit.entries.map { (unit, logs) ->
                        val total = logs.sumOf { log ->
                            (mealsById[log.mealId]?.quantityGrams ?: 0.0) * log.eatenPercentage / 100.0
                        }
                        val types = logs.mapNotNull { log ->
                            mealsById[log.mealId]?.mealPlanId?.let { planId ->
                                when (planById[planId]?.foodType) {
                                    "DRY_KIBBLE"  -> stringResource(R.string.food_type_dry_kibble)
                                    "WET_FOOD"    -> stringResource(R.string.food_type_wet_food)
                                    "NATURAL"     -> stringResource(R.string.food_type_natural)
                                    "THERAPEUTIC" -> stringResource(R.string.food_type_therapeutic)
                                    else          -> null
                                }
                            }
                        }.distinct()
                        val typeLabel = if (types.isNotEmpty()) " · ${types.joinToString(", ")}" else ""
                        Triple(total, unit, "${total.toInt()} $unit$typeLabel")
                    }
                    val sporadicTotal = daySporadicLogs.sumOf { it.amountGrams ?: 0.0 }
                    val editTotal = (unitLines.firstOrNull()?.first ?: 0.0) + sporadicTotal
                    val editUnit  = unitLines.firstOrNull()?.second ?: "g"

                    Column(modifier = Modifier.clickable {
                        editingFoodDay = FoodDayEditState(day, editTotal, editUnit, dayMealLogs, daySporadicLogs)
                    }) {
                        Text(
                            "$day  ✏",
                            style      = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        unitLines.forEach { (_, _, label) ->
                            Text(
                                "  $label",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        val sporadicGroups = daySporadicLogs
                            .groupBy { (it.description?.trim() ?: "") to it.amountUnit }
                            .entries.toList()
                        sporadicGroups.forEachIndexed { index, (key, logs) ->
                            val (desc, unit) = key
                            val total  = logs.sumOf { it.amountGrams ?: 0.0 }
                            val amount = if (total > 0) "${total.toInt()} $unit" else ""
                            val line   = when {
                                amount.isNotBlank() && desc.isNotBlank() -> "$amount $desc"
                                amount.isNotBlank() -> amount
                                desc.isNotBlank()   -> desc
                                else                -> return@forEachIndexed
                            }
                            if (index > 0) Spacer(Modifier.height(4.dp))
                            Text(
                                "  $line",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        }

        if (area == ReportArea.WATER) {
        SummaryCard(title = stringResource(R.string.report_section_water)) {
            if (report.waterLogs.isEmpty()) {
                Text(stringResource(R.string.report_no_water), style = MaterialTheme.typography.bodySmall)
            } else {
                val waterByDay = report.waterLogs.sortedBy { it.registeredAt }.groupBy { dateFmt.format(Date(it.registeredAt)) }
                if (waterByDay.size > 14) {
                    val totalMl = report.waterLogs.sumOf { it.amountMl }
                    Text(stringResource(R.string.report_water_total, WaterUnits.formatLiters(totalMl)), style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(R.string.report_water_days, waterByDay.size), style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(R.string.report_water_avg, "%.1f".format(java.util.Locale.getDefault(), totalMl.toDouble() / waterByDay.size / 1000.0)), style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(R.string.report_detail_omitted), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                (if (waterByDay.size <= 14) waterByDay else emptyMap())
                    .forEach { (day, logs) ->
                        val totalMl = logs.sumOf { it.amountMl }
                        Text(
                            "$day: ${WaterUnits.formatLiters(totalMl)} L  ✏",
                            style      = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier   = Modifier.clickable {
                                editingWaterDay = WaterDayEditState(day, totalMl, logs)
                            }
                        )
                    }
            }
        }
        }

        if (area == ReportArea.DIARY) {
        SummaryCard(title = stringResource(R.string.report_section_health)) {
            if (report.healthEntries.isEmpty()) {
                Text(stringResource(R.string.report_no_water), style = MaterialTheme.typography.bodySmall)
            } else {
                val ctxDiary = androidx.compose.ui.platform.LocalContext.current
                // Cada entrada vira uma linha: data, como se sentiu, sintomas, sono e observação (as 30 mais recentes)
                val rows = report.healthEntries.sortedByDescending { it.registeredAt }.take(30).map { entry ->
                    val parts = DiaryOptions.summary(ctxDiary, entry) + listOfNotNull(entry.observations?.takeIf { it.isNotBlank() })
                    dateFmt.format(Date(entry.registeredAt)) to parts
                }.filter { it.second.isNotEmpty() }
                if (rows.isEmpty()) {
                    Text(
                        stringResource(R.string.report_health_entries_no_notes, report.healthEntries.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    rows.forEach { (date, parts) ->
                        Text("$date — ${parts.joinToString(" · ")}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        }

        val shownMeasurements = report.measurements.filter { MeasurementType.fromCode(it.type) in measurementTypes }
        if (area == ReportArea.MEASUREMENTS && shownMeasurements.isNotEmpty()) {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            SummaryCard(title = stringResource(R.string.report_section_measurements)) {
                com.meucuidado.domain.ReportGenerator.measurementSummaryLines(ctx, shownMeasurements)
                    .forEach { (isTitle, line) ->
                        if (isTitle) {
                            Text(
                                line,
                                style    = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        } else {
                            Text(line, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                Text(
                    stringResource(R.string.measure_disclaimer),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }

        if (area == ReportArea.WEIGHT) {
        SummaryCard(title = stringResource(R.string.report_section_weight)) {
            if (report.weightRecords.isEmpty()) {
                Text(stringResource(R.string.report_no_weight), style = MaterialTheme.typography.bodySmall)
            } else {
                report.weightRecords.sortedByDescending { it.date }.forEach { w ->
                    val note = if (!w.notes.isNullOrBlank()) " — ${w.notes}" else ""
                    Text(
                        "${dateFmt.format(Date(w.date))}: ${com.meucuidado.ui.utils.formatKg(w.weightKg)} kg$note  ✏",
                        style    = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.clickable { editingWeightRecord = w }
                    )
                }
            }
        }
        }

        if (area == ReportArea.EVENTS && report.lastVaccineDoses.isNotEmpty()) {
            SummaryCard(title = stringResource(R.string.report_section_vaccines)) {
                EventTypes.displayOrder.forEachIndexed { idx, type ->
                    val items = report.lastVaccineDoses.filter { (if (it.type in EventTypes.displayOrder) it.type else EventTypes.OTHER) == type }
                    if (items.isNotEmpty()) {
                        Text(
                            stringResource(EventTypes.sectionLabel(type)) + ":",
                            style    = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(top = if (idx == 0) 0.dp else 6.dp, bottom = 2.dp)
                        )
                        items.forEach { v ->
                            val date = v.administeredAt?.let { dateFmt.format(Date(it)) } ?: "—"
                            val next = v.nextDueDate?.let { stringResource(R.string.reportscreen_next_due, dateFmt.format(Date(it))) } ?: ""
                            Text("${v.name} — $date$next", style = MaterialTheme.typography.bodySmall)
                            if (!v.notes.isNullOrBlank())
                                Text(v.notes, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        if (area == ReportArea.EVENTS && report.lastVaccineDoses.isEmpty()) {
            SummaryCard(title = stringResource(R.string.report_section_vaccines)) {
                Text(stringResource(R.string.report_no_events), style = MaterialTheme.typography.bodySmall)
            }
        }

        if (area == ReportArea.DIARY && report.photos.isNotEmpty()) {
            SummaryCard(title = stringResource(R.string.report_section_photos)) {
                val photosByDay = report.photos.groupBy { dateFmt.format(Date(it.entryDate)) }
                photosByDay.forEach { (date, photos) ->
                    Text(date, style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(bottom = 4.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        photos.forEach { photo ->
                            AsyncImage(
                                model = File(photo.filePath),
                                contentDescription = null,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(6.dp)),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors   = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
        ) {
            Text(
                stringResource(R.string.report_disclaimer),
                modifier = Modifier.padding(12.dp),
                style    = MaterialTheme.typography.bodySmall,
                color    = MaterialTheme.colorScheme.onErrorContainer
            )
        }

        Text(stringResource(R.string.report_share_chooser), style = MaterialTheme.typography.labelMedium)

        Button(
            onClick  = onShareText,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Share, contentDescription = null,
                modifier = Modifier.size(18.dp).padding(end = 4.dp))
            Text(stringResource(R.string.report_share_text_btn))
        }

        OutlinedButton(
            onClick   = onGeneratePdf,
            enabled   = !isPdfGenerating,
            modifier  = Modifier.fillMaxWidth(),
            colors    = ButtonDefaults.outlinedButtonColors()
        ) {
            if (isPdfGenerating) {
                CircularProgressIndicator(
                    modifier  = Modifier.size(18.dp),
                    strokeWidth = 2.dp
                )
                Text(stringResource(R.string.report_generating_pdf))
            } else {
                Text(stringResource(R.string.report_generate_pdf_btn))
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

private fun actualDataDateRange(report: PetReport): Pair<Long, Long> {
    val timestamps = buildList {
        report.mealLogs.forEach      { add(it.date) }
        report.sporadicLogs.forEach  { add(it.registeredAt) }
        report.waterLogs.forEach     { add(it.registeredAt) }
        report.healthEntries.forEach { add(it.registeredAt) }
        report.weightRecords.forEach { add(it.date) }
        report.measurements.forEach  { add(it.measuredAt) }
    }
    val now = System.currentTimeMillis()
    return if (timestamps.isEmpty()) now to now
    else timestamps.min() to timestamps.max()
}

@Composable
private fun EditMedicationLogDialog(
    log: MedicationLogEntity,
    onConfirm: (MedicationLogEntity) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedStatus by remember { mutableStateOf(log.status ?: "TAKEN") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.report_edit_med_log_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(
                    "TAKEN"     to R.string.dose_status_taken,
                    "NOT_TAKEN" to R.string.dose_status_not_taken,
                    "VOMITED"   to R.string.dose_status_vomited
                ).forEach { (value, labelRes) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable { selectedStatus = value }
                    ) {
                        RadioButton(selected = selectedStatus == value, onClick = { selectedStatus = value })
                        Text(stringResource(labelRes), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(top = 4.dp))
                TextButton(
                    onClick = onDelete,
                    colors  = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.report_delete_log_btn)) }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(log.copy(status = selectedStatus)) }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    )
}

@Composable
private fun EditFoodDayDialog(
    state: FoodDayEditState,
    onConfirm: (Double) -> Unit,
    onDismiss: () -> Unit
) {
    var valueText by remember { mutableStateOf(state.totalGrams.toInt().toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.report_edit_food_total_title, state.day)) },
        text = {
            OutlinedTextField(
                value           = valueText,
                onValueChange   = { valueText = WaterUnits.filterLitersInput(it) },
                label           = { Text(stringResource(R.string.report_food_total_label, state.unit)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine      = true,
                modifier        = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = { WaterUnits.parseLitersToMl(valueText)?.let { onConfirm(it) } }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    )
}

@Composable
private fun EditWaterDayDialog(
    state: WaterDayEditState,
    onConfirm: (Double) -> Unit,
    onDismiss: () -> Unit
) {
    var valueText by remember { mutableStateOf(WaterUnits.formatLiters(state.totalMl)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.report_edit_water_total_title, state.day)) },
        text = {
            OutlinedTextField(
                value           = valueText,
                onValueChange   = { if (it.all { c -> c.isDigit() }) valueText = it },
                label           = { Text(stringResource(R.string.report_water_total_label)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine      = true,
                modifier        = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = { valueText.toDoubleOrNull()?.let { onConfirm(it) } }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    )
}

@Composable
private fun EditWeightDialog(
    record: WeightRecordEntity,
    onConfirm: (WeightRecordEntity) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var weightText by remember { mutableStateOf(record.weightKg.toString()) }
    var notes      by remember { mutableStateOf(record.notes ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.report_edit_weight_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value           = weightText,
                    onValueChange   = { weightText = it },
                    label           = { Text(stringResource(R.string.report_weight_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine      = true,
                    modifier        = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value         = notes,
                    onValueChange = { notes = it },
                    label         = { Text(stringResource(R.string.report_weight_notes_label)) },
                    singleLine    = true,
                    modifier      = Modifier.fillMaxWidth()
                )
                HorizontalDivider()
                TextButton(
                    onClick  = onDelete,
                    colors   = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.report_delete_log_btn)) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val kg = weightText.replace(",", ".").toDoubleOrNull() ?: return@Button
                    onConfirm(record.copy(weightKg = kg, notes = notes.ifBlank { null }))
                }
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    )
}

@Composable
private fun SummaryCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors   = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                title,
                style      = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color      = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}

// O DatePicker trabalha em UTC; o relatório, no fuso do aparelho. Estas duas funções convertem só o dia.
private fun localDayToUtc(localMillis: Long): Long {
    val l = java.util.Calendar.getInstance().apply { timeInMillis = localMillis }
    return java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(l.get(java.util.Calendar.YEAR), l.get(java.util.Calendar.MONTH), l.get(java.util.Calendar.DAY_OF_MONTH), 0, 0, 0)
    }.timeInMillis
}

private fun utcDayToLocal(utcMillis: Long): Long {
    val u = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMillis }
    return java.util.Calendar.getInstance().apply {
        clear()
        set(u.get(java.util.Calendar.YEAR), u.get(java.util.Calendar.MONTH), u.get(java.util.Calendar.DAY_OF_MONTH), 12, 0, 0)
    }.timeInMillis
}
