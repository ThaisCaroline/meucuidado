package com.meucuidado.domain

import android.content.Context
import com.meucuidado.R
import com.meucuidado.data.db.entity.HealthPhotoEntity
import com.meucuidado.data.db.entity.MedicationLogEntity
import com.meucuidado.data.db.entity.VaccineEntity
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.meucuidado.data.db.entity.HealthEntryEntity
import com.meucuidado.data.db.entity.MealEntity
import com.meucuidado.domain.lastTreatmentMoment
import com.meucuidado.data.db.entity.MealLogEntity
import com.meucuidado.data.db.entity.MealPlanEntity
import com.meucuidado.data.db.entity.MeasurementEntity
import com.meucuidado.data.db.entity.MedicationEntity
import com.meucuidado.data.db.entity.ProfileEntity
import com.meucuidado.data.db.entity.SporadicMealLogEntity
import com.meucuidado.data.db.entity.WaterLogEntity
import com.meucuidado.data.db.entity.WeightRecordEntity
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// Reúne todos os dados necessários para gerar o relatório do perfil.
// É preenchida pelo ReportRepository com consultas a todos os outros repositórios.
data class ProfileReport(
    val profile: ProfileEntity,
    val periodStart: Long,
    val periodEnd: Long,
    val activeMedications: List<MedicationEntity>,
    val medicationLogs: List<MedicationLogEntity>,
    val mealPlans: List<MealPlanEntity>,
    val meals: List<MealEntity>,
    val mealLogs: List<MealLogEntity>,
    val sporadicLogs: List<SporadicMealLogEntity>,
    val waterLogs: List<WaterLogEntity>,
    val healthEntries: List<HealthEntryEntity>,
    val weightRecords: List<WeightRecordEntity>,
    val photos: List<HealthPhotoEntity>,
    val lastVaccineDoses: List<VaccineEntity> = emptyList(),
    val measurements: List<MeasurementEntity> = emptyList()
)

// Gera relatórios em texto (WhatsApp/e-mail) e PDF (impressão/arquivo).
// object = singleton — não precisa de instância, chama ReportGenerator.generateText(...)
object ReportGenerator {

