package com.meucuidado.domain

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow

// Gráficos desenhados direto no Canvas. O mesmo desenho vai para o PDF e (como imagem) para a tela do relatório.
sealed interface ChartSpec

// Linhas no tempo (peso, glicemia, pressão...). Cada série tem uma cor; legend é opcional.
data class LineChartSpec(
    val series: List<List<Pair<Long, Double>>>,
    val colors: List<Int>,
    val legend: String? = null
) : ChartSpec

// Barras (água por dia, % de doses tomadas...). labels e values têm o mesmo tamanho.
data class BarChartSpec(
    val labels: List<String>,
    val values: List<Double>,
    val color: Int,
    val maxValue: Double? = null   // ex.: 100 para porcentagem
) : ChartSpec

object ReportCharts {

    const val WIDTH = 515f    // largura útil da página A4 (pontos)
    const val HEIGHT = 130f

    private val dateFmt = SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("pt-BR"))

    fun draw(canvas: Canvas, spec: ChartSpec, x: Float, y: Float, w: Float, h: Float) {
        when (spec) {
            is LineChartSpec -> drawLine(canvas, spec, x, y, w, h)
            is BarChartSpec  -> drawBars(canvas, spec, x, y, w, h)
        }
    }

    // Mesmo desenho do PDF, em imagem, para mostrar na tela
    fun toBitmap(spec: ChartSpec, widthPx: Int): Bitmap {
        val heightPx = (widthPx * HEIGHT / WIDTH).toInt()
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)
        canvas.scale(widthPx / WIDTH, heightPx / HEIGHT)
        draw(canvas, spec, 0f, 0f, WIDTH, HEIGHT)
        return bmp
    }

    // Escala "bonita": passo 1, 2, 5, 10, 20, 50...
    private fun niceStep(x: Double): Double {
        val v = if (x <= 0) 1.0 else x
        val p = 10.0.pow(floor(log10(v)))
        val f = v / p
        val n = when { f <= 1 -> 1.0; f <= 2 -> 2.0; f <= 5 -> 5.0; else -> 10.0 }
        return n * p
    }

    private fun fmt(v: Double, step: Double): String =
        if (step < 1.0) "%.1f".format(Locale.getDefault(), v) else v.toLong().toString()

    private val gridPaint get() = Paint().apply { color = Color.LTGRAY; strokeWidth = 0.5f; style = Paint.Style.STROKE }
    private val labelPaint get() = Paint().apply { color = Color.DKGRAY; textSize = 8f; isAntiAlias = true }

    private class Axis(val lo: Double, val hi: Double, val step: Double)

    private fun axisFor(minV: Double, maxV: Double, zeroBased: Boolean, forcedMax: Double?): Axis {
        val range = max(max(maxV - minV, abs(maxV) * 0.1), 1.0)
        val step = niceStep(range / 3.0)
        var lo = if (zeroBased) 0.0 else floor((minV - range * 0.1) / step) * step
        if (!zeroBased && minV >= 0 && lo < 0) lo = 0.0
        var hi = forcedMax ?: (ceil((maxV + range * 0.05) / step) * step)
        if (hi <= lo) hi = lo + step
        return Axis(lo, hi, if (forcedMax != null) forcedMax / 2.0 else step)
    }

    private fun drawLine(canvas: Canvas, spec: LineChartSpec, x: Float, y: Float, w: Float, h: Float) {
        val all = spec.series.flatten()
        if (all.isEmpty()) return
        val axis = axisFor(all.minOf { it.second }, all.maxOf { it.second }, false, null)
        val left = x + 30f
        val right = x + w - 6f
        val top = y + 8f
        val bottom = y + h - 16f
        val t0 = all.minOf { it.first }
        val t1 = all.maxOf { it.first }
        fun px(t: Long) = if (t1 == t0) (left + right) / 2f else left + (right - left) * (t - t0).toFloat() / (t1 - t0).toFloat()
        fun py(v: Double) = (bottom - (bottom - top) * ((v - axis.lo) / (axis.hi - axis.lo))).toFloat()

        var v = axis.lo
        var guard = 0
        while (v <= axis.hi + 1e-9 && guard++ < 8) {
            val gy = py(v)
            canvas.drawLine(left, gy, right, gy, gridPaint)
            canvas.drawText(fmt(v, axis.step), x, gy + 3f, labelPaint)
            v += axis.step
        }

        spec.series.forEachIndexed { idx, points ->
            val color = spec.colors.getOrElse(idx) { Color.BLACK }
            val line = Paint().apply { this.color = color; strokeWidth = 1.6f; style = Paint.Style.STROKE; isAntiAlias = true }
            val dot = Paint().apply { this.color = color; style = Paint.Style.FILL; isAntiAlias = true }
            val sorted = points.sortedBy { it.first }
            val path = Path()
            sorted.forEachIndexed { i, (t, value) -> if (i == 0) path.moveTo(px(t), py(value)) else path.lineTo(px(t), py(value)) }
            canvas.drawPath(path, line)
            sorted.forEach { (t, value) -> canvas.drawCircle(px(t), py(value), 2.4f, dot) }
        }

        val first = dateFmt.format(Date(t0))
        val last = dateFmt.format(Date(t1))
        canvas.drawText(first, left, y + h - 3f, labelPaint)
        if (last != first) canvas.drawText(last, right - labelPaint.measureText(last), y + h - 3f, labelPaint)
        spec.legend?.let { canvas.drawText(it, right - labelPaint.measureText(it), y + 6f, labelPaint) }
    }

    private fun drawBars(canvas: Canvas, spec: BarChartSpec, x: Float, y: Float, w: Float, h: Float) {
        if (spec.values.isEmpty()) return
        val maxV = spec.maxValue ?: spec.values.max()
        val axis = axisFor(0.0, maxV, true, spec.maxValue)
        val left = x + 30f
        val right = x + w - 6f
        val top = y + 8f
        val bottom = y + h - 16f
        fun py(v: Double) = (bottom - (bottom - top) * (v / axis.hi)).toFloat()

        var v = 0.0
        var guard = 0
        while (v <= axis.hi + 1e-9 && guard++ < 8) {
            val gy = py(v)
            canvas.drawLine(left, gy, right, gy, gridPaint)
            canvas.drawText(fmt(v, axis.step), x, gy + 3f, labelPaint)
            v += axis.step
        }

        val n = spec.values.size
        val slot = (right - left) / n
        val barW = (slot * 0.7f).coerceAtMost(28f)
        val paint = Paint().apply { color = spec.color; style = Paint.Style.FILL }
        spec.values.forEachIndexed { i, value ->
            val cx = left + slot * (i + 0.5f)
            canvas.drawRect(cx - barW / 2, py(value.coerceAtMost(axis.hi)), cx + barW / 2, bottom, paint)
        }

        // Rótulos do eixo X: no máximo ~6, para não se sobrepor
        val every = max(1, ceil(n / 6.0).toInt())
        spec.labels.forEachIndexed { i, label ->
            if (i % every == 0 || i == n - 1) {
                val cx = left + slot * (i + 0.5f)
                canvas.drawText(label, (cx - labelPaint.measureText(label) / 2).coerceIn(left - 10f, right - labelPaint.measureText(label)), y + h - 3f, labelPaint)
            }
        }
    }
}
