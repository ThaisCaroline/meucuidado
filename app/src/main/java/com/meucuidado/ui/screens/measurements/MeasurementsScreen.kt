package com.meucuidado.ui.screens.measurements

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meucuidado.R
import com.meucuidado.data.db.entity.MeasurementEntity
import com.meucuidado.domain.GlucoseContext
import com.meucuidado.domain.MeasurementLimits
import com.meucuidado.domain.MeasurementRanges
import com.meucuidado.domain.MeasurementType
import com.meucuidado.domain.RangeStatus
import com.meucuidado.ui.components.AdBanner
import com.meucuidado.ui.components.ExactAlarmNotice
import com.meucuidado.ui.utils.TimeInputField
import com.meucuidado.ui.utils.adaptiveHorizontalPadding
import com.patrykandpatrick.vico.compose.axis.horizontal.rememberBottomAxis
import com.patrykandpatrick.vico.compose.axis.vertical.rememberStartAxis
import com.patrykandpatrick.vico.compose.chart.Chart
import com.patrykandpatrick.vico.compose.chart.line.lineChart
import com.patrykandpatrick.vico.compose.component.shape.shader.fromBrush
import com.patrykandpatrick.vico.compose.m3.style.m3ChartStyle
import com.patrykandpatrick.vico.compose.style.ProvideChartStyle
import com.patrykandpatrick.vico.core.axis.AxisItemPlacer
import com.patrykandpatrick.vico.core.chart.line.LineChart
import com.patrykandpatrick.vico.core.chart.values.AxisValuesOverrider
import com.patrykandpatrick.vico.core.component.shape.ShapeComponent
import com.patrykandpatrick.vico.core.component.shape.Shapes
import com.patrykandpatrick.vico.core.component.shape.shader.DynamicShaders
import com.patrykandpatrick.vico.core.entry.ChartEntryModelProducer
import com.patrykandpatrick.vico.core.entry.entryOf
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val CHART_MAX_POINTS = 30

