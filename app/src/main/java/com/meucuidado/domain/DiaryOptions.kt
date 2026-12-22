package com.meucuidado.domain

import android.content.Context
import androidx.annotation.StringRes
import com.meucuidado.R
import com.meucuidado.data.db.entity.HealthEntryEntity

// Opções do diário de saúde: como se sentiu, sintomas e sono.
enum class Mood(val code: String, val emoji: String, @StringRes val labelRes: Int) {
    GREAT("GREAT", "😄", R.string.diary_mood_great),
    GOOD("GOOD", "🙂", R.string.diary_mood_good),
    FAIR("FAIR", "😐", R.string.diary_mood_fair),
    BAD("BAD", "🙁", R.string.diary_mood_bad),
    VERY_BAD("VERY_BAD", "😣", R.string.diary_mood_very_bad);

    companion object {
        fun fromCode(code: String?): Mood? = entries.firstOrNull { it.code == code }
    }
}

enum class Symptom(val code: String, @StringRes val labelRes: Int) {
    HEADACHE("HEADACHE", R.string.diary_sym_headache),
    FEVER("FEVER", R.string.diary_sym_fever),
    DIZZINESS("DIZZINESS", R.string.diary_sym_dizziness),
    NAUSEA("NAUSEA", R.string.diary_sym_nausea),
    FATIGUE("FATIGUE", R.string.diary_sym_fatigue),
    BODY_ACHE("BODY_ACHE", R.string.diary_sym_body_ache),
    COUGH("COUGH", R.string.diary_sym_cough),
    SHORT_BREATH("SHORT_BREATH", R.string.diary_sym_short_breath),
    STOMACH_ACHE("STOMACH_ACHE", R.string.diary_sym_stomach_ache),
    SWELLING("SWELLING", R.string.diary_sym_swelling);

    companion object {
        fun fromCodes(csv: String?): List<Symptom> =
            csv.orEmpty().split(",").mapNotNull { c -> entries.firstOrNull { it.code == c.trim() } }
    }
}

object DiaryOptions {
    const val SLEEP_MAX = 24.0

    fun encodeSymptoms(set: Set<String>): String? =
        Symptom.entries.filter { it.code in set }.joinToString(",") { it.code }.ifBlank { null }

    fun moodText(context: Context, code: String?): String? =
        Mood.fromCode(code)?.let { "${it.emoji} ${context.getString(it.labelRes)}" }

    fun symptomsText(context: Context, csv: String?): String? =
        Symptom.fromCodes(csv).takeIf { it.isNotEmpty() }?.joinToString(", ") { context.getString(it.labelRes) }

    // 7.0 -> "7", 7.5 -> "7,5"
    fun sleepText(hours: Double?): String? = hours?.let {
        if (it % 1.0 == 0.0) it.toLong().toString() else "%.1f".format(java.util.Locale.getDefault(), it)
    }

    // Resumo curto de uma entrada (humor, sintomas, sono e observação), para listas e relatório
    fun summary(context: Context, e: HealthEntryEntity): List<String> = buildList {
        moodText(context, e.mood)?.let { add(context.getString(R.string.health_mood_prefix, it)) }
        symptomsText(context, e.symptoms)?.let { add(context.getString(R.string.health_symptoms_prefix, it)) }
        sleepText(e.sleepHours)?.let { add(context.getString(R.string.health_sleep_prefix, it)) }
    }
}
