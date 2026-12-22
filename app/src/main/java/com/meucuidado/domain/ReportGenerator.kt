package com.meucuidado.domain

import android.content.Context
import com.meucuidado.R
import com.meucuidado.data.db.entity.HealthPhotoEntity
import com.meucuidado.data.db.entity.MedicationLogEntity
import com.meucuidado.data.db.entity.VaccineEntity
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Path
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.meucuidado.data.db.entity.HealthEntryEntity
import com.meucuidado.data.db.entity.MealEntity
import com.meucuidado.data.db.entity.MealLogEntity
import com.meucuidado.data.db.entity.MealPlanEntity
import com.meucuidado.data.db.entity.MeasurementEntity
import com.meucuidado.data.db.entity.MedicationEntity
import com.meucuidado.data.db.entity.PetEntity
import com.meucuidado.data.db.entity.SporadicMealLogEntity
import com.meucuidado.data.db.entity.WaterLogEntity
import com.meucuidado.data.db.entity.WeightRecordEntity
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// Reúne todos os dados necessários para gerar o relatório do pet.
// É preenchida pelo ReportRepository com consultas a todos os outros repositórios.
data class PetReport(
    val pet: PetEntity,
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

    // ─── Texto para WhatsApp / e-mail ─────────────────────────────────────────

    // Gera um relatório formatado em texto com marcação do WhatsApp (*negrito*, _itálico_).
    fun generateText(context: Context, report: PetReport): String {
        val sb  = StringBuilder()
        val pet = report.pet

        val (actualStart, actualEnd) = actualDataPeriod(report)
        val periodLabel = if (dateFmt.format(Date(actualStart)) == dateFmt.format(Date(actualEnd)))
            dateFmt.format(Date(actualStart))
        else context.getString(R.string.report_date_range, dateFmt.format(Date(actualStart)), dateFmt.format(Date(actualEnd)))

        sb.appendLine(context.getString(R.string.report_text_title, pet.name))
        sb.appendLine(context.getString(R.string.report_period, periodLabel))
        sb.appendLine()

        // Informações do pet
        sb.appendLine(context.getString(R.string.report_text_section_pet))
        val speciesLabel  = speciesLabel(context, pet.species, pet.customSpecies)
        val sexLabel      = sexLabel(context, pet.sex)
        val neuteredLabel = if (pet.isNeutered) " ${context.getString(R.string.report_neutered)}" else ""
        sb.appendLine("$speciesLabel${if (!pet.breed.isNullOrBlank()) " · ${pet.breed}" else ""}")
        pet.birthDate?.let { sb.appendLine(context.getString(R.string.report_age, calculateAge(context, it))) }
        sb.appendLine("$sexLabel$neuteredLabel · ${com.meucuidado.ui.utils.formatKg(pet.weightKg)} kg")
        sb.appendLine()

        // Medicamentos
        sb.appendLine(context.getString(R.string.report_text_section_meds))
        if (report.activeMedications.isEmpty()) {
            sb.appendLine(context.getString(R.string.report_no_active_meds))
        } else {
            val timeFmt = SimpleDateFormat("dd/MM HH:mm", Locale.forLanguageTag("pt-BR"))
            report.activeMedications.forEach { med ->
                sb.appendLine("• " + context.getString(R.string.report_medication_line, med.name, med.dose, med.doseUnit))
                val freq = if (med.frequencyType == "INTERVAL")
                    "  " + context.getString(R.string.report_every_hours, med.frequencyHours)
                else
                    "  " + context.getString(R.string.report_schedule_times, med.fixedTimes?.cleanJson() ?: "")
                val periodLabel = if (med.isContinuous)
                    context.getString(R.string.report_since, dateFmt.format(Date(med.startDate)))
                else if (med.endDate != null)
                    context.getString(R.string.report_date_range, dateFmt.format(Date(med.startDate)), dateFmt.format(Date(med.endDate)))
                else
                    context.getString(R.string.report_starting_on, dateFmt.format(Date(med.startDate)))
                sb.appendLine("$freq · $periodLabel")
                if (!med.observations.isNullOrBlank()) sb.appendLine("  ${med.observations}")
                val logsThisMed = report.medicationLogs
                    .filter { it.medicationId == med.id }
                    .sortedBy { it.scheduledAt }
                if (logsThisMed.isNotEmpty()) {
                    sb.appendLine("  _${context.getString(R.string.report_administrations)}_")
                    logsThisMed.forEach { log ->
                        val statusLabel = medicationStatusLabel(context, log.status.orEmpty())
                        sb.appendLine("    " + context.getString(R.string.report_admin_line, timeFmt.format(Date(log.scheduledAt)), statusLabel))
                    }
                }
            }
        }
        sb.appendLine()

        // Alimentação
        sb.appendLine(context.getString(R.string.report_text_section_meals))
        if (report.mealPlans.isEmpty()) {
            sb.appendLine(context.getString(R.string.report_no_meal_plan))
        } else {
            report.mealPlans.forEach { plan ->
                val unitForPlan = report.meals.firstOrNull { it.mealPlanId == plan.id }?.quantityUnit ?: "g"
                val qty = plan.dailyQuantityGrams?.let { " · " + context.getString(R.string.report_daily_quantity, it.toInt(), unitForPlan) } ?: ""
                sb.appendLine("• ${foodTypeLabel(context, plan.foodType)}$qty")
                if (!plan.foodDetails.isNullOrBlank()) sb.appendLine("  " + context.getString(R.string.report_food_details, plan.foodDetails))
                if (!plan.restrictions.isNullOrBlank()) sb.appendLine("  " + context.getString(R.string.report_restrictions, plan.restrictions))
            }
        }
        if (report.mealLogs.isEmpty() && report.sporadicLogs.isEmpty()) {
            sb.appendLine(context.getString(R.string.report_no_meals))
        } else {
            val mealsById = report.meals.associateBy { it.id }
            if (report.mealLogs.isNotEmpty()) {
                report.mealLogs
                    .sortedBy { it.date }
                    .groupBy { dateFmt.format(Date(it.date)) }
                    .forEach { (date, logs) ->
                        val unit = logs.firstOrNull()?.let { mealsById[it.mealId]?.quantityUnit } ?: "g"
                        val total = logs.sumOf { log ->
                            (mealsById[log.mealId]?.quantityGrams ?: 0.0) * log.eatenPercentage / 100.0
                        }
                        sb.appendLine("  " + context.getString(R.string.report_meal_day_line, date, total.toInt(), unit))
                    }
            }
            if (report.sporadicLogs.isNotEmpty()) {
                sb.appendLine(context.getString(R.string.report_extras))
                report.sporadicLogs
                    .sortedBy { it.registeredAt }
                    .groupBy { dateFmt.format(Date(it.registeredAt)) }
                    .forEach { (date, logs) ->
                        val byUnit = logs
                            .filter { it.amountGrams != null }
                            .groupBy { it.amountUnit }
                            .mapValues { (_, e) -> e.sumOf { it.amountGrams ?: 0.0 } }
                        val amounts = byUnit.entries.joinToString(" + ") { (u, v) -> "${v.toInt()}$u" }
                        val extra = if (amounts.isNotBlank()) " " + context.getString(R.string.report_extra_amounts, amounts) else ""
                        val count = context.resources.getQuantityString(R.plurals.report_extra_count, logs.size, logs.size)
                        sb.appendLine("  " + context.getString(R.string.report_extra_day_line, date, count, extra))
                    }
            }
        }
        sb.appendLine()

        // Hidratação
        sb.appendLine(context.getString(R.string.report_text_section_water))
        if (report.waterLogs.isEmpty()) {
            sb.appendLine(context.getString(R.string.report_no_water))
        } else {
            val byDay = report.waterLogs
                .sortedBy { it.registeredAt }
                .groupBy { dateFmt.format(Date(it.registeredAt)) }
            byDay.forEach { (date, logs) ->
                sb.appendLine("  $date — ${com.meucuidado.ui.utils.WaterUnits.formatLiters(logs.sumOf { it.amountMl })} L")
            }
            val totalMl = report.waterLogs.sumOf { it.amountMl }
            sb.appendLine("  " + context.getString(R.string.report_water_total, com.meucuidado.ui.utils.WaterUnits.formatLiters(totalMl)))
        }
        sb.appendLine()

        // Diário de saúde
        sb.appendLine(context.getString(R.string.report_text_section_health, report.healthEntries.size))
        if (report.healthEntries.isEmpty()) {
            sb.appendLine(context.getString(R.string.report_no_health))
        } else {
            // Exibe no máximo os 5 registros mais recentes para não sobrecarregar o texto
            report.healthEntries.takeLast(5).forEach { entry ->
                sb.appendLine("• ${dateFmt.format(Date(entry.registeredAt))}")
                entry.behavior?.let    { sb.appendLine("  " + context.getString(R.string.report_behavior, behaviorLabel(context, it))) }
                entry.fecesStatus?.let { sb.appendLine("  " + context.getString(R.string.report_feces, fecesLabel(context, it))) }
                entry.urineStatus?.let { sb.appendLine("  " + context.getString(R.string.report_urine, urineLabel(context, it))) }
                entry.vomitCount?.let  { if (it > 0) sb.appendLine("  " + context.getString(R.string.report_vomits, it)) }
                entry.painSigns?.let   { if (it != "NONE") sb.appendLine("  " + context.getString(R.string.report_pain_text, painLabel(context, it))) }
                if (!entry.observations.isNullOrBlank()) sb.appendLine("  ${entry.observations}")
            }
            if (report.healthEntries.size > 5)
                sb.appendLine("  " + context.getString(R.string.report_health_more, report.healthEntries.size - 5))
        }
        sb.appendLine()

        // Vacinas e Vermífugos
        if (report.lastVaccineDoses.isNotEmpty()) {
            sb.appendLine(context.getString(R.string.report_text_section_vaccines))
            EventTypes.displayOrder.forEach { type ->
                val items = report.lastVaccineDoses.filter { (if (it.type in EventTypes.displayOrder) it.type else EventTypes.OTHER) == type }
                if (items.isNotEmpty()) {
                    sb.appendLine("_${context.getString(EventTypes.sectionLabel(type))}:_")
                    items.forEach { v ->
                        val date = v.administeredAt?.let { dateFmt.format(Date(it)) } ?: "—"
                        val next = v.nextDueDate?.let { "  " + context.getString(R.string.report_next_due, dateFmt.format(Date(it))) } ?: ""
                        sb.appendLine("• " + context.getString(R.string.report_vaccine_line, v.name, date, next))
                        if (!v.notes.isNullOrBlank()) sb.appendLine("  ${v.notes}")
                    }
                }
            }
            sb.appendLine()
        }

        // Medições: resumo por tipo (o PDF traz também a tabela e o gráfico)
        if (report.measurements.isNotEmpty()) {
            sb.appendLine(context.getString(R.string.report_text_section_measurements))
            measurementSummaryLines(context, report.measurements).forEach { (isTitle, line) ->
                sb.appendLine(if (isTitle) "_${line}_" else "  $line")
            }
            sb.appendLine("  " + context.getString(R.string.measure_disclaimer))
            sb.appendLine()
        }

        // Peso
        if (report.weightRecords.isNotEmpty()) {
            sb.appendLine(context.getString(R.string.report_text_section_weights))
            report.weightRecords.takeLast(5).forEach { w ->
                sb.appendLine("• ${dateFmt.format(Date(w.date))}: ${com.meucuidado.ui.utils.formatKg(w.weightKg)} kg${if (!w.notes.isNullOrBlank()) " (${w.notes})" else ""}")
            }
            sb.appendLine()
        }

        // Fotos
        if (report.photos.isNotEmpty()) {
            val photosByDay = report.photos.groupBy { dateFmt.format(Date(it.entryDate)) }
            sb.appendLine(context.getString(R.string.report_text_section_photos))
            photosByDay.forEach { (date, photos) ->
                val n = photos.size
                val count = context.resources.getQuantityString(R.plurals.report_photo_count, n, n)
                sb.appendLine("  " + context.getString(R.string.report_photo_line, date, count))
            }
            sb.appendLine()
        }

        sb.appendLine(context.getString(R.string.report_footer_generated))
        sb.appendLine(context.getString(R.string.report_footer_disclaimer))
        sb.appendLine(context.getString(R.string.report_footer_not_substitute))

        return sb.toString()
    }

    // ─── PDF ─────────────────────────────────────────────────────────────────

    // Gera um PDF A4 e salva no cache do app, retornando o File.
    // O chamador usará FileProvider para transformar esse File em Uri compartilhável.
    fun generatePdf(context: Context, report: PetReport): File {
        // PdfDocument é a classe nativa do Android para criar PDFs
        val doc = PdfDocument()

        // Dimensões A4 em "pontos" (1 ponto = 1/72 de polegada, padrão PDF)
        val pageW = 595
        val pageH = 842
        val ml    = 40f   // margem esquerda
        val mr    = 40f   // margem direita
        val usable = pageW - ml - mr  // largura útil

        // Objetos Paint definem a aparência de cada tipo de texto
        val paintTitle = Paint().apply {
            textSize  = 18f
            typeface  = Typeface.DEFAULT_BOLD
            color     = Color.parseColor("#5B3D99")  // Lilás escuro do app
        }
        val paintHead = Paint().apply {
            textSize  = 13f
            typeface  = Typeface.DEFAULT_BOLD
            color     = Color.parseColor("#3F2A70")
        }
        val paintBody = Paint().apply {
            textSize = 11f
            color    = Color.BLACK
        }
        val paintSmall = Paint().apply {
            textSize = 9f
            color    = Color.DKGRAY
        }
        val paintLine = Paint().apply {
            strokeWidth = 0.5f
            color       = Color.LTGRAY
            style       = Paint.Style.STROKE
        }

        // Estado mutável do canvas — avançamos y a cada linha desenhada
        var pageNum = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create()
        var page    = doc.startPage(pageInfo)
        var canvas  = page.canvas
        var y       = ml

        // Encerra a página atual e começa uma nova quando o y chegar perto do final
        fun breakPageIfNeeded(need: Float) {
            if (y + need > pageH - ml) {
                doc.finishPage(page)
                pageNum++
                pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create()
                page     = doc.startPage(pageInfo)
                canvas   = page.canvas
                y        = ml
            }
        }

        // Desenha texto com quebra de linha automática — textos longos não passam da borda
        fun text(txt: String, paint: Paint, indent: Float = 0f) {
            val maxWidth = usable - indent
            val lh = paint.textSize * 1.45f
            val words = txt.split(" ")
            var line = ""
            for (word in words) {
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

        // Desenha separador horizontal + título de seção
        fun section(title: String) {
            breakPageIfNeeded(28f)
            y += 8f
            canvas.drawLine(ml, y, pageW - mr, y, paintLine)
            y += 5f
            text(title, paintHead)
        }

        // ── Cabeçalho ────────────────────────────────────────────────────────
        val (pdfStart, pdfEnd) = actualDataPeriod(report)
        val pdfPeriod = if (dateFmt.format(Date(pdfStart)) == dateFmt.format(Date(pdfEnd)))
            dateFmt.format(Date(pdfStart))
        else context.getString(R.string.report_date_range, dateFmt.format(Date(pdfStart)), dateFmt.format(Date(pdfEnd)))

        text(context.getString(R.string.report_pdf_title, report.pet.name), paintTitle)
        text(context.getString(R.string.report_period, pdfPeriod), paintSmall)
        y += 4f

        // ── Pet ──────────────────────────────────────────────────────────────
        section(context.getString(R.string.report_section_pet))
        val pet          = report.pet
        val speciesLabelPdf = speciesLabel(context, pet.species, pet.customSpecies)
        val sexLabel     = sexLabel(context, pet.sex)
        text(context.getString(R.string.report_name_species_weight, pet.name, speciesLabelPdf, pet.weightKg.toString()), paintBody)
        val breedSex = buildString {
            if (!pet.breed.isNullOrBlank()) append(context.getString(R.string.report_breed, pet.breed) + "   ")
            append(context.getString(R.string.report_sex, sexLabel))
            if (pet.isNeutered) append(" " + context.getString(R.string.report_neutered))
        }
        text(breedSex, paintBody)
        pet.birthDate?.let { text(context.getString(R.string.report_age, calculateAge(context, it)), paintBody) }

        // ── Medicamentos ─────────────────────────────────────────────────────
        section(context.getString(R.string.report_section_meds))
        if (report.activeMedications.isEmpty()) {
            text(context.getString(R.string.report_no_active_meds), paintBody)
        } else {
            val timeFmtPdf = SimpleDateFormat("dd/MM HH:mm", Locale.forLanguageTag("pt-BR"))
            report.activeMedications.forEach { med ->
                text("• " + context.getString(R.string.report_medication_line_pdf, med.name, med.dose, med.doseUnit), paintBody)
                val freq = if (med.frequencyType == "INTERVAL")
                    context.getString(R.string.report_every_hours, med.frequencyHours)
                else
                    context.getString(R.string.report_schedule_times, med.fixedTimes?.cleanJson() ?: "")
                val periodLabel = if (med.isContinuous)
                    context.getString(R.string.report_since, dateFmt.format(Date(med.startDate)))
                else if (med.endDate != null)
                    context.getString(R.string.report_date_range, dateFmt.format(Date(med.startDate)), dateFmt.format(Date(med.endDate)))
                else
                    context.getString(R.string.report_starting_on, dateFmt.format(Date(med.startDate)))
                text("$freq · $periodLabel", paintSmall, 12f)
                if (!med.observations.isNullOrBlank()) text(context.getString(R.string.report_obs, med.observations), paintSmall, 12f)
                val logsThisMed = report.medicationLogs
                    .filter { it.medicationId == med.id }
                    .sortedBy { it.scheduledAt }
                if (logsThisMed.isNotEmpty()) {
                    text(context.getString(R.string.report_administrations), paintSmall, 12f)
                    logsThisMed.forEach { log ->
                        val statusLabel = medicationStatusLabel(context, log.status.orEmpty())
                        text(context.getString(R.string.report_admin_line, timeFmtPdf.format(Date(log.scheduledAt)), statusLabel), paintSmall, 24f)
                    }
                }
            }
        }

        // ── Alimentação ───────────────────────────────────────────────────────
        section(context.getString(R.string.report_section_meals))
        if (report.mealPlans.isEmpty()) {
            text(context.getString(R.string.report_no_meal_plan), paintBody)
        } else {
            report.mealPlans.forEach { plan ->
                val unitForPlan = report.meals.firstOrNull { it.mealPlanId == plan.id }?.quantityUnit ?: "g"
                val qty = plan.dailyQuantityGrams?.let { "   " + context.getString(R.string.report_daily_quantity, it.toInt(), unitForPlan) } ?: ""
                text("• ${foodTypeLabel(context, plan.foodType)}$qty", paintBody)
                if (!plan.foodDetails.isNullOrBlank()) text(context.getString(R.string.report_food_details, plan.foodDetails), paintSmall, 12f)
                if (!plan.restrictions.isNullOrBlank()) text(context.getString(R.string.report_restrictions, plan.restrictions), paintSmall, 12f)
            }
        }
        if (report.mealLogs.isEmpty() && report.sporadicLogs.isEmpty()) {
            text(context.getString(R.string.report_no_meals), paintSmall)
        } else {
            val mealsById = report.meals.associateBy { it.id }
            if (report.mealLogs.isNotEmpty()) {
                report.mealLogs
                    .sortedBy { it.date }
                    .groupBy { dateFmt.format(Date(it.date)) }
                    .forEach { (date, logs) ->
                        val unit = logs.firstOrNull()?.let { mealsById[it.mealId]?.quantityUnit } ?: "g"
                        val total = logs.sumOf { log ->
                            (mealsById[log.mealId]?.quantityGrams ?: 0.0) * log.eatenPercentage / 100.0
                        }
                        text(context.getString(R.string.report_meal_day_line, date, total.toInt(), unit), paintSmall, 12f)
                    }
            }
            if (report.sporadicLogs.isNotEmpty()) {
                text(context.getString(R.string.report_extras), paintSmall)
                report.sporadicLogs
                    .sortedBy { it.registeredAt }
                    .groupBy { dateFmt.format(Date(it.registeredAt)) }
                    .forEach { (date, logs) ->
                        val byUnit = logs
                            .filter { it.amountGrams != null }
                            .groupBy { it.amountUnit }
                            .mapValues { (_, e) -> e.sumOf { it.amountGrams ?: 0.0 } }
                        val amounts = byUnit.entries.joinToString(" + ") { (u, v) -> "${v.toInt()}$u" }
                        val extra = if (amounts.isNotBlank()) " " + context.getString(R.string.report_extra_amounts, amounts) else ""
                        val count = context.resources.getQuantityString(R.plurals.report_extra_count, logs.size, logs.size)
                        text(context.getString(R.string.report_extra_day_line, date, count, extra), paintSmall, 12f)
                    }
            }
        }

        // ── Hidratação ────────────────────────────────────────────────────────
        section(context.getString(R.string.report_section_water))
        if (report.waterLogs.isEmpty()) {
            text(context.getString(R.string.report_no_water), paintBody)
        } else {
            val byDay = report.waterLogs
                .sortedBy { it.registeredAt }
                .groupBy { dateFmt.format(Date(it.registeredAt)) }
            byDay.forEach { (date, logs) ->
                text("$date — ${com.meucuidado.ui.utils.WaterUnits.formatLiters(logs.sumOf { it.amountMl })} L", paintSmall, 12f)
            }
            val totalMl = report.waterLogs.sumOf { it.amountMl }
            text(context.getString(R.string.report_water_total, com.meucuidado.ui.utils.WaterUnits.formatLiters(totalMl)), paintBody)
        }

        // ── Diário de saúde ───────────────────────────────────────────────────
        section(context.getString(R.string.report_section_health, report.healthEntries.size))
        if (report.healthEntries.isEmpty()) {
            text(context.getString(R.string.report_no_health), paintBody)
        } else {
            report.healthEntries.forEach { entry ->
                text(dateFmt.format(Date(entry.registeredAt)), paintBody)
                entry.behavior?.let    { text(context.getString(R.string.report_behavior, behaviorLabel(context, it)), paintSmall, 12f) }
                entry.fecesStatus?.let { text(context.getString(R.string.report_feces, fecesLabel(context, it)), paintSmall, 12f) }
                entry.urineStatus?.let { text(context.getString(R.string.report_urine, urineLabel(context, it)), paintSmall, 12f) }
                entry.vomitCount?.let  { if (it > 0) text(context.getString(R.string.report_vomits, it), paintSmall, 12f) }
                entry.painSigns?.let   { if (it != "NONE") text(context.getString(R.string.report_pain_pdf, painLabel(context, it)), paintSmall, 12f) }
                if (!entry.observations.isNullOrBlank()) text(context.getString(R.string.report_obs, entry.observations), paintSmall, 12f)
                y += 3f
            }
        }

        // ── Vacinas e Vermífugos ──────────────────────────────────────────────
        if (report.lastVaccineDoses.isNotEmpty()) {
            section(context.getString(R.string.report_section_vaccines))
            EventTypes.displayOrder.forEach { type ->
                val items = report.lastVaccineDoses.filter { (if (it.type in EventTypes.displayOrder) it.type else EventTypes.OTHER) == type }
                if (items.isNotEmpty()) {
                    text(context.getString(EventTypes.sectionLabel(type)) + ":", paintBody)
                    items.forEach { v ->
                        val date = v.administeredAt?.let { dateFmt.format(Date(it)) } ?: "—"
                        val next = v.nextDueDate?.let { "   " + context.getString(R.string.report_next_due, dateFmt.format(Date(it))) } ?: ""
                        text("• " + context.getString(R.string.report_vaccine_line, v.name, date, next), paintSmall, 12f)
                        if (!v.notes.isNullOrBlank()) text(context.getString(R.string.report_obs, v.notes), paintSmall, 24f)
                    }
                }
            }
        }

        // ── Medições (glicemia, pressão, batimentos): resumo, gráfico e tabela por tipo ─────
        if (report.measurements.isNotEmpty()) {
            section(context.getString(R.string.report_section_measurements))
            text(context.getString(R.string.measure_disclaimer), paintSmall)
            val dtFmt = SimpleDateFormat("dd/MM HH:mm", Locale.forLanguageTag("pt-BR"))
            val chartH = 130f
            MeasurementType.entries.forEach { type ->
                val list = report.measurements.filter { it.type == type.code }.sortedBy { it.measuredAt }
                if (list.isEmpty()) return@forEach
                y += 4f
                // Título + resumo + gráfico ficam juntos na mesma página
                breakPageIfNeeded(chartH + 90f)
                measurementSummaryLines(context, list).forEach { (isTitle, line) ->
                    if (isTitle) text(line, paintHead) else text(line, paintBody, 12f)
                }
                y += 4f
                drawMeasurementChart(context, canvas, ml, y, usable, chartH, type, list)
                y += chartH + 10f
                list.forEach { r ->
                    val extras = MeasurementFormat.extras(context, r).joinToString(" · ")
                    val value = MeasurementFormat.valueText(context, r) + if (extras.isNotEmpty()) " · $extras" else ""
                    val status = context.getString(MeasurementFormat.statusOf(r).labelRes)
                    text("• " + context.getString(R.string.report_meas_line, dtFmt.format(Date(r.measuredAt)), value, status), paintSmall, 12f)
                    if (!r.notes.isNullOrBlank()) text(context.getString(R.string.report_obs, r.notes), paintSmall, 24f)
                }
            }
        }

        // ── Histórico de peso ─────────────────────────────────────────────────
        if (report.weightRecords.isNotEmpty()) {
            section(context.getString(R.string.report_section_weights))
            report.weightRecords.forEach { w ->
                val note = if (!w.notes.isNullOrBlank()) "  (${w.notes})" else ""
                text("• ${dateFmt.format(Date(w.date))}: ${com.meucuidado.ui.utils.formatKg(w.weightKg)} kg$note", paintBody)
            }
        }

        // ── Fotos ────────────────────────────────────────────────────────────
        if (report.photos.isNotEmpty()) {
            val timeFmtPdf = SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("pt-BR"))
            section(context.getString(R.string.report_section_photos))
            val photosByDay = report.photos.groupBy { timeFmtPdf.format(Date(it.entryDate)) }
            photosByDay.forEach { (date, photos) ->
                val n = photos.size
                val count = context.resources.getQuantityString(R.plurals.report_photo_count, n, n)
                text("• " + context.getString(R.string.report_photo_line, date, count), paintBody)
            }
        }

        // ── Rodapé ────────────────────────────────────────────────────────────
        breakPageIfNeeded(50f)
        y += 14f
        canvas.drawLine(ml, y, pageW - mr, y, paintLine)
        y += 6f
        text(context.getString(R.string.report_pdf_footer_generated), paintSmall)
        text(context.getString(R.string.report_pdf_footer_disclaimer), paintSmall)
        text(context.getString(R.string.report_pdf_footer_not_substitute), paintSmall)

        doc.finishPage(page)

        // Salva o PDF na pasta /cache/relatorios/ — exposta pelo FileProvider
        val dir  = File(context.cacheDir, "relatorios").also { it.mkdirs() }
        val safe = report.pet.name.lowercase(Locale.getDefault()).replace(Regex("[^a-z0-9]"), "_")
        val file = File(dir, "relatorio_$safe.pdf")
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
                MeasurementFormat.valueText(context, lowest),
                MeasurementFormat.valueText(context, highest)
            )
            out += false to if (outOfRange == 0) context.getString(R.string.report_meas_all_in_range)
                            else context.getString(R.string.report_meas_out_of_range, outOfRange, list.size)
        }
        return out
    }

    // Gráfico de linhas simples desenhado direto no canvas do PDF.
    // Pressão tem 2 séries (máxima em lilás, mínima em verde); as demais, 1.
    private fun drawMeasurementChart(
        context: Context, canvas: Canvas, x: Float, y: Float, w: Float, h: Float,
        type: MeasurementType, list: List<MeasurementEntity>
    ) {
        val series = buildList {
            add(list.map { it.measuredAt to it.value })
            if (type == MeasurementType.PRESSURE) add(list.map { it.measuredAt to (it.value2 ?: 0) })
        }
        val colors = listOf(Color.parseColor("#5B3D99"), Color.parseColor("#2E7D32"))

        val allValues = series.flatten().map { it.second }
        val lo = (((allValues.min() - 10) / 10) * 10).coerceAtLeast(0)
        // 2 intervalos de múltiplo de 10 (rótulos redondos: ex. 70, 110, 150)
        val span = ((allValues.max() + 10 - lo + 19) / 20 * 20).coerceAtLeast(20)
        val hi = lo + span

        val left = x + 30f
        val right = x + w - 6f
        val top = y + 8f
        val bottom = y + h - 16f
        val t0 = list.first().measuredAt
        val t1 = list.last().measuredAt

        fun px(t: Long) = if (t1 == t0) (left + right) / 2f else left + (right - left) * (t - t0).toFloat() / (t1 - t0).toFloat()
        fun py(v: Int) = bottom - (bottom - top) * (v - lo).toFloat() / (hi - lo).toFloat()

        val grid = Paint().apply { color = Color.LTGRAY; strokeWidth = 0.5f; style = Paint.Style.STROKE }
        val label = Paint().apply { color = Color.DKGRAY; textSize = 8f }
        for (i in 0..2) {
            val v = lo + (hi - lo) * i / 2
            val gy = py(v)
            canvas.drawLine(left, gy, right, gy, grid)
            canvas.drawText(v.toString(), x, gy + 3f, label)
        }

        series.forEachIndexed { idx, points ->
            val line = Paint().apply {
                color = colors[idx]; strokeWidth = 1.6f; style = Paint.Style.STROKE; isAntiAlias = true
            }
            val dot = Paint().apply { color = colors[idx]; style = Paint.Style.FILL; isAntiAlias = true }
            val path = Path()
            points.forEachIndexed { i, (t, v) ->
                if (i == 0) path.moveTo(px(t), py(v)) else path.lineTo(px(t), py(v))
            }
            canvas.drawPath(path, line)
            points.forEach { (t, v) -> canvas.drawCircle(px(t), py(v), 2.4f, dot) }
        }

        // Datas do primeiro e do último ponto
        val first = dateFmt.format(Date(t0))
        val lastLabel = dateFmt.format(Date(t1))
        canvas.drawText(first, left, y + h - 3f, label)
        if (lastLabel != first) canvas.drawText(lastLabel, right - label.measureText(lastLabel), y + h - 3f, label)

        if (type == MeasurementType.PRESSURE) {
            val legend = context.getString(R.string.report_meas_chart_legend_pressure)
            canvas.drawText(legend, right - label.measureText(legend), y + 6f, label)
        }
    }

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
    private fun actualDataPeriod(report: PetReport): Pair<Long, Long> {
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
