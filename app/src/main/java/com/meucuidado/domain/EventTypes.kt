package com.meucuidado.domain

import androidx.annotation.StringRes
import com.meucuidado.R

// Tipos de evento (tabela "vaccines", coluna type). O usuário escolhe Consulta, Exame ou Outro.
// VACCINE e DEWORMER são tipos ANTIGOS: continuam válidos para registros que já existam, mas
// não aparecem mais para escolha.
object EventTypes {
    const val APPOINTMENT = "APPOINTMENT"
    const val EXAM        = "EXAM"
    const val OTHER       = "OTHER"
    const val VACCINE     = "VACCINE"    // legado
    const val DEWORMER    = "DEWORMER"   // legado

    val selectable   = listOf(APPOINTMENT, EXAM, OTHER)
    val displayOrder = listOf(APPOINTMENT, EXAM, OTHER, VACCINE, DEWORMER)

    @StringRes fun chipLabel(type: String): Int = when (type) {
        APPOINTMENT -> R.string.vaccine_type_appointment
        EXAM        -> R.string.vaccine_type_exam
        VACCINE     -> R.string.vaccine_type_vaccine
        DEWORMER    -> R.string.vaccine_type_dewormer
        else        -> R.string.vaccine_type_other
    }

    // Título do grupo na lista e no relatório (plural)
    @StringRes fun sectionLabel(type: String): Int = when (type) {
        APPOINTMENT -> R.string.event_section_appointment
        EXAM        -> R.string.event_section_exam
        VACCINE     -> R.string.vaccine_section_vaccines
        DEWORMER    -> R.string.vaccine_section_dewormers
        else        -> R.string.event_section_other
    }

    // Exemplo mostrado no campo "Nome do evento"
    @StringRes fun nameHint(type: String): Int = when (type) {
        APPOINTMENT -> R.string.event_name_hint_appointment
        EXAM        -> R.string.event_name_hint_exam
        VACCINE     -> R.string.vaccine_name_vaccine_hint
        DEWORMER    -> R.string.vaccine_name_dewormer_hint
        else        -> R.string.event_name_hint_other
    }

    // Tipo por extenso dentro da notificação ("Lembrete de consulta — Cardiologista")
    @StringRes fun notifLabel(type: String): Int = when (type) {
        APPOINTMENT -> R.string.notif_event_type_appointment
        EXAM        -> R.string.notif_event_type_exam
        VACCINE     -> R.string.notif_vaccine_type_vaccine
        DEWORMER    -> R.string.notif_vaccine_type_dewormer
        else        -> R.string.notif_event_type_other
    }
}
