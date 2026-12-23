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
import com.meucuidado.domain.ProfileReport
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

private data class WaterDayEditState(
    val day: String,
    val totalMl: Double,
    val logs: List<WaterLogEntity>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportScreen(
    profileId: Long,
    area: ReportArea,
    onNavigateBack: () -> Unit,
    viewModel: ReportViewModel = hiltViewModel()
) {
    LaunchedEffect(profileId, area) {
        viewModel.setArea(area)
        viewModel.load(profileId)
    }

    val state      by viewModel.state.collectAsStateWithLifecycle()
    val isPremium  by viewModel.isPremium.collectAsStateWithLifecycle()
    val context    = LocalContext.current
    val snackbarHost = remember { SnackbarHostState() }
    val interstitialAd = remember { InterstitialAdManager(context) }
    LaunchedEffect(profileId) {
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
    report: ProfileReport,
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
    onUpdateWaterDailyTotal: (List<WaterLogEntity>, Double) -> Unit,
    onUpdateWeightRecord: (WeightRecordEntity) -> Unit,
    onDeleteWeightRecord: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val dateFmt  = remember { SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("pt-BR")) }
    val timeFmt  = remember { SimpleDateFormat("dd/MM HH:mm", Locale.forLanguageTag("pt-BR")) }

    var editingMedLog       by remember { mutableStateOf<MedicationLogEntity?>(null) }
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
                    stringResource(R.string.report_header, report.profile.name),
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
                        stringResource(R.string.reportscreen_date_range, dateFmtLocal.format(Date(med.startDate)), dateFmtLocal.format(Date(com.meucuidado.domain.lastTreatmentMoment(med.endDate))))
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
                    val count = com.meucuidado.domain.Adherence.total(
                        com.meucuidado.domain.Adherence.byDay(
                            med, report.medicationLogs, report.periodStart,
                            minOf(System.currentTimeMillis(), report.periodEnd)
                        )
                    )
                    if (count.due > 0) {
                        Text(
                            "  " + stringResource(R.string.report_med_adherence, count.taken, count.due, count.taken * 100 / count.due),
                            style = MaterialTheme.typography.bodySmall
                        )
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
            val mealsById = report.meals.associateBy { it.id }
            // Plano: nome/orientação, restrições e o que comer em cada horário
            SummaryCard(title = stringResource(R.string.report_section_feeding)) {
                if (report.mealPlans.isEmpty()) {
                    Text(stringResource(R.string.report_no_plan), style = MaterialTheme.typography.bodySmall)
                } else {
                    report.mealPlans.forEach { plan ->
                        Text(
                            "• " + (plan.foodDetails?.takeIf { it.isNotBlank() } ?: stringResource(R.string.feeding_plan_default_title)),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (!plan.restrictions.isNullOrBlank()) {
                            Text(stringResource(R.string.report_restrictions, plan.restrictions!!), style = MaterialTheme.typography.bodySmall)
                        }
                        report.meals.filter { it.mealPlanId == plan.id }.sortedBy { it.timeOfDay }.forEach { meal ->
                            Text(
                                "  ${meal.timeOfDay}" + (meal.description?.takeIf { it.isNotBlank() }?.let { " — $it" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            val glucoseRows = com.meucuidado.domain.MealGlucose.rows(report.meals, report.mealLogs, report.measurements)
            if (glucoseRows.isNotEmpty()) {
                val ctx = androidx.compose.ui.platform.LocalContext.current
                SummaryCard(title = stringResource(R.string.report_meal_glucose)) {
                    glucoseRows.takeLast(30).forEach { r ->
                        val before = r.before?.let { com.meucuidado.domain.MeasurementFormat.valueText(ctx, it) } ?: "—"
                        val after = r.after?.let { com.meucuidado.domain.MeasurementFormat.valueText(ctx, it) } ?: "—"
                        Text(
                            stringResource(R.string.report_meal_glucose_line, dateFmt.format(Date(r.mealAt)), r.meal.timeOfDay, before, after),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            // Período: resumo + (até 14 dias) uma linha por dia + extras
            SummaryCard(title = stringResource(R.string.report_section_feeding_period)) {
                if (report.mealLogs.isEmpty() && report.sporadicLogs.isEmpty()) {
                    Text(stringResource(R.string.report_no_meals), style = MaterialTheme.typography.bodySmall)
                } else {
                    if (report.mealLogs.isNotEmpty()) {
                        val days = report.mealLogs.map { dateFmt.format(Date(it.date)) }.distinct().size
                        val ate = report.mealLogs.count { it.eatenPercentage >= 100 }
                        val some = report.mealLogs.count { it.eatenPercentage in 1..99 }
                        val skipped = report.mealLogs.count { it.eatenPercentage == 0 }
                        Text(
                            stringResource(R.string.report_meals_summary, report.mealLogs.size, days, ate, some, skipped),
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (days > 14) {
                            Text(stringResource(R.string.report_detail_omitted), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            report.mealLogs.sortedBy { it.date }.groupBy { dateFmt.format(Date(it.date)) }.forEach { (day, logs) ->
                                val marks = logs.sortedBy { mealsById[it.mealId]?.timeOfDay }.joinToString(" · ") { log ->
                                    val mark = when { log.eatenPercentage >= 100 -> "✓"; log.eatenPercentage > 0 -> "~"; else -> "✗" }
                                    "${mealsById[log.mealId]?.timeOfDay ?: "?"} $mark"
                                }
                                Text("$day: $marks", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    if (report.sporadicLogs.isNotEmpty()) {
                        Text(
                            stringResource(R.string.report_extras),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                        report.sporadicLogs.sortedByDescending { it.registeredAt }.take(30).forEach { s ->
                            Text(
                                "${dateFmt.format(Date(s.registeredAt))} — ${s.description?.takeIf { d -> d.isNotBlank() } ?: stringResource(R.string.today_snack_default)}",
                                style = MaterialTheme.typography.bodySmall
                            )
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

private fun actualDataDateRange(report: ProfileReport): Pair<Long, Long> {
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
                onValueChange   = { valueText = WaterUnits.filterLitersInput(it) },
                label           = { Text(stringResource(R.string.report_water_total_label)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine      = true,
                modifier        = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            // O campo é em litros; o banco guarda ml
            Button(
                enabled = WaterUnits.parseLitersToMl(valueText) != null,
                onClick = { WaterUnits.parseLitersToMl(valueText)?.let { onConfirm(it) } }
            ) { Text(stringResource(R.string.action_save)) }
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
    var error      by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.report_edit_weight_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value           = weightText,
                    onValueChange   = { raw ->
                        val sb = StringBuilder()
                        var hasSep = false
                        for (c in raw) {
                            when {
                                c.isDigit() -> sb.append(c)
                                (c == '.' || c == ',') && !hasSep -> { sb.append('.'); hasSep = true }
                            }
                        }
                        weightText = sb.toString().take(6)
                        error = false
                    },
                    isError         = error,
                    supportingText  = { if (error) Text(stringResource(R.string.weight_dialog_error)) },
                    label           = { Text(stringResource(R.string.report_weight_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine      = true,
                    modifier        = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value         = notes,
                    onValueChange = { notes = it.take(200) },
                    supportingText = { Text("${notes.length}/200") },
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
                    val kg = weightText.toDoubleOrNull()
                    // Mesmos limites do cadastro de peso
                    if (kg == null || kg < 0.1 || kg > 200) { error = true; return@Button }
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
