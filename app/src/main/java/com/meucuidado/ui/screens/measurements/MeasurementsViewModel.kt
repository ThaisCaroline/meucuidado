package com.meucuidado.ui.screens.measurements

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meucuidado.data.db.entity.MeasurementEntity
import com.meucuidado.data.db.entity.MeasurementReminderEntity
import com.meucuidado.data.repository.MeasurementRepository
import com.meucuidado.domain.GlucoseContext
import com.meucuidado.domain.MeasurementLimits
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
    val isLoading: Boolean = true
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MeasurementsViewModel @Inject constructor(
    private val repository: MeasurementRepository
) : ViewModel() {

    private val petId = MutableStateFlow(-1L)
    private val type = MutableStateFlow(MeasurementType.GLUCOSE)

    fun load(id: Long) { petId.value = id }
    fun selectType(t: MeasurementType) { type.value = t }

    val state: StateFlow<MeasurementsUiState> = combine(petId, type) { p, t -> p to t }
        .flatMapLatest { (p, t) ->
            combine(
                repository.getByType(p, t.code),
                repository.getReminders(p, t.code)
            ) { records, reminders ->
                MeasurementsUiState(type = t, records = records, reminders = reminders, isLoading = false)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MeasurementsUiState())

    // Validação no servidor da regra (a tela já filtra a digitação, mas não é a única barreira)
    fun addMeasurement(
        t: MeasurementType,
        value: Int?,
        value2: Int?,
        pulse: Int?,
        glucoseContext: GlucoseContext,
        notes: String
    ): Boolean {
        val pid = petId.value
        if (pid <= 0 || value == null) return false
        val ok = when (t) {
            MeasurementType.GLUCOSE ->
                value in MeasurementLimits.GLUCOSE_MIN..MeasurementLimits.GLUCOSE_MAX
            MeasurementType.PRESSURE ->
                value in MeasurementLimits.SYSTOLIC_MIN..MeasurementLimits.SYSTOLIC_MAX &&
                    value2 != null && value2 in MeasurementLimits.DIASTOLIC_MIN..MeasurementLimits.DIASTOLIC_MAX &&
                    value2 < value &&
                    (pulse == null || pulse in MeasurementLimits.HEART_MIN..MeasurementLimits.HEART_MAX)
            MeasurementType.HEART_RATE ->
                value in MeasurementLimits.HEART_MIN..MeasurementLimits.HEART_MAX
        }
        if (!ok) return false

        viewModelScope.launch {
            repository.save(
                MeasurementEntity(
                    petId = pid,
                    type = t.code,
                    measuredAt = System.currentTimeMillis(),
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
        val pid = petId.value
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
