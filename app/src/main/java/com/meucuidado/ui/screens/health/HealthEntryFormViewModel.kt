package com.meucuidado.ui.screens.health

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meucuidado.data.db.entity.HealthEntryEntity
import com.meucuidado.domain.DiaryOptions
import com.meucuidado.domain.Symptom
import com.meucuidado.data.db.entity.HealthPhotoEntity
import com.meucuidado.data.repository.HealthPhotoRepository
import com.meucuidado.data.repository.HealthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

data class HealthEntryFormState(
    val behavior: String? = null,
    val fecesStatus: String? = null,
    val urineStatus: String? = null,
    val vomitCount: String = "",
    val mobility: String? = null,
    val painSigns: String? = null,
    val observations: String = "",
    val mood: String? = null,
    val symptoms: Set<String> = emptySet(),
    val sleepHours: String = "",
    val registeredAt: Long? = null,
    val photos: List<HealthPhotoEntity> = emptyList(),
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class HealthEntryFormViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val healthRepository: HealthRepository,
    private val photoRepository: HealthPhotoRepository
) : ViewModel() {

    private val _state = MutableStateFlow(HealthEntryFormState())
    val state: StateFlow<HealthEntryFormState> = _state.asStateFlow()

    private var currentProfileId: Long = 0
    private var currentEntryDate: Long = todayStartOfDay()

    // A tela chama de novo ao girar o aparelho: recarregar apagaria o que ainda não foi salvo
    private var formLoaded = false

    fun loadEntry(profileId: Long, entryId: Long?) {
        if (formLoaded) return
        formLoaded = true
        currentProfileId = profileId
        if (entryId == null) {
            currentEntryDate = todayStartOfDay()
            observePhotos()
            return
        }
        viewModelScope.launch {
            val entries = healthRepository.getAllEntries(profileId).first()
            val entry = entries.find { it.id == entryId } ?: return@launch
            currentEntryDate = startOfDay(entry.registeredAt)
            _state.update {
                it.copy(
                    behavior    = entry.behavior,
                    fecesStatus = entry.fecesStatus,
                    urineStatus = entry.urineStatus,
                    vomitCount  = entry.vomitCount?.toString() ?: "",
                    mobility    = entry.mobility,
                    painSigns   = entry.painSigns,
                    observations = entry.observations ?: "",
                    mood         = entry.mood,
                    symptoms     = Symptom.fromCodes(entry.symptoms).map { s -> s.code }.toSet(),
                    sleepHours   = DiaryOptions.sleepText(entry.sleepHours)?.replace(",", ".") ?: "",
                    registeredAt = entry.registeredAt,
                )
            }
            observePhotos()
        }
    }

    private fun observePhotos() {
        viewModelScope.launch {
            photoRepository.observeForDay(currentProfileId, currentEntryDate).collect { photos ->
                _state.update { it.copy(photos = photos) }
            }
        }
    }

    fun addPhoto(uri: Uri) {
        viewModelScope.launch {
            try {
                photoRepository.savePhoto(currentProfileId, currentEntryDate, uri)
            } catch (e: Exception) {
                _state.update { it.copy(error = context.getString(com.meucuidado.R.string.error_save_photo_detail, e.message ?: "")) }
            }
        }
    }

    fun deletePhoto(photo: HealthPhotoEntity) {
        viewModelScope.launch {
            try {
                photoRepository.deletePhoto(photo)
            } catch (e: Exception) {
                _state.update { it.copy(error = context.getString(com.meucuidado.R.string.error_delete_photo_detail, e.message ?: "")) }
            }
        }
    }

    fun updateBehavior(value: String?)    = _state.update { it.copy(behavior = value) }
    fun updateFeces(value: String?)       = _state.update { it.copy(fecesStatus = value) }
    fun updateUrine(value: String?)       = _state.update { it.copy(urineStatus = value) }
    fun updateVomitCount(value: String)   = _state.update { it.copy(vomitCount = value) }
    fun updateMobility(value: String?)    = _state.update { it.copy(mobility = value) }
    fun updatePainSigns(value: String?)   = _state.update { it.copy(painSigns = value) }
    fun updateObservations(value: String) = _state.update { it.copy(observations = value.take(500)) }
    fun updateMood(value: String?)        = _state.update { it.copy(mood = value) }
    fun toggleSymptom(code: String)       = _state.update { it.copy(symptoms = if (code in it.symptoms) it.symptoms - code else it.symptoms + code) }

    // Horas de sono: só dígitos e um separador decimal, no máximo 4 caracteres (ex.: 7, 6.5, 10)
    fun updateSleep(raw: String) {
        val sb = StringBuilder()
        var sep = false
        for (c in raw) {
            when {
                c.isDigit() -> sb.append(c)
                (c == '.' || c == ',') && !sep && sb.isNotEmpty() -> { sb.append('.'); sep = true }
            }
        }
        _state.update { it.copy(sleepHours = sb.toString().take(4)) }
    }

    fun save(profileId: Long, entryId: Long?) {
        val s = _state.value

        val hasAnyData = s.behavior != null || s.fecesStatus != null ||
            s.urineStatus != null || s.vomitCount.isNotBlank() ||
            s.mobility != null || s.painSigns != null ||
            s.observations.isNotBlank() || s.photos.isNotEmpty() ||
            s.mood != null || s.symptoms.isNotEmpty() || s.sleepHours.isNotBlank()

        if (!hasAnyData) {
            _state.update { it.copy(error = context.getString(com.meucuidado.R.string.form_health_fill_one)) }
            return
        }
        if (s.vomitCount.isNotBlank()) {
            val count = s.vomitCount.toIntOrNull()
            if (count == null || count < 0) {
                _state.update { it.copy(error = context.getString(com.meucuidado.R.string.form_health_vomit_invalid)) }
                return
            }
            if (count > 100) {
                _state.update { it.copy(error = context.getString(com.meucuidado.R.string.form_health_vomit_too_high)) }
                return
            }
        }
        if (s.sleepHours.isNotBlank()) {
            val h = s.sleepHours.toDoubleOrNull()
            if (h == null || h < 0.0 || h > DiaryOptions.SLEEP_MAX) {
                _state.update { it.copy(error = context.getString(com.meucuidado.R.string.health_entry_sleep_invalid)) }
                return
            }
        }
        if (s.observations.length > 2000) {
            _state.update { it.copy(error = context.getString(com.meucuidado.R.string.form_health_notes_too_long)) }
            return
        }

        _state.update { it.copy(isSaving = true, error = null) }

        viewModelScope.launch {
            try {
                val entry = HealthEntryEntity(
                    id          = entryId ?: 0L,
                    profileId       = profileId,
                    registeredAt = if (entryId != null) s.registeredAt ?: System.currentTimeMillis() else System.currentTimeMillis(),
                    behavior    = s.behavior,
                    fecesStatus = s.fecesStatus,
                    urineStatus = s.urineStatus,
                    vomitCount  = s.vomitCount.toIntOrNull(),
                    mobility    = s.mobility,
                    painSigns   = s.painSigns,
                    observations = s.observations.ifBlank { null },
                    mood         = s.mood,
                    symptoms     = DiaryOptions.encodeSymptoms(s.symptoms),
                    sleepHours   = s.sleepHours.toDoubleOrNull()
                )
                if (entryId == null) healthRepository.saveEntry(entry)
                else healthRepository.updateEntry(entry)
                _state.update { it.copy(isSaving = false, isSaved = true) }
            } catch (e: Exception) {
                _state.update { it.copy(isSaving = false, error = context.getString(com.meucuidado.R.string.error_save_detail, e.message ?: "")) }
            }
        }
    }

    fun clearError() = _state.update { it.copy(error = null) }

    private fun todayStartOfDay(): Long = startOfDay(System.currentTimeMillis())

    private fun startOfDay(timestamp: Long): Long = Calendar.getInstance().apply {
        timeInMillis = timestamp
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}