    private val dateFmt  = SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("pt-BR"))

    // ─── Documento do relatório (um por área) ─────────────────────────────────
    // O documento é montado uma vez e serve para o texto (WhatsApp), o PDF e os gráficos da tela.

    sealed interface Block {
        data class Heading(val text: String) : Block                         // título de seção
        data class Sub(val text: String) : Block                             // subtítulo (ex.: nome do remédio)
        data class Line(val text: String, val indent: Int = 0, val small: Boolean = false) : Block
        data class Chart(val title: String, val spec: ChartSpec) : Block
        // Tabela: headers, linhas e larguras relativas das colunas
        data class Table(val headers: List<String>, val rows: List<List<String>>, val widths: List<Float>) : Block
    }

    data class ReportDoc(val personName: String, val areaLabel: String, val period: String, val blocks: List<Block>)

    // Limites para o relatório não virar "textão": acima disso entra só o resumo e o gráfico
    private const val DETAIL_MAX_DAYS = 14
    private const val DETAIL_MAX_LOGS = 40
    private const val LIST_MAX = 30

    private val dateFmtShortYear = SimpleDateFormat("dd/MM/yy", Locale.forLanguageTag("pt-BR"))
    private val timeFmt24 = SimpleDateFormat("HH:mm", Locale.forLanguageTag("pt-BR"))
    private val PURPLE = Color.parseColor("#5B3D99")
    private val GREEN  = Color.parseColor("#2E7D32")
    private val BLUE   = Color.parseColor("#1565C0")

    fun generateText(
        context: Context, report: ProfileReport, area: ReportArea,
        types: Set<MeasurementType> = MeasurementType.entries.toSet()
    ): String = renderText(context, buildDoc(context, report, area, types))

    fun buildDoc(
        context: Context, report: ProfileReport, area: ReportArea,
        types: Set<MeasurementType> = MeasurementType.entries.toSet()
    ): ReportDoc {
        val blocks = mutableListOf<Block>()
        personBlocks(context, report, blocks)
        when (area) {
            ReportArea.MEDICATION   -> medicationBlocks(context, report, blocks)
            ReportArea.MEALS        -> mealsBlocks(context, report, blocks)
            ReportArea.WATER        -> waterBlocks(context, report, blocks)
            ReportArea.MEASUREMENTS -> measurementsBlocks(context, report, types, blocks)
            ReportArea.WEIGHT       -> weightBlocks(context, report, blocks)
            ReportArea.DIARY        -> diaryBlocks(context, report, blocks)
            ReportArea.EVENTS       -> eventsBlocks(context, report, blocks)
        }
        return ReportDoc(
            personName = report.profile.name,
            areaLabel  = context.getString(area.labelRes),
            period     = periodLabel(context, report, area),
            blocks     = blocks
        )
    }

    // ── Agrupamento no tempo: por dia (até 31 dias com dados), semana (até 200) ou mês ──
    private enum class Bucket { DAY, WEEK, MONTH }

    private fun dayKey(t: Long): String = dateFmt.format(Date(t))

    private fun bucketMode(timestamps: List<Long>): Bucket {
        val days = timestamps.map { dayKey(it) }.distinct().size
        return when { days <= 31 -> Bucket.DAY; days <= 200 -> Bucket.WEEK; else -> Bucket.MONTH }
    }

    private fun bucketKey(t: Long, b: Bucket): Long {
        val c = Calendar.getInstance().apply {
            timeInMillis = t
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            when (b) {
                Bucket.DAY -> {}
                Bucket.WEEK -> {
                    firstDayOfWeek = Calendar.MONDAY
                    set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                }
                Bucket.MONTH -> set(Calendar.DAY_OF_MONTH, 1)
            }
        }
        return c.timeInMillis
    }

    private fun bucketLabel(key: Long, b: Bucket): String =
        SimpleDateFormat(if (b == Bucket.MONTH) "MM/yy" else "dd/MM", Locale.forLanguageTag("pt-BR")).format(Date(key))

    // ── Período mostrado: o dos dados da área (ou o pedido, se não houver dados) ──
    private fun periodLabel(context: Context, report: ProfileReport, area: ReportArea): String {
        val ts = when (area) {
            ReportArea.MEDICATION   -> report.medicationLogs.map { it.scheduledAt }
            ReportArea.MEALS        -> report.mealLogs.map { it.date } + report.sporadicLogs.map { it.registeredAt }
            ReportArea.WATER        -> report.waterLogs.map { it.registeredAt }
            ReportArea.MEASUREMENTS -> report.measurements.map { it.measuredAt }
            ReportArea.WEIGHT       -> report.weightRecords.map { it.date }
            ReportArea.DIARY        -> report.healthEntries.map { it.registeredAt } + report.photos.map { it.entryDate }
            ReportArea.EVENTS       -> emptyList()
        }
        val (a, b) = if (ts.isNotEmpty()) ts.min() to ts.max()
            else (if (report.periodStart > 0) report.periodStart else report.periodEnd) to report.periodEnd
        return if (dayKey(a) == dayKey(b)) dayKey(a)
        else context.getString(R.string.report_date_range, dayKey(a), dayKey(b))
    }

    private fun personBlocks(context: Context, report: ProfileReport, out: MutableList<Block>) {
        val profile = report.profile
        out += Block.Heading(context.getString(R.string.report_section_profile))
        out += Block.Line(context.getString(R.string.report_person_name, profile.name))
        val details = buildList {
            add(context.getString(R.string.report_sex, sexLabel(context, profile.sex)))
            add(context.getString(R.string.report_person_weight, com.meucuidado.ui.utils.formatKg(profile.weightKg)))
            profile.birthDate?.let { add(context.getString(R.string.report_age, calculateAge(context, it))) }
        }
        out += Block.Line(details.joinToString(" · "))
    }

    // ── Medicação ───────────────────────────────────────────────────────────────
    private fun medicationBlocks(context: Context, report: ProfileReport, out: MutableList<Block>) {
        val now = System.currentTimeMillis()
        out += Block.Heading(context.getString(R.string.report_section_meds))
        if (report.activeMedications.isEmpty()) {
            out += Block.Line(context.getString(R.string.report_no_active_meds))
            return
        }
        val timeFmt = SimpleDateFormat("dd/MM HH:mm", Locale.forLanguageTag("pt-BR"))

        // Gráfico: % das doses previstas até agora que foram tomadas
        val adherence = report.activeMedications.associate { med ->
            med.id to Adherence.byDay(med, report.medicationLogs, report.periodStart, minOf(now, report.periodEnd))
        }
        val due = adherence.values.flatMap { it.entries }
        if (due.isNotEmpty()) {
            val mode = bucketMode(due.map { it.key })
            val groups = due.groupBy { bucketKey(it.key, mode) }.toSortedMap()
            out += Block.Chart(
                context.getString(R.string.report_med_chart_title),
                BarChartSpec(
                    labels = groups.keys.map { bucketLabel(it, mode) },
                    values = groups.values.map { g -> g.sumOf { it.value.taken } * 100.0 / g.sumOf { it.value.due } },
                    color = PURPLE,
                    maxValue = 100.0
                )
            )
        }

        val detail = report.medicationLogs.size <= DETAIL_MAX_LOGS
        report.activeMedications.forEach { med ->
            out += Block.Sub("• " + context.getString(R.string.report_medication_line_pdf, med.name, med.dose, med.doseUnit))
            val freq = if (med.frequencyType == "INTERVAL")
                context.getString(R.string.report_every_hours, med.frequencyHours)
            else context.getString(R.string.report_schedule_times, med.fixedTimes?.cleanJson() ?: "")
            val periodText = if (med.isContinuous)
                context.getString(R.string.report_since, dateFmt.format(Date(med.startDate)))
            else if (med.endDate != null)
                context.getString(R.string.report_date_range, dateFmt.format(Date(med.startDate)), dateFmt.format(Date(lastTreatmentMoment(med.endDate))))
            else context.getString(R.string.report_starting_on, dateFmt.format(Date(med.startDate)))
            out += Block.Line("$freq · $periodText", 1, true)
            if (!med.observations.isNullOrBlank()) out += Block.Line(context.getString(R.string.report_obs, med.observations), 1, true)

            val logs = report.medicationLogs.filter { it.medicationId == med.id }.sortedBy { it.scheduledAt }
            val count = Adherence.total(adherence.getValue(med.id))
            if (count.due > 0) {
                out += Block.Line(
                    context.getString(R.string.report_med_adherence, count.taken, count.due, count.taken * 100 / count.due), 1
                )
            }
            if (detail) logs.forEach { log ->
                out += Block.Line(
                    context.getString(R.string.report_admin_line, timeFmt.format(Date(log.scheduledAt)), medicationStatusLabel(context, log.status.orEmpty())),
                    2, true
                )
            }
        }
        if (!detail) out += Block.Line(context.getString(R.string.report_med_detail_omitted), 0, true)
    }

    // ── Refeições ───────────────────────────────────────────────────────────────
    // Plano (nome, restrições e o que comer em cada horário), resumo do período, gráfico e extras.
    private fun mealsBlocks(context: Context, report: ProfileReport, out: MutableList<Block>) {
        out += Block.Heading(context.getString(R.string.report_section_meals))
        val mealsById = report.meals.associateBy { it.id }
        if (report.mealPlans.isEmpty()) {
            out += Block.Line(context.getString(R.string.report_no_meal_plan))
        } else {
            report.mealPlans.forEach { plan ->
                out += Block.Sub("• " + (plan.foodDetails?.takeIf { it.isNotBlank() } ?: context.getString(R.string.feeding_plan_default_title)))
                if (!plan.restrictions.isNullOrBlank()) out += Block.Line(context.getString(R.string.report_restrictions, plan.restrictions), 1, true)
                report.meals.filter { it.mealPlanId == plan.id }.sortedBy { it.timeOfDay }.forEach { meal ->
                    out += Block.Line(meal.timeOfDay + (meal.description?.takeIf { it.isNotBlank() }?.let { " — $it" } ?: ""), 1, true)
                }
            }
        }
        if (report.mealLogs.isEmpty() && report.sporadicLogs.isEmpty()) {
            out += Block.Line(context.getString(R.string.report_no_meals), 0, true)
            return
        }
        if (report.mealLogs.isNotEmpty()) {
            val days = report.mealLogs.map { dayKey(it.date) }.distinct().size
            val ate = report.mealLogs.count { it.eatenPercentage >= 100 }
            val some = report.mealLogs.count { it.eatenPercentage in 1..99 }
            val skipped = report.mealLogs.count { it.eatenPercentage == 0 }
            out += Block.Line(context.getString(R.string.report_meals_summary, report.mealLogs.size, days, ate, some, skipped))

            val mode = bucketMode(report.mealLogs.map { it.date })
            val groups = report.mealLogs.groupBy { bucketKey(it.date, mode) }.toSortedMap()
            out += Block.Chart(
                context.getString(R.string.report_meals_chart),
                BarChartSpec(
                    labels = groups.keys.map { bucketLabel(it, mode) },
                    values = groups.values.map { g -> g.map { it.eatenPercentage }.average() },
                    color = GREEN,
                    maxValue = 100.0
                )
            )
            // Período curto: uma linha por dia, com ✓ (comeu), ~ (um pouco) ou ✗ (pulou) em cada horário
            if (days <= DETAIL_MAX_DAYS) {
                report.mealLogs.sortedBy { it.date }.groupBy { dayKey(it.date) }.forEach { (date, logs) ->
                    val marks = logs.sortedBy { mealsById[it.mealId]?.timeOfDay }.joinToString(" · ") { log ->
                        val mark = when { log.eatenPercentage >= 100 -> "✓"; log.eatenPercentage > 0 -> "~"; else -> "✗" }
                        "${mealsById[log.mealId]?.timeOfDay ?: "?"} $mark"
                    }
                    out += Block.Line("$date: $marks", 1, true)
                }
            }
        }
        mealGlucoseBlocks(context, report, out)
        // Extras: o que a pessoa comeu fora do plano (as 30 mais recentes)
        if (report.sporadicLogs.isNotEmpty()) {
            out += Block.Sub(context.getString(R.string.report_extras))
            report.sporadicLogs.sortedByDescending { it.registeredAt }.take(LIST_MAX).forEach { s ->
                out += Block.Line(
                    "• ${dayKey(s.registeredAt)} — ${s.description?.takeIf { it.isNotBlank() } ?: context.getString(R.string.today_snack_default)}",
                    1, true
                )
            }
        }
    }

    // Glicemia medida antes/depois de cada refeição registrada
    private fun mealGlucoseBlocks(context: Context, report: ProfileReport, out: MutableList<Block>) {
        val rows = MealGlucose.rows(report.meals, report.mealLogs, report.measurements)
        if (rows.isEmpty()) return
        out += Block.Sub(context.getString(R.string.report_meal_glucose))
        out += Block.Table(
            listOf(
                context.getString(R.string.report_col_date), context.getString(R.string.report_col_meal),
                context.getString(R.string.report_col_before), context.getString(R.string.report_col_after)
            ),
            rows.map { r ->
                listOf(
                    dayKey(r.mealAt),
                    r.meal.timeOfDay + (r.meal.description?.takeIf { it.isNotBlank() }?.let { " " } ?: ""),
                    r.before?.let { MeasurementFormat.valueText(context, it) } ?: "—",
                    r.after?.let { MeasurementFormat.valueText(context, it) } ?: "—"
                )
            },
            listOf(1.1f, 1.8f, 1f, 1f)
        )
    }

    // ── Água ────────────────────────────────────────────────────────────────────
    private fun waterBlocks(context: Context, report: ProfileReport, out: MutableList<Block>) {
        out += Block.Heading(context.getString(R.string.report_section_water))
        if (report.waterLogs.isEmpty()) {
            out += Block.Line(context.getString(R.string.report_no_water))
            return
        }
        val days = report.waterLogs.map { dayKey(it.registeredAt) }.distinct().size
        val totalMl = report.waterLogs.sumOf { it.amountMl }
        out += Block.Line(context.getString(R.string.report_water_total, com.meucuidado.ui.utils.WaterUnits.formatLiters(totalMl)))
        out += Block.Line(context.getString(R.string.report_water_days, days))
        out += Block.Line(context.getString(R.string.report_water_avg, "%.1f".format(Locale.getDefault(), totalMl.toDouble() / days / 1000.0)))

        // Média de litros por dia registrado em cada barra (dia, semana ou mês)
        val mode = bucketMode(report.waterLogs.map { it.registeredAt })
        val groups = report.waterLogs.groupBy { bucketKey(it.registeredAt, mode) }.toSortedMap()
        out += Block.Chart(
            context.getString(R.string.report_water_chart),
            BarChartSpec(
                labels = groups.keys.map { bucketLabel(it, mode) },
                values = groups.values.map { g ->
                    g.sumOf { it.amountMl }.toDouble() / g.map { dayKey(it.registeredAt) }.distinct().size / 1000.0
                },
                color = BLUE
            )
        )
        if (days <= DETAIL_MAX_DAYS) {
            report.waterLogs.sortedBy { it.registeredAt }.groupBy { dayKey(it.registeredAt) }.forEach { (date, logs) ->
                out += Block.Line("$date — ${com.meucuidado.ui.utils.WaterUnits.formatLiters(logs.sumOf { it.amountMl })} L", 1, true)
            }
        }
    }

    // ── Medições ────────────────────────────────────────────────────────────────
    private fun measurementsBlocks(context: Context, report: ProfileReport, types: Set<MeasurementType>, out: MutableList<Block>) {
        out += Block.Heading(context.getString(R.string.report_section_measurements))
        out += Block.Line(context.getString(R.string.measure_disclaimer), 0, true)
        val dtFmt = SimpleDateFormat("dd/MM HH:mm", Locale.forLanguageTag("pt-BR"))
        var any = false
        MeasurementType.entries.filter { it in types }.forEach { type ->
            val list = report.measurements.filter { it.type == type.code }.sortedBy { it.measuredAt }
            if (list.isEmpty()) return@forEach
            any = true
            out += Block.Sub(context.getString(type.labelRes))
            measurementSummaryLines(context, list).filter { !it.first }.forEach { out += Block.Line(it.second, 1) }

            val (step, points) = MeasurementAverages.forChart(list)
            val series = buildList {
                add(points.map { it.measuredAt to it.value.toDouble() })
                if (type == MeasurementType.PRESSURE) add(points.map { it.measuredAt to (it.value2 ?: 0).toDouble() })
            }
            out += Block.Chart(
                context.getString(type.labelRes) + " (" + MeasurementFormat.unit(context, type) + ")" +
                    (MeasurementAverages.labelRes(step)?.let { " · " + context.getString(it) } ?: ""),
                LineChartSpec(
                    series = series,
                    colors = listOf(PURPLE, GREEN),
                    legend = if (type == MeasurementType.PRESSURE) context.getString(R.string.report_meas_chart_legend_pressure) else null
                )
            )
            // Tabela completa com dia e hora de cada medição (é o que o médico costuma pedir)
            val unit = MeasurementFormat.unit(context, type)
            val hasNotes = list.any { !it.notes.isNullOrBlank() }
            val headers = buildList {
                add(context.getString(R.string.report_tbl_date))
                add(context.getString(R.string.report_tbl_time))
                add(context.getString(type.labelRes) + " ($unit)")
                if (type == MeasurementType.PRESSURE) add(context.getString(R.string.report_tbl_pulse))
                if (type == MeasurementType.GLUCOSE) add(context.getString(R.string.report_tbl_context))
                add(context.getString(R.string.report_tbl_range))
                if (hasNotes) add(context.getString(R.string.report_tbl_notes))
            }
            val widths = buildList {
                add(1.2f); add(0.8f); add(1.6f)
                if (type != MeasurementType.HEART_RATE) add(1.3f)
                add(1.3f)
                if (hasNotes) add(2.2f)
            }
            val rows = list.map { r ->
                val d = Date(r.measuredAt)
                buildList {
                    add(dateFmtShortYear.format(d))
                    add(timeFmt24.format(d))
                    add(if (type == MeasurementType.PRESSURE) "${r.value}/${r.value2 ?: "-"}" else "${r.value}")
                    if (type == MeasurementType.PRESSURE) add(r.pulse?.toString() ?: "—")
                    if (type == MeasurementType.GLUCOSE) add(context.getString(GlucoseContext.fromCode(r.context).labelRes))
                    add(context.getString(MeasurementFormat.statusOf(r).shortRes))
                    if (hasNotes) add(r.notes.orEmpty())
                }
            }
            out += Block.Table(headers, rows, widths)
        }
        if (!any) out += Block.Line(context.getString(R.string.report_no_measurements))
    }

    // ── Peso ────────────────────────────────────────────────────────────────────
    private fun weightBlocks(context: Context, report: ProfileReport, out: MutableList<Block>) {
        out += Block.Heading(context.getString(R.string.report_section_weights))
        if (report.weightRecords.isEmpty()) {
            out += Block.Line(context.getString(R.string.report_no_weight))
            return
        }
        val sorted = report.weightRecords.sortedBy { it.date }
        out += Block.Chart(
            context.getString(R.string.report_weight_chart),
            LineChartSpec(listOf(sorted.map { it.date to it.weightKg }), listOf(PURPLE))
        )
        if (sorted.size > LIST_MAX) out += Block.Line(context.getString(R.string.report_health_more, sorted.size - LIST_MAX), 0, true)
        sorted.takeLast(LIST_MAX).forEach { w ->
            val note = if (!w.notes.isNullOrBlank()) "  (${w.notes})" else ""
            out += Block.Line("• ${dateFmt.format(Date(w.date))}: ${com.meucuidado.ui.utils.formatKg(w.weightKg)} kg$note")
        }
    }

    // ── Diário de saúde ─────────────────────────────────────────────────────────
    private fun diaryBlocks(context: Context, report: ProfileReport, out: MutableList<Block>) {
        out += Block.Heading(context.getString(R.string.report_section_health, report.healthEntries.size))
        if (report.healthEntries.isEmpty()) {
            out += Block.Line(context.getString(R.string.report_no_health))
        } else {
            if (report.healthEntries.size > LIST_MAX)
                out += Block.Line(context.getString(R.string.report_health_more, report.healthEntries.size - LIST_MAX), 0, true)
            report.healthEntries.takeLast(LIST_MAX).forEach { entry ->
                out += Block.Sub(dateFmt.format(Date(entry.registeredAt)))
                DiaryOptions.summary(context, entry).forEach { out += Block.Line(it, 1, true) }
                entry.behavior?.let    { out += Block.Line(context.getString(R.string.report_behavior, behaviorLabel(context, it)), 1, true) }
                entry.fecesStatus?.let { out += Block.Line(context.getString(R.string.report_feces, fecesLabel(context, it)), 1, true) }
                entry.urineStatus?.let { out += Block.Line(context.getString(R.string.report_urine, urineLabel(context, it)), 1, true) }
                entry.vomitCount?.let  { if (it > 0) out += Block.Line(context.getString(R.string.report_vomits, it), 1, true) }
                entry.painSigns?.let   { if (it != "NONE") out += Block.Line(context.getString(R.string.report_pain_pdf, painLabel(context, it)), 1, true) }
                if (!entry.observations.isNullOrBlank()) out += Block.Line(context.getString(R.string.report_obs, entry.observations), 1, true)
            }
        }
        if (report.photos.isNotEmpty()) {
            out += Block.Heading(context.getString(R.string.report_section_photos))
            report.photos.groupBy { dayKey(it.entryDate) }.entries.take(LIST_MAX).forEach { (date, photos) ->
                val n = photos.size
                out += Block.Line("• " + context.getString(R.string.report_photo_line, date, context.resources.getQuantityString(R.plurals.report_photo_count, n, n)), 0, true)
            }
        }
    }

    // ── Eventos (consultas, exames, outros) ─────────────────────────────────────
    private fun eventsBlocks(context: Context, report: ProfileReport, out: MutableList<Block>) {
        out += Block.Heading(context.getString(R.string.report_section_vaccines))
        if (report.lastVaccineDoses.isEmpty()) {
            out += Block.Line(context.getString(R.string.report_no_events))
            return
        }
        EventTypes.displayOrder.forEach { type ->
            val items = report.lastVaccineDoses.filter { (if (it.type in EventTypes.displayOrder) it.type else EventTypes.OTHER) == type }
            if (items.isNotEmpty()) {
                out += Block.Sub(context.getString(EventTypes.sectionLabel(type)) + ":")
                items.forEach { v ->
                    val date = v.administeredAt?.let { dateFmt.format(Date(it)) } ?: "—"
                    val next = v.nextDueDate?.let { "   " + context.getString(R.string.report_next_due, dateFmt.format(Date(it))) } ?: ""
                    out += Block.Line("• " + context.getString(R.string.report_vaccine_line, v.name, date, next), 1, true)
                    if (!v.notes.isNullOrBlank()) out += Block.Line(context.getString(R.string.report_obs, v.notes), 2, true)
                }
            }
        }
    }

    // ─── Texto (WhatsApp / e-mail) ─────────────────────────────────────────────
    private fun renderText(context: Context, doc: ReportDoc): String {
        val sb = StringBuilder()
        sb.appendLine(context.getString(R.string.report_text_title, doc.personName))
        sb.appendLine("*${doc.areaLabel}*")
        sb.appendLine(context.getString(R.string.report_period, doc.period))
        doc.blocks.forEach { b ->
            when (b) {
                is Block.Heading -> { sb.appendLine(); sb.appendLine("*${b.text}*") }
                is Block.Sub     -> sb.appendLine("_${b.text}_")
                is Block.Line    -> sb.appendLine("  ".repeat(b.indent) + b.text)
                is Block.Chart   -> {}   // gráfico só no PDF e na tela
                is Block.Table   -> {
                    if (b.rows.size > 30) sb.appendLine("  " + context.getString(R.string.report_table_more_text, b.rows.size - 30))
                    b.rows.takeLast(30).forEach { sb.appendLine("  " + it.joinToString(" · ")) }
                }
            }
        }
        sb.appendLine()
        sb.appendLine(context.getString(R.string.report_footer_generated))
        sb.appendLine(context.getString(R.string.report_footer_disclaimer))
        sb.appendLine(context.getString(R.string.report_footer_not_substitute))
        return sb.toString()
    }

    // ─── PDF ─────────────────────────────────────────────────────────────────

    fun generatePdf(
        context: Context, report: ProfileReport, area: ReportArea,
        types: Set<MeasurementType> = MeasurementType.entries.toSet()
    ): File = renderPdf(context, buildDoc(context, report, area, types), area)

    private fun renderPdf(context: Context, report: ReportDoc, area: ReportArea): File {
        val doc = PdfDocument()
        val pageW = 595
        val pageH = 842
        val ml = 40f
        val mr = 40f
        val usable = pageW - ml - mr

        val paintTitle = Paint().apply { textSize = 18f; typeface = Typeface.DEFAULT_BOLD; color = Color.parseColor("#5B3D99") }
        val paintHead  = Paint().apply { textSize = 13f; typeface = Typeface.DEFAULT_BOLD; color = Color.parseColor("#3F2A70") }
        val paintSub   = Paint().apply { textSize = 11f; typeface = Typeface.DEFAULT_BOLD; color = Color.BLACK }
        val paintBody  = Paint().apply { textSize = 11f; color = Color.BLACK }
        val paintSmall = Paint().apply { textSize = 9f; color = Color.DKGRAY }
        val paintLine  = Paint().apply { strokeWidth = 0.5f; color = Color.LTGRAY; style = Paint.Style.STROKE }
        val paintTblHead = Paint().apply { textSize = 9f; typeface = Typeface.DEFAULT_BOLD; color = Color.parseColor("#3F2A70") }
        val paintTblBg = Paint().apply { color = Color.parseColor("#E8E0F5"); style = Paint.Style.FILL }
        val paintTblZebra = Paint().apply { color = Color.parseColor("#F3F3F3"); style = Paint.Style.FILL }

        var pageNum = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create()
        var page = doc.startPage(pageInfo)
        var canvas = page.canvas
        var y = ml

        fun breakPageIfNeeded(need: Float) {
            if (y + need > pageH - ml) {
                doc.finishPage(page)
                pageNum++
                pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create()
                page = doc.startPage(pageInfo)
                canvas = page.canvas
                y = ml
            }
        }

        fun text(txt: String, paint: Paint, indent: Float = 0f) {
            val maxWidth = usable - indent
            val lh = paint.textSize * 1.45f
            var line = ""
            for (word in txt.split(" ")) {
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (paint.measureText(candidate) <= maxWidth) {
                    line = candidate
                } else {
                    if (line.isNotEmpty()) {
                        breakPageIfNeeded(lh)
                        canvas.drawText(line, ml + indent, y + paint.textSize, paint)
                        y += lh
                    }
                    line = word
                }
            }
            if (line.isNotEmpty()) {
                breakPageIfNeeded(lh)
                canvas.drawText(line, ml + indent, y + paint.textSize, paint)
                y += lh
            }
        }

        text(context.getString(R.string.report_pdf_title, report.personName), paintTitle)
        text(report.areaLabel, paintHead)
        text(context.getString(R.string.report_period, report.period), paintSmall)
        y += 4f

        val blocks = report.blocks
        blocks.forEachIndexed { i, b ->
            // Título/subtítulo seguido de gráfico: mantém tudo na mesma página
            val chartSoon = (b is Block.Heading || b is Block.Sub) &&
                blocks.subList(i + 1, minOf(i + 6, blocks.size)).any { it is Block.Chart }
            when (b) {
                is Block.Heading -> {
                    breakPageIfNeeded(if (chartSoon) ReportCharts.HEIGHT + 60f else 28f)
                    y += 8f
                    canvas.drawLine(ml, y, pageW - mr, y, paintLine)
                    y += 5f
                    text(b.text, paintHead)
                }
                is Block.Sub -> {
                    if (chartSoon) breakPageIfNeeded(ReportCharts.HEIGHT + 60f)
                    y += 3f
                    text(b.text, paintSub)
                }
                is Block.Line -> text(b.text, if (b.small) paintSmall else paintBody, b.indent * 12f)
                is Block.Chart -> {
                    breakPageIfNeeded(ReportCharts.HEIGHT + 30f)
                    text(b.title, paintSmall)
                    ReportCharts.draw(canvas, b.spec, ml, y, usable, ReportCharts.HEIGHT)
                    y += ReportCharts.HEIGHT + 10f
                }
                is Block.Table -> {
                    val total = b.widths.sum()
                    val colX = mutableListOf<Float>()
                    var acc = 0f
                    b.widths.forEach { colX += ml + usable * acc / total; acc += it }
                    val colW = b.widths.map { usable * it / total }
                    val rowH = 13f
                    // Corta o texto com "…" quando não cabe na coluna
                    fun fit(s: String, w: Float, p: Paint): String {
                        if (p.measureText(s) <= w) return s
                        var t = s
                        while (t.length > 1 && p.measureText("$t…") > w) t = t.dropLast(1)
                        return "$t…"
                    }
                    fun header() {
                        canvas.drawRect(ml, y, ml + usable, y + rowH, paintTblBg)
                        b.headers.forEachIndexed { i, h -> canvas.drawText(fit(h, colW[i] - 6f, paintTblHead), colX[i] + 3f, y + 9.5f, paintTblHead) }
                        y += rowH
                    }
                    breakPageIfNeeded(rowH * 3)
                    header()
                    b.rows.forEachIndexed { r, row ->
                        val before = pageNum
                        breakPageIfNeeded(rowH)
                        if (pageNum != before) header()   // repete o cabeçalho na página nova
                        if (r % 2 == 1) canvas.drawRect(ml, y, ml + usable, y + rowH, paintTblZebra)
                        row.forEachIndexed { i, cell -> canvas.drawText(fit(cell, colW[i] - 6f, paintSmall), colX[i] + 3f, y + 9.5f, paintSmall) }
                        y += rowH
                    }
                    y += 6f
                }
            }
        }

        breakPageIfNeeded(50f)
        y += 14f
        canvas.drawLine(ml, y, pageW - mr, y, paintLine)
        y += 6f
        text(context.getString(R.string.report_pdf_footer_generated), paintSmall)
        text(context.getString(R.string.report_pdf_footer_disclaimer), paintSmall)
        text(context.getString(R.string.report_pdf_footer_not_substitute), paintSmall)

        doc.finishPage(page)

        val dir = File(context.cacheDir, "relatorios").also { it.mkdirs() }
        val safe = report.personName.lowercase(Locale.getDefault()).replace(Regex("[^a-z0-9]"), "_")
        val file = File(dir, "relatorio_${area.code}_$safe.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    // ─── Medições ─────────────────────────────────────────────────────────────

    // Resumo por tipo: (éTítulo, texto). Título = nome do tipo; depois as linhas de detalhe.
    fun measurementSummaryLines(context: Context, all: List<MeasurementEntity>): List<Pair<Boolean, String>> {
        val out = mutableListOf<Pair<Boolean, String>>()
        MeasurementType.entries.forEach { type ->
            val list = all.filter { it.type == type.code }.sortedBy { it.measuredAt }
            if (list.isEmpty()) return@forEach
            val last = list.last()
            val lowest = list.minBy { it.value }
            val highest = list.maxBy { it.value }
            val outOfRange = list.count { MeasurementFormat.statusOf(it) != RangeStatus.NORMAL }
            out += true to context.getString(type.labelRes)
            out += false to context.getString(
                R.string.report_meas_count_last, list.size,
                MeasurementFormat.valueText(context, last), dateFmt.format(Date(last.measuredAt))
            )
            out += false to context.getString(
                R.string.report_meas_stats,
                MeasurementFormat.averageText(context, type, list),
                MeasurementFormat.valueText(context, lowest), dateFmt.format(Date(lowest.measuredAt)),
                MeasurementFormat.valueText(context, highest), dateFmt.format(Date(highest.measuredAt))
            )
            out += false to if (outOfRange == 0) context.getString(R.string.report_meas_all_in_range)
                            else context.getString(R.string.report_meas_out_of_range, outOfRange, list.size)
        }
        return out
    }

    // Gráfico de linhas simples desenhado direto no canvas do PDF.

    // ─── Helpers de tradução ──────────────────────────────────────────────────

    private fun appetiteLabel(context: Context, status: String, pct: Int): String = when (status) {
        "ALL"     -> context.getString(R.string.report_appetite_all)
        "PARTIAL" -> context.getString(R.string.report_appetite_partial, pct)
        "REFUSED" -> context.getString(R.string.report_appetite_refused)
        else      -> context.getString(R.string.report_appetite_pct, pct)
    }

    private fun sexLabel(context: Context, sex: String): String =
        if (sex == "MALE") context.getString(R.string.report_male) else context.getString(R.string.report_female)

    private fun medicationStatusLabel(context: Context, status: String): String = context.getString(
        when (status) {
            "TAKEN"     -> R.string.report_status_taken
            "NOT_TAKEN" -> R.string.report_status_not_taken
            "VOMITED"   -> R.string.report_status_vomited
            else        -> R.string.report_status_pending
        }
    )

    // Intervalo real dos dados — evita exibir "01/01 a 26/04" quando só há dados de hoje
    private fun actualDataPeriod(report: ProfileReport): Pair<Long, Long> {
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

    // Remove colchetes e aspas do JSON de fixedTimes para exibição legível
    // Ex: ["08:00","20:00"] → 08:00, 20:00
    private fun String.cleanJson() =
        removePrefix("[").removeSuffix("]").replace("\"", "").replace(",", ", ")

    private fun speciesLabel(context: Context, species: String, customSpecies: String?) = when (species) {
        "DOG"     -> context.getString(R.string.report_species_dog)
        "CAT"     -> context.getString(R.string.report_species_cat)
        "RABBIT"  -> context.getString(R.string.report_species_rabbit)
        "BIRD"    -> context.getString(R.string.report_species_bird)
        "HAMSTER" -> context.getString(R.string.report_species_hamster)
        "TURTLE"  -> context.getString(R.string.report_species_turtle)
        "FISH"    -> context.getString(R.string.report_species_fish)
        "OTHER"   -> customSpecies?.takeIf { it.isNotBlank() } ?: context.getString(R.string.report_other)
        else      -> species
    }

    private fun calculateAge(context: Context, birthDateMs: Long): String {
        val birth = Calendar.getInstance().also { it.timeInMillis = birthDateMs }
        val today = Calendar.getInstance()
        var years  = today.get(Calendar.YEAR)  - birth.get(Calendar.YEAR)
        var months = today.get(Calendar.MONTH) - birth.get(Calendar.MONTH)
        if (months < 0) { years--; months += 12 }
        if (today.get(Calendar.DAY_OF_MONTH) < birth.get(Calendar.DAY_OF_MONTH)) {
            if (months == 0) { years--; months = 11 } else months--
        }
        val yearsText  = context.resources.getQuantityString(R.plurals.report_age_years, years, years)
        val monthsText = context.resources.getQuantityString(R.plurals.report_age_months, months, months)
        return when {
            years > 0 && months > 0 -> context.getString(R.string.report_age_years_months, yearsText, monthsText)
            years > 0               -> yearsText
            months > 0              -> monthsText
            else                    -> context.getString(R.string.report_age_under_month)
        }
    }

    private fun foodTypeLabel(context: Context, code: String) = when (code) {
        "DRY_KIBBLE"  -> context.getString(R.string.report_food_dry)
        "WET_FOOD"    -> context.getString(R.string.report_food_wet)
        "NATURAL"     -> context.getString(R.string.report_food_natural)
        "THERAPEUTIC" -> context.getString(R.string.report_food_therapeutic)
        else          -> context.getString(R.string.report_other)
    }

    private fun behaviorLabel(context: Context, code: String) = when (code) {
        "NORMAL"    -> context.getString(R.string.report_normal)
        "LETHARGIC" -> context.getString(R.string.report_lethargic)
        "AGITATED"  -> context.getString(R.string.report_agitated)
        "SLEEPY"    -> context.getString(R.string.report_sleepy)
        else        -> code
    }

    private fun fecesLabel(context: Context, code: String) = when (code) {
        "NORMAL"   -> context.getString(R.string.report_normal)
        "SOFT"     -> context.getString(R.string.report_feces_soft)
        "DIARRHEA" -> context.getString(R.string.report_feces_diarrhea)
        "ABSENT"   -> context.getString(R.string.report_feces_absent)
        "BLOOD"    -> context.getString(R.string.report_bloody)
        else       -> code
    }

    private fun urineLabel(context: Context, code: String) = when (code) {
        "NORMAL"    -> context.getString(R.string.report_normal)
        "INCREASED" -> context.getString(R.string.report_urine_increased)
        "REDUCED"   -> context.getString(R.string.report_urine_reduced)
        "ABSENT"    -> context.getString(R.string.report_urine_absent)
        "BLOOD"     -> context.getString(R.string.report_bloody)
        else        -> code
    }

    private fun painLabel(context: Context, code: String) = when (code) {
        "NONE"     -> context.getString(R.string.report_pain_none)
        "APPARENT" -> context.getString(R.string.report_pain_apparent)
        "EVIDENT"  -> context.getString(R.string.report_pain_evident)
        else       -> code
    }
}
