package com.meucuidado.ui.screens.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.meucuidado.R
import com.meucuidado.data.db.entity.MeasurementEntity
import com.meucuidado.data.db.entity.MeasurementReminderEntity
import com.meucuidado.data.repository.MeasurementRepository
import com.meucuidado.domain.GlucoseContext
import com.meucuidado.domain.MeasurementFormat
import com.meucuidado.domain.MeasurementLimits
import com.meucuidado.domain.MeasurementRules
import com.meucuidado.domain.MeasurementType
import com.meucuidado.ui.screens.measurements.AddMeasurementDialog
import com.meucuidado.ui.screens.measurements.utcDayOf
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Job
import androidx.lifecycle.compose.LifecycleResumeEffect

// ── Medições de hoje: cada horário de "Lembretes para medir" vira um cartão (como as refeições) ──

// Um horário do dia e a medição que "cumpriu" esse horário (se já houver)
data class MeasureSlot(val reminder: MeasurementReminderEntity, val done: MeasurementEntity?)

data class TodayMeasuresState(
    val slots: List<MeasureSlot> = emptyList(),
    val extras: List<MeasurementEntity> = emptyList()   // medições de hoje que não cumpriram nenhum horário
)

@HiltViewModel
class TodayMeasurementsViewModel @Inject constructor(
    private val repository: MeasurementRepository
) : ViewModel() {

    private val _state = MutableStateFlow(TodayMeasuresState())
    val state: StateFlow<TodayMeasuresState> = _state.asStateFlow()
    private var loadedFor: Pair<Long, Long>? = null   // perfil e dia carregados
    private var loadJob: Job? = null

    private companion object {
        // Uma medição feita até 90 min antes do horário já conta para ele (ex.: 06:40 para o lembrete das 07:00)
        const val LEAD_MS = 90 * 60_000L
    }

    fun load(profileId: Long) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val start = cal.timeInMillis
        val end = start + 24 * 3_600_000L - 1
        // Virou o dia com o app aberto: recarrega
        if (loadedFor == profileId to start) return
        loadedFor = profileId to start
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            combine(repository.getEnabledRemindersFor(profileId), repository.getForRange(profileId, start, end)) { reminders, measures ->
                val used = mutableSetOf<Long>()
                val sorted = reminders.sortedBy { it.timeOfDay }
                // 1) Medições registradas pelo cartão do horário (vínculo direto)
                val linked = sorted.associate { r ->
                    val m = measures.firstOrNull { it.reminderId == r.id }
                    m?.let { used += it.id }
                    r.id to m
                }
                // 2) Horários ainda abertos: medição do mesmo tipo feita pela aba Medições a partir de 90 min antes do horário
                val slots = sorted.map { r ->
                    val (h, m) = r.timeOfDay.split(":").let { (it.getOrNull(0)?.toIntOrNull() ?: 0) to (it.getOrNull(1)?.toIntOrNull() ?: 0) }
                    val slotMs = start + h * 3_600_000L + m * 60_000L
                    val match = linked[r.id] ?: measures.firstOrNull {
                        it.reminderId == null && it.type == r.type && it.id !in used && it.measuredAt >= slotMs - LEAD_MS
                    }?.also { used += it.id }
                    MeasureSlot(r, match)
                }
                TodayMeasuresState(slots, measures.filter { it.id !in used })
            }.collect { _state.value = it }
        }
    }

    fun save(profileId: Long, type: MeasurementType, value: Int?, value2: Int?, pulse: Int?, ctx: GlucoseContext, notes: String, measuredAt: Long, reminderId: Long? = null): Boolean {
        if (!MeasurementRules.isValid(type, value, value2, pulse)) return false
        if (measuredAt > System.currentTimeMillis() + 60_000L) return false
        val isToday = utcDayOf(measuredAt) == utcDayOf(System.currentTimeMillis())
        viewModelScope.launch {
            repository.save(
                MeasurementEntity(
                    profileId = profileId, type = type.code, measuredAt = measuredAt, reminderId = reminderId.takeIf { isToday },
                    value = value!!,
                    value2 = if (type == MeasurementType.PRESSURE) value2 else null,
                    pulse = if (type == MeasurementType.PRESSURE) pulse else null,
                    context = if (type == MeasurementType.GLUCOSE) ctx.code else null,
                    notes = notes.trim().take(MeasurementLimits.NOTES_MAX).ifBlank { null }
                )
            )
        }
        return true
    }

    fun delete(id: Long) { viewModelScope.launch { repository.delete(id) } }
}

@Composable
fun TodayMeasurementsSection(profileId: Long, viewModel: TodayMeasurementsViewModel = hiltViewModel()) {
    // A cada volta para a tela (inclusive no dia seguinte) confere se o dia mudou
    LifecycleResumeEffect(profileId) {
        viewModel.load(profileId)
        onPauseOrDispose { }
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.forLanguageTag("pt-BR")) }

    var showTypePicker by remember { mutableStateOf(false) }
    var dialogType by remember { mutableStateOf<MeasurementType?>(null) }
    var dialogReminderId by remember { mutableStateOf<Long?>(null) }   // horário que será cumprido ao salvar (null = avulsa)

    Text(
        stringResource(R.string.today_measures_section),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary
    )

    if (state.slots.isEmpty() && state.extras.isEmpty()) {
        Text(
            stringResource(R.string.today_no_measure_slots),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    state.slots.forEach { slot ->
        val type = MeasurementType.fromCode(slot.reminder.type)
        val done = slot.done
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = if (done != null) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceVariant
            ),
            onClick = { if (done == null) { dialogReminderId = slot.reminder.id; dialogType = type } }
        ) {
            Row(
                modifier = Modifier.padding(12.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(slot.reminder.timeOfDay, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text(stringResource(type.labelRes), style = MaterialTheme.typography.bodyMedium)
                    if (done != null) {
                        Text(
                            "${MeasurementFormat.valueText(context, done)} · ${stringResource(MeasurementFormat.statusOf(done).shortRes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    if (done != null) "✓" else stringResource(R.string.today_to_register),
                    style = if (done != null) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelMedium,
                    color = if (done != null) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    // Medições de hoje fora de horário (avulsas)
    state.extras.forEach { m ->
        val type = MeasurementType.fromCode(m.type)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Row(
                modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(timeFmt.format(Date(m.measuredAt)), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text("${stringResource(type.labelRes)}: ${MeasurementFormat.valueText(context, m)}", style = MaterialTheme.typography.bodyMedium)
                }
                IconButton(onClick = { viewModel.delete(m.id) }) {
                    Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.measure_delete_cd), tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    TextButton(onClick = { showTypePicker = true }) {
        Icon(Icons.Default.Add, contentDescription = null)
        Spacer(Modifier.width(4.dp))
        Text(stringResource(R.string.today_add_measure))
    }

    if (showTypePicker) {
        AlertDialog(
            onDismissRequest = { showTypePicker = false },
            title = { Text(stringResource(R.string.today_pick_measure_type)) },
            text = {
                Column {
                    MeasurementType.entries.forEach { t ->
                        TextButton(onClick = { showTypePicker = false; dialogReminderId = null; dialogType = t }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(t.labelRes))
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showTypePicker = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }

    dialogType?.let { type ->
        AddMeasurementDialog(
            type = type,
            onConfirm = { value, value2, pulse, ctx, notes, measuredAt ->
                if (viewModel.save(profileId, type, value, value2, pulse, ctx, notes, measuredAt, dialogReminderId)) dialogType = null
            },
            onDismiss = { dialogType = null }
        )
    }
}

