package com.meucuidado.ui.screens.measurements

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meucuidado.data.db.entity.MeasurementEntity
import com.meucuidado.data.db.entity.MeasurementReminderEntity
import com.meucuidado.data.repository.MeasurementRepository
import com.meucuidado.domain.GlucoseContext
import com.meucuidado.domain.HistoryWindow
import com.meucuidado.domain.MeasurementLimits
import com.meucuidado.domain.MeasurementRules
import com.meucuidado.domain.MeasurementType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MeasurementsUiState(
    val type: MeasurementType = MeasurementType.GLUCOSE,
    val records: List<MeasurementEntity> = emptyList(),   // cronológico (mais antigo primeiro)
    val reminders: List<MeasurementReminderEntity> = emptyList(),
    val hasOlder: Boolean = false,                         // existem medições além da janela de 12 meses
    val isLoading: Boolean = true
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MeasurementsViewModel @Inject constructor(
    private val repository: MeasurementRepository
) : ViewModel() {

    private val profileId = MutableStateFlow(-1L)
    private val type = MutableStateFlow(MeasurementType.GLUCOSE)

    fun load(id: Long) { profileId.value = id }
    fun selectType(t: MeasurementType) { type.value = t }

    val state: StateFlow<MeasurementsUiState> = combine(profileId, type) { p, t -> p to t }
        .flatMapLatest { (p, t) ->
            // Janela de 12 meses (lista, gráfico e médias do app); o que é mais antigo fica no banco e nos relatórios
            val cutoff = HistoryWindow.cutoff()
            combine(
                repository.getRecent(p, t.code, cutoff),
                repository.getReminders(p, t.code),
                repository.countBefore(p, t.code, cutoff)
            ) { records, reminders, olderCount ->
                MeasurementsUiState(type = t, records = records, reminders = reminders, hasOlder = olderCount > 0, isLoading = false)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MeasurementsUiState())

    // Validação no servidor da regra (a tela já filtra a digitação, mas não é a única barreira)
    fun saveMeasurement(
        t: MeasurementType,
        value: Int?,
        value2: Int?,
        pulse: Int?,
        glucoseContext: GlucoseContext,
        notes: String,
        measuredAt: Long,
        existing: MeasurementEntity? = null
    ): Boolean {
        val pid = profileId.value
        if (pid <= 0 || value == null) return false
        if (!MeasurementRules.isValid(t, value, value2, pulse)) return false
        if (measuredAt > System.currentTimeMillis() + 60_000L) return false

        viewModelScope.launch {
            repository.save(
                MeasurementEntity(
                    id = existing?.id ?: 0,
                    reminderId = existing?.reminderId,
                    profileId = pid,
                    type = t.code,
                    measuredAt = measuredAt,
                    value = value,
                    value2 = if (t == MeasurementType.PRESSURE) value2 else null,
                    pulse = if (t == MeasurementType.PRESSURE) pulse else null,
                    context = if (t == MeasurementType.GLUCOSE) glucoseContext.code else null,
                    notes = notes.trim().take(MeasurementLimits.NOTES_MAX).ifBlank { null }
                )
            )
        }
        return true
    }

    fun deleteMeasurement(id: Long) {
        viewModelScope.launch { repository.delete(id) }
    }

    // ─── Lembretes ──────────────────────────────────────────────────────────

    // Aceita "7:5"/"07:05"; devolve "HH:mm" ou null se inválido
    private fun normalizeTime(raw: String): String? {
        val m = Regex("""^(\d{1,2}):(\d{1,2})$""").matchEntire(raw.trim()) ?: return null
        val h = m.groupValues[1].toInt()
        val min = m.groupValues[2].toInt()
        if (h !in 0..23 || min !in 0..59) return null
        return "%02d:%02d".format(h, min)
    }

    fun addReminder(rawTime: String): Boolean {
        val time = normalizeTime(rawTime) ?: return false
        val pid = profileId.value
        if (pid <= 0) return false
        // Não duplica o mesmo horário para o mesmo tipo
        if (state.value.reminders.any { it.timeOfDay == time }) return true
        viewModelScope.launch { repository.addReminder(pid, type.value.code, time) }
        return true
    }

    fun setReminderEnabled(reminder: MeasurementReminderEntity, enabled: Boolean) {
        viewModelScope.launch { repository.setReminderEnabled(reminder, enabled) }
    }

    fun deleteReminder(id: Long) {
        viewModelScope.launch { repository.deleteReminder(id) }
    }
}
