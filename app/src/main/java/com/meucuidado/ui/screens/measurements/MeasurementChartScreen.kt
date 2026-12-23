package com.meucuidado.ui.screens.measurements

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.LaunchedEffect
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.meucuidado.R
import com.meucuidado.domain.MeasurementAverages
import com.meucuidado.data.db.entity.MeasurementEntity
import com.meucuidado.domain.MeasurementFormat
import com.meucuidado.domain.MeasurementType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow

// Períodos do gráfico ampliado
private enum class ChartPeriod(val days: Int?, val labelRes: Int) {
    D7(7, R.string.report_period_7d),
    D30(30, R.string.report_period_30d),
    D90(90, R.string.report_period_90d),
    Y1(365, R.string.report_period_1y)
}

// Tela do gráfico ampliado: botões de período e, tocando (ou arrastando) sobre o gráfico, mostra a medição mais próxima.
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MeasurementChartScreen(
    profileId: Long,
    typeCode: String,
    onNavigateBack: () -> Unit,
    viewModel: MeasurementsViewModel = hiltViewModel()
) {
    val type = MeasurementType.fromCode(typeCode)
    LaunchedEffect(profileId, typeCode) {
        viewModel.load(profileId)
        viewModel.selectType(type)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val records = if (state.type == type) state.records else emptyList()

    val context = LocalContext.current
    var period by rememberSaveable { mutableStateOf(ChartPeriod.D30) }
    val (step, shown) = remember(records, period) {
        val cutoff = period.days?.let { System.currentTimeMillis() - it * 86_400_000L }
        MeasurementAverages.forChart(records.filter { cutoff == null || it.measuredAt >= cutoff })
    }
    var selected by remember(shown) { mutableStateOf<Int?>(null) }
    val dateTimeFmt = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }
    val dateFmt = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }
    val unit = MeasurementFormat.unit(context, type)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("${stringResource(type.labelRes)} ($unit)") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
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
            modifier = Modifier.padding(innerPadding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ChartPeriod.entries.forEach { p ->
                    FilterChip(
                        selected = period == p,
                        onClick = { period = p },
                        label = { Text(stringResource(p.labelRes)) }
                    )
                }
            }

            // Medição escolhida (ou a última, enquanto nada foi tocado)
            val shownPoint = selected?.let { shown.getOrNull(it) } ?: shown.lastOrNull()
            Text(
                shownPoint?.let {
                    val average = MeasurementAverages.labelRes(step)
                    if (average == null) {
                        "${dateTimeFmt.format(Date(it.measuredAt))} · ${MeasurementFormat.valueText(context, it)} · " +
                            context.getString(MeasurementFormat.statusOf(it).labelRes)
                    } else {
                        // Média não recebe faixa: mistura momentos diferentes
                        "${context.getString(average)} · ${dateFmt.format(Date(it.measuredAt))} · " +
                            MeasurementFormat.valueText(context, it)
                    }
                } ?: stringResource(R.string.measure_chart_no_data),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )

            if (shown.isNotEmpty()) {
                InteractiveChart(
                    type = type,
                    points = shown,
                    selected = selected,
                    onSelect = { selected = it },
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
            } else {
                Column(modifier = Modifier.weight(1f)) {}
            }

            if (type == MeasurementType.PRESSURE) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("● " + stringResource(R.string.measure_field_systolic), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Text("● " + stringResource(R.string.measure_field_diastolic), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                }
            }
            Text(
                stringResource(R.string.measure_chart_touch_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun niceStep(x: Double): Double {
    val v = if (x <= 0) 1.0 else x
    val p = 10.0.pow(floor(log10(v)))
    val f = v / p
    return (when { f <= 1 -> 1.0; f <= 2 -> 2.0; f <= 5 -> 5.0; else -> 10.0 }) * p
}

@Composable
private fun InteractiveChart(
    type: MeasurementType,
    points: List<MeasurementEntity>,
    selected: Int?,
    onSelect: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val dayFmt = remember { SimpleDateFormat("dd/MM", Locale.getDefault()) }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    val series = remember(points, type) {
        buildList {
            add(points.map { it.value.toDouble() })
            if (type == MeasurementType.PRESSURE) add(points.map { (it.value2 ?: 0).toDouble() })
        }
    }
    val allValues = series.flatten()
    val minV = allValues.min()
    val maxV = allValues.max()
    val range = max(max(maxV - minV, abs(maxV) * 0.1), 1.0)
    val step = niceStep(range / 4.0)
    var lo = floor((minV - range * 0.1) / step) * step
    if (minV >= 0 && lo < 0) lo = 0.0
    val hi = ceil((maxV + range * 0.1) / step) * step

    val t0 = points.first().measuredAt
    val t1 = points.last().measuredAt

    // Geometria compartilhada entre o desenho e o toque
    fun xOf(t: Long, w: Float, density: Float): Float {
        val l = 44f * density
        val r = w - 14f * density
        return if (t1 == t0) (l + r) / 2f else l + (r - l) * (t - t0).toFloat() / (t1 - t0).toFloat()
    }
    fun nearest(x: Float, w: Float, density: Float): Int =
        points.indices.minByOrNull { abs(xOf(points[it].measuredAt, w, density) - x) } ?: 0

    Canvas(
        modifier = modifier
            .pointerInput(points) {
                detectTapGestures(onPress = { o -> onSelect(nearest(o.x, size.width.toFloat(), density)) })
            }
            .pointerInput(points) {
                detectHorizontalDragGestures { change, _ -> onSelect(nearest(change.position.x, size.width.toFloat(), density)) }
            }
    ) {
        val d = density
        val w = size.width
        val l = 44f * d
        val r = w - 14f * d
        val top = 12f * d
        val bottom = size.height - 28f * d
        fun yOf(v: Double): Float = (bottom - (bottom - top) * ((v - lo) / (hi - lo))).toFloat()

        val label = android.graphics.Paint().apply {
            color = labelColor.toArgb()
            textSize = 12f * d
            isAntiAlias = true
        }

        // Linhas de grade e valores
        var v = lo
        var guard = 0
        while (v <= hi + 1e-9 && guard++ < 12) {
            val y = yOf(v)
            drawLine(gridColor, Offset(l, y), Offset(r, y), strokeWidth = 1f)
            drawContext.canvas.nativeCanvas.drawText(
                if (step < 1.0) "%.1f".format(Locale.getDefault(), v) else v.toLong().toString(),
                2f * d, y + 4f * d, label
            )
            v += step
        }

        // Datas no eixo X (até 6, espaçadas)
        val spanDays = (t1 - t0) / 86_400_000.0
        val ticks = if (t1 == t0) 1 else 6
        for (i in 0 until ticks) {
            val t = if (ticks == 1) t0 else t0 + (t1 - t0) * i / (ticks - 1)
            val text = if (spanDays < 2) timeFmt.format(Date(t)) else dayFmt.format(Date(t))
            val tw = label.measureText(text)
            val x = (xOf(t, w, d) - tw / 2).coerceIn(0f, w - tw)
            drawContext.canvas.nativeCanvas.drawText(text, x, size.height - 6f * d, label)
        }

        // Linhas e pontos
        series.forEachIndexed { idx, values ->
            val color = if (idx == 0) primary else secondary
            val path = Path()
            values.forEachIndexed { i, value ->
                val x = xOf(points[i].measuredAt, w, d)
                if (i == 0) path.moveTo(x, yOf(value)) else path.lineTo(x, yOf(value))
            }
            drawPath(path, color, style = Stroke(width = 2.5f * d))
            val dotR = if (points.size > 60) 2f * d else 3.5f * d
            values.forEachIndexed { i, value ->
                drawCircle(color, dotR, Offset(xOf(points[i].measuredAt, w, d), yOf(value)))
            }
        }

        // Ponto escolhido: linha vertical e círculos maiores
        selected?.let { s ->
            val x = xOf(points[s].measuredAt, w, d)
            drawLine(labelColor, Offset(x, top), Offset(x, bottom), strokeWidth = 1.5f * d)
            series.forEachIndexed { idx, values ->
                val color = if (idx == 0) primary else secondary
                drawCircle(Color.White, 7f * d, Offset(x, yOf(values[s])))
                drawCircle(color, 5f * d, Offset(x, yOf(values[s])))
            }
        }
    }
}