private fun dateTimeFormat() = SimpleDateFormat("dd/MM/yy HH:mm", Locale.getDefault())
private fun shortDateFormat() = SimpleDateFormat("dd/MM", Locale.getDefault())
private fun timeFormat() = SimpleDateFormat("HH:mm", Locale.getDefault())

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MeasurementsScreen(
    profileId: Long,
    onNavigateBack: () -> Unit = {},
    embedded: Boolean = false,                 // true = dentro da aba (sem barra de título)
    onOpenHealth: (() -> Unit)? = null,        // atalho para peso, exames e diário
    onOpenChart: ((MeasurementType) -> Unit)? = null,   // abre o gráfico em tela cheia
    viewModel: MeasurementsViewModel = hiltViewModel()
) {
    LaunchedEffect(profileId) { viewModel.load(profileId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showAddDialog by remember { mutableStateOf(false) }
    var showReminderDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<MeasurementEntity?>(null) }

    Scaffold(
        contentWindowInsets = if (embedded) androidx.compose.foundation.layout.WindowInsets(0) else androidx.compose.material3.ScaffoldDefaults.contentWindowInsets,
        topBar = {
            if (!embedded)
            TopAppBar(
                title = { Text(stringResource(R.string.measure_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    IconButton(onClick = { showAddDialog = true }) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = stringResource(R.string.measure_add_cd),
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .padding(horizontal = adaptiveHorizontalPadding())
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(Modifier.height(4.dp))
            // Na aba, o botão de registrar fica sempre à vista (não só no "+" da barra)
            if (embedded) {
                Button(onClick = { showAddDialog = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text(stringResource(R.string.measure_register_btn))
                }
            }

            // Atalho (no topo, bem à vista) para peso, exames e diário. Com ícone, seta e fundo lilás para parecer botão.
            onOpenHealth?.let { open ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable(onClick = open),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.Favorite, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                stringResource(R.string.measure_more_health_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                stringResource(R.string.measure_more_health_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Seletor do tipo de medição
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                MeasurementType.entries.forEach { t ->
                    FilterChip(
                        selected = state.type == t,
                        onClick = { viewModel.selectType(t) },
                        label = { Text(stringResource(t.labelRes), maxLines = 1) }
                    )
                }
            }

            Text(
                stringResource(R.string.measure_disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (state.records.isEmpty()) {
                Text(
                    stringResource(R.string.measure_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                SummaryCard(type = state.type, records = state.records)

                Text(
                    stringResource(R.string.measure_chart_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                // Toque no gráfico: abre em tela cheia (período, toque no ponto mostra valor e data)
                Box(modifier = Modifier.clickable { onOpenChart?.invoke(state.type) }) {
                    MeasurementChart(type = state.type, records = state.records)
                }
                Text(
                    stringResource(R.string.measure_chart_expand_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (state.type == MeasurementType.PRESSURE) {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(
                            "● " + stringResource(R.string.measure_field_systolic),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "● " + stringResource(R.string.measure_field_diastolic),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }

            }

            // Lembretes para medir: logo depois do gráfico (criar e ligar/desligar horários)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.measure_reminders_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(onClick = { showReminderDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text(stringResource(R.string.measure_reminder_add), maxLines = 1)
                }
            }
            if (state.reminders.any { it.enabled }) ExactAlarmNotice()
            if (state.reminders.isEmpty()) {
                Text(
                    stringResource(R.string.measure_reminder_none),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                state.reminders.forEach { reminder ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                reminder.timeOfDay,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = reminder.enabled,
                                onCheckedChange = { viewModel.setReminderEnabled(reminder, it) }
                            )
                            IconButton(onClick = { viewModel.deleteReminder(reminder.id) }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = stringResource(R.string.measure_reminder_remove_cd),
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }


            if (state.records.isNotEmpty()) {
                HorizontalDivider()

                Text(
                    stringResource(R.string.measure_records_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                RecordsSection(
                    type = state.type,
                    records = state.records,
                    onDelete = { viewModel.deleteMeasurement(it) },
                    onEdit = { editing = it }
                )
            }

            // Aviso: o app mostra só os últimos 12 meses; o resto continua guardado e vai nos relatórios
            if (state.hasOlder) {
                Text(
                    stringResource(R.string.history_limit_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AdBanner()
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showAddDialog) {
        AddMeasurementDialog(
            type = state.type,
            onConfirm = { value, value2, pulse, ctx, notes, measuredAt ->
                val saved = viewModel.saveMeasurement(state.type, value, value2, pulse, ctx, notes, measuredAt)
                if (saved) showAddDialog = false
            },
            onDismiss = { showAddDialog = false }
        )
    }

    editing?.let { record ->
        AddMeasurementDialog(
            type = MeasurementType.fromCode(record.type),
            initial = record,
            onConfirm = { value, value2, pulse, ctx, notes, measuredAt ->
                val saved = viewModel.saveMeasurement(
                    MeasurementType.fromCode(record.type), value, value2, pulse, ctx, notes, measuredAt, record
                )
                if (saved) editing = null
            },
            onDismiss = { editing = null }
        )
    }

    if (showReminderDialog) {
        AddReminderDialog(
            type = state.type,
            onConfirm = { time -> if (viewModel.addReminder(time)) showReminderDialog = false },
            onDismiss = { showReminderDialog = false }
        )
    }
}

// ── Cores e textos de situação (cor nunca é o único sinal: sempre há o texto) ──────────────

@Composable
private fun statusColor(status: RangeStatus): Color = when (status) {
    RangeStatus.LOW      -> Color(0xFF1565C0)
    RangeStatus.NORMAL   -> Color(0xFF2E7D32)
    RangeStatus.ELEVATED -> Color(0xFF9A5B00)
    RangeStatus.HIGH     -> Color(0xFFB3261E)
}

private fun statusOf(record: MeasurementEntity): RangeStatus = when (MeasurementType.fromCode(record.type)) {
    MeasurementType.GLUCOSE    -> MeasurementRanges.glucose(record.value, GlucoseContext.fromCode(record.context))
    MeasurementType.PRESSURE   -> MeasurementRanges.pressure(record.value, record.value2 ?: 0)
    MeasurementType.HEART_RATE -> MeasurementRanges.heartRate(record.value)
}

@Composable
private fun unitOf(type: MeasurementType): String = stringResource(
    when (type) {
        MeasurementType.GLUCOSE    -> R.string.measure_unit_glucose
        MeasurementType.PRESSURE   -> R.string.measure_unit_pressure
        MeasurementType.HEART_RATE -> R.string.measure_unit_bpm
    }
)

@Composable
private fun valueText(record: MeasurementEntity): String {
    val type = MeasurementType.fromCode(record.type)
    return when (type) {
        MeasurementType.PRESSURE -> "${record.value}/${record.value2 ?: "-"} ${unitOf(type)}"
        else -> "${record.value} ${unitOf(type)}"
    }
}

@Composable
private fun StatusLabel(status: RangeStatus) {
    Text(
        stringResource(status.labelRes),
        style = MaterialTheme.typography.labelMedium,
        color = statusColor(status),
        fontWeight = FontWeight.SemiBold
    )
}

// ── Resumo: última medição e médias ───────────────────────────────────────────────────────

@Composable
private fun SummaryCard(type: MeasurementType, records: List<MeasurementEntity>) {
    val last = records.last()
    val now = System.currentTimeMillis()
    val day = 24L * 60 * 60 * 1000
    val avg7 = averageText(type, records.filter { it.measuredAt >= now - 7 * day })
    val avg30 = averageText(type, records.filter { it.measuredAt >= now - 30 * day })

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.measure_latest), style = MaterialTheme.typography.titleSmall)
            Text(
                valueText(last),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary
            )
            StatusLabel(statusOf(last))
            Text(
                dateTimeFormat().format(Date(last.measuredAt)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.measure_avg_7, avg7),
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                stringResource(R.string.measure_avg_30, avg30),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun averageText(type: MeasurementType, list: List<MeasurementEntity>): String {
    if (list.isEmpty()) return "—"
    val unit = unitOf(type)
    return when (type) {
        MeasurementType.PRESSURE ->
            "${list.map { it.value }.average().toInt()}/${list.map { it.value2 ?: 0 }.average().toInt()} $unit"
        else -> "${list.map { it.value }.average().toInt()} $unit"
    }
}

// ── Gráfico ───────────────────────────────────────────────────────────────────────────────

@Composable
private fun MeasurementChart(type: MeasurementType, records: List<MeasurementEntity>) {
    val points = remember(records) { records.takeLast(CHART_MAX_POINTS) }
    val producer = remember { ChartEntryModelProducer() }

    LaunchedEffect(points, type) {
        val first = points.mapIndexed { i, r -> entryOf(i.toFloat(), r.value.toFloat()) }
        if (type == MeasurementType.PRESSURE) {
            val second = points.mapIndexed { i, r -> entryOf(i.toFloat(), (r.value2 ?: 0).toFloat()) }
            producer.setEntries(first, second)
        } else {
            producer.setEntries(first)
        }
    }

    // Todos os pontos no mesmo dia: o eixo mostra a hora em vez da data repetida
    val sameDay = remember(points) { points.map { shortDateFormat().format(Date(it.measuredAt)) }.distinct().size <= 1 }

    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.tertiary
    val lines = remember(primary, secondary, type) {
        fun spec(c: Color) = LineChart.LineSpec(
            lineColor = c.toArgb(),
            lineThicknessDp = 2.5f,
            lineBackgroundShader = DynamicShaders.fromBrush(
                Brush.verticalGradient(listOf(c.copy(alpha = 0.22f), Color.Transparent))
            ),
            point = ShapeComponent(shape = Shapes.pillShape, color = c.toArgb()),
            pointSizeDp = 7f
        )
        if (type == MeasurementType.PRESSURE) listOf(spec(primary), spec(secondary)) else listOf(spec(primary))
    }

    // Eixo Y ajustado aos dados, com folga e 4 intervalos de passo inteiro
    val allValues = remember(points) { points.flatMap { listOfNotNull(it.value, it.value2) } }
    val yMin = remember(allValues) { (((allValues.minOrNull() ?: 0) - 10) / 10 * 10).coerceAtLeast(0) }
    val yMax = remember(allValues, yMin) {
        val top = (allValues.maxOrNull() ?: 0) + 10
        yMin + kotlin.math.ceil((top - yMin) / 40.0).toInt().coerceAtLeast(1) * 40
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        ProvideChartStyle(m3ChartStyle()) {
            Chart(
                chart = lineChart(
                    lines = lines,
                    axisValuesOverrider = AxisValuesOverrider.fixed(minY = yMin.toFloat(), maxY = yMax.toFloat())
                ),
                chartModelProducer = producer,
                startAxis = rememberStartAxis(
                    valueFormatter = { value, _ -> value.toInt().toString() },
                    itemPlacer = AxisItemPlacer.Vertical.default(maxItemCount = 5)
                ),
                bottomAxis = rememberBottomAxis(
                    valueFormatter = { value, _ ->
                        val idx = value.toInt()
                        if (idx in points.indices) {
                            val d = Date(points[idx].measuredAt)
                            if (sameDay) timeFormat().format(d) else shortDateFormat().format(d)
                        } else ""
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .padding(horizontal = 12.dp, vertical = 16.dp)
            )
        }
    }
}

// ── Linha de registro ─────────────────────────────────────────────────────────────────────

@Composable
private fun MeasurementRow(record: MeasurementEntity, onDelete: () -> Unit, onEdit: () -> Unit) {
    val status = statusOf(record)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(valueText(record), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                StatusLabel(status)
                val extra = buildList {
                    record.pulse?.let { add("$it ${stringResource(R.string.measure_unit_bpm)}") }
                    if (MeasurementType.fromCode(record.type) == MeasurementType.GLUCOSE) {
                        add(stringResource(GlucoseContext.fromCode(record.context).labelRes))
                    }
                }
                Text(
                    (listOf(dateTimeFormat().format(Date(record.measuredAt))) + extra).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!record.notes.isNullOrBlank()) {
                    Text(
                        record.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onEdit) {
                Icon(
                    Icons.Default.Edit,
                    contentDescription = stringResource(R.string.measure_edit_cd),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = stringResource(R.string.measure_delete_cd),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

// ── Diálogo de nova medição ───────────────────────────────────────────────────────────────

// Só dígitos, no máximo 3 (todo valor aqui cabe em 3 dígitos)
private fun digitsOnly(raw: String): String =
    raw.filter { it.isDigit() }.take(MeasurementLimits.MAX_DIGITS)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AddMeasurementDialog(
    type: MeasurementType,
    onConfirm: (Int?, Int?, Int?, GlucoseContext, String, Long) -> Unit,
    onDismiss: () -> Unit,
    initial: MeasurementEntity? = null,
    initialContext: GlucoseContext = GlucoseContext.FASTING
) {
    var value by remember { mutableStateOf(initial?.value?.toString() ?: "") }
    var value2 by remember { mutableStateOf(initial?.value2?.toString() ?: "") }
    var pulse by remember { mutableStateOf(initial?.pulse?.toString() ?: "") }
    var ctx by remember { mutableStateOf(initial?.context?.let { GlucoseContext.fromCode(it) } ?: initialContext) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var submitted by remember { mutableStateOf(false) }
    val startAt = remember { initial?.measuredAt ?: System.currentTimeMillis() }
    var day by remember { mutableStateOf(utcDayOf(startAt)) }
    var time by remember { mutableStateOf(timeOf(startAt)) }
    val picked = combineDayAndTime(day, time)
    val timeError = when {
        !submitted -> null
        picked == null -> stringResource(R.string.measure_reminder_time_error)
        picked > System.currentTimeMillis() + 60_000L -> stringResource(R.string.measure_error_future)
        else -> null
    }

    val (min1, max1) = when (type) {
        MeasurementType.GLUCOSE    -> MeasurementLimits.GLUCOSE_MIN to MeasurementLimits.GLUCOSE_MAX
        MeasurementType.PRESSURE   -> MeasurementLimits.SYSTOLIC_MIN to MeasurementLimits.SYSTOLIC_MAX
        MeasurementType.HEART_RATE -> MeasurementLimits.HEART_MIN to MeasurementLimits.HEART_MAX
    }
    val v1 = value.toIntOrNull()
    val v2 = value2.toIntOrNull()
    val vp = pulse.toIntOrNull()

    val error1 = submitted && (v1 == null || v1 !in min1..max1)
    val error2 = submitted && type == MeasurementType.PRESSURE &&
        (v2 == null || v2 !in MeasurementLimits.DIASTOLIC_MIN..MeasurementLimits.DIASTOLIC_MAX)
    val errorOrder = submitted && type == MeasurementType.PRESSURE && v1 != null && v2 != null && v2 >= v1
    val errorPulse = submitted && type == MeasurementType.PRESSURE && pulse.isNotEmpty() &&
        (vp == null || vp !in MeasurementLimits.HEART_MIN..MeasurementLimits.HEART_MAX)

    val rangeError1 = stringResource(R.string.measure_error_range, min1, max1)
    val rangeError2 = stringResource(
        R.string.measure_error_range, MeasurementLimits.DIASTOLIC_MIN, MeasurementLimits.DIASTOLIC_MAX
    )
    val rangeErrorPulse = stringResource(
        R.string.measure_error_range, MeasurementLimits.HEART_MIN, MeasurementLimits.HEART_MAX
    )
    val orderError = stringResource(R.string.measure_error_diastolic)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            val titleRes = if (initial == null) R.string.measure_dialog_title else R.string.measure_edit_title
            Text(stringResource(titleRes, stringResource(type.labelRes)))
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = digitsOnly(it) },
                    label = {
                        Text(
                            stringResource(
                                when (type) {
                                    MeasurementType.GLUCOSE    -> R.string.measure_field_glucose
                                    MeasurementType.PRESSURE   -> R.string.measure_field_systolic
                                    MeasurementType.HEART_RATE -> R.string.measure_field_bpm
                                }
                            )
                        )
                    },
                    suffix = { Text(unitOf(type)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    isError = error1,
                    supportingText = { if (error1) Text(rangeError1) },
                    modifier = Modifier.fillMaxWidth()
                )

                if (type == MeasurementType.PRESSURE) {
                    OutlinedTextField(
                        value = value2,
                        onValueChange = { value2 = digitsOnly(it) },
                        label = { Text(stringResource(R.string.measure_field_diastolic)) },
                        suffix = { Text(unitOf(type)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        isError = error2 || errorOrder,
                        supportingText = {
                            if (error2) Text(rangeError2) else if (errorOrder) Text(orderError)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = pulse,
                        onValueChange = { pulse = digitsOnly(it) },
                        label = { Text(stringResource(R.string.measure_field_pulse)) },
                        suffix = { Text(stringResource(R.string.measure_unit_bpm)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        isError = errorPulse,
                        supportingText = { if (errorPulse) Text(rangeErrorPulse) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (type == MeasurementType.GLUCOSE) {
                    Text(stringResource(R.string.measure_field_context), style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        GlucoseContext.entries.forEach { c ->
                            FilterChip(
                                selected = ctx == c,
                                onClick = { ctx = c },
                                label = { Text(stringResource(c.labelRes)) }
                            )
                        }
                    }
                }

                MeasurementWhenField(
                    utcDay = day, onDayChange = { day = it },
                    time = time, onTimeChange = { time = it },
                    error = timeError
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(MeasurementLimits.NOTES_MAX) },
                    label = { Text(stringResource(R.string.measure_field_notes)) },
                    singleLine = true,
                    supportingText = { Text("${notes.length}/${MeasurementLimits.NOTES_MAX}") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                submitted = true
                val invalid = error1 || v1 == null || v1 !in min1..max1 ||
                    (type == MeasurementType.PRESSURE &&
                        (v2 == null || v2 !in MeasurementLimits.DIASTOLIC_MIN..MeasurementLimits.DIASTOLIC_MAX ||
                            v2 >= v1 ||
                            (pulse.isNotEmpty() && (vp == null || vp !in MeasurementLimits.HEART_MIN..MeasurementLimits.HEART_MAX))))
                if (!invalid && picked != null && picked <= System.currentTimeMillis() + 60_000L) {
                    onConfirm(v1, v2, vp, ctx, notes, picked)
                }
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

// ── Diálogo de novo lembrete ──────────────────────────────────────────────────────────────

@Composable
private fun AddReminderDialog(
    type: MeasurementType,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var time by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    val valid = Regex("""^([01]?\d|2[0-3]):[0-5]\d$""")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.measure_reminder_dialog_title, stringResource(type.labelRes))) },
        text = {
            TimeInputField(
                value = time,
                onValueChange = { time = it; error = false },
                label = stringResource(R.string.measure_reminder_time_label),
                modifier = Modifier.fillMaxWidth(),
                supportingText = { if (error) Text(stringResource(R.string.measure_reminder_time_error)) }
            )
        },
        confirmButton = {
            Button(onClick = {
                if (valid.matches(time.trim())) onConfirm(time.trim()) else error = true
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

// ── Lista de registros: últimos 15 dias abertos; meses anteriores recolhidos ──────────────

private const val RECENT_DAYS = 3

@Composable
private fun RecordsSection(
    type: MeasurementType,
    records: List<MeasurementEntity>,   // cronológico (mais antiga primeiro)
    onDelete: (Long) -> Unit,
    onEdit: (MeasurementEntity) -> Unit
) {
    val cutoff = remember(records) {
        java.util.Calendar.getInstance().apply {
            add(java.util.Calendar.DAY_OF_YEAR, -(RECENT_DAYS - 1))
            set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val recent = remember(records, cutoff) { records.filter { it.measuredAt >= cutoff }.asReversed() }
    val olderByMonth = remember(records, cutoff) {
        val keyFmt = SimpleDateFormat("yyyy-MM", Locale.US)
        records.filter { it.measuredAt < cutoff }
            .groupBy { keyFmt.format(Date(it.measuredAt)) }
            .toSortedMap(compareByDescending { it })
    }
    // Meses abertos pela pessoa (chave inclui o tipo para não misturar glicemia com pressão)
    var openMonths by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(setOf<String>()) }
    val monthLabelFmt = remember { SimpleDateFormat("LLLL yyyy", Locale.getDefault()) }

    Text(
        stringResource(R.string.measure_last_days, RECENT_DAYS),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    if (recent.isEmpty()) {
        Text(
            stringResource(R.string.measure_none_recent, RECENT_DAYS),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    recent.forEach { record -> MeasurementRow(record = record, onDelete = { onDelete(record.id) }, onEdit = { onEdit(record) }) }

    olderByMonth.forEach { (monthKey, list) ->
        val id = "${type.code}:$monthKey"
        val open = id in openMonths
        val label = monthLabelFmt.format(Date(list.first().measuredAt)).replaceFirstChar { it.uppercase() }
        Card(
            modifier = Modifier.fillMaxWidth().clickable { openMonths = if (open) openMonths - id else openMonths + id },
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f))
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.measure_month_count, label, list.size),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    if (open) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = stringResource(if (open) R.string.measure_month_close_cd else R.string.measure_month_open_cd)
                )
            }
        }
        if (open) list.asReversed().forEach { record -> MeasurementRow(record = record, onDelete = { onDelete(record.id) }, onEdit = { onEdit(record) }) }
    }
}
