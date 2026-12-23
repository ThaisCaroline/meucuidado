package com.meucuidado.ui.screens.water

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meucuidado.data.db.entity.WaterConfigEntity
import com.meucuidado.data.repository.ProfileRepository
import com.meucuidado.data.repository.WaterRepository
import com.meucuidado.ui.utils.WaterUnits
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class WaterConfigFormState(
    val profileName: String = "",
    val dailyTargetMl: String = "",
    val reminderIntervalHours: String = "3",
    val reminderStartTime: String = "08:00",
    val reminderEndTime: String = "23:55",
    val remindersEnabled: Boolean = true,
    val isSuperReminder: Boolean = false,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
    val isDeleted: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class WaterConfigFormViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val waterRepository: WaterRepository,
    private val profileRepository: ProfileRepository
) : ViewModel() {

    private val _state = MutableStateFlow(WaterConfigFormState())
    val state: StateFlow<WaterConfigFormState> = _state.asStateFlow()

    // A tela chama de novo ao girar o aparelho: recarregar apagaria o que ainda não foi salvo
    private var formLoaded = false

    fun load(profileId: Long) {
        if (formLoaded) return
        formLoaded = true
        viewModelScope.launch {
            val profile = profileRepository.getProfileById(profileId).first()
            _state.update { it.copy(profileName = profile?.name ?: "") }

            val config = waterRepository.getWaterConfig(profileId).first()
            if (config != null) {
                _state.update {
                    it.copy(
                        dailyTargetMl         = WaterUnits.formatLiters(config.dailyTargetMl),  // guardado em ml, mostrado em litros
                        reminderIntervalHours = config.reminderIntervalHours.toString(),
                        reminderStartTime     = config.reminderStartTime,
                        reminderEndTime       = config.reminderEndTime,
                        remindersEnabled      = config.remindersEnabled,
                        isSuperReminder       = config.isSuperReminder
                    )
                }
            }
        }
    }

    fun updateTargetMl(value: String)              = _state.update { it.copy(dailyTargetMl = value) }
    fun updateReminderInterval(value: String)      = _state.update { it.copy(reminderIntervalHours = value) }
    fun updateReminderStartTime(value: String)     = _state.update { it.copy(reminderStartTime = value) }
    fun updateReminderEndTime(value: String)       = _state.update { it.copy(reminderEndTime = value) }
    fun updateRemindersEnabled(value: Boolean)     = _state.update { it.copy(remindersEnabled = value, isSuperReminder = if (!value) false else it.isSuperReminder) }
    fun updateSuperReminder(value: Boolean)        = _state.update { it.copy(isSuperReminder = value) }

    fun save(profileId: Long) {
        val s = _state.value

        val targetMl = WaterUnits.parseLitersToMl(s.dailyTargetMl)  // digitado em litros
        if (targetMl == null || targetMl < 500) {
            _state.update { it.copy(error = context.getString(com.meucuidado.R.string.form_water_target_min)) }
            return
        }
        if (targetMl > 10_000) {
            _state.update { it.copy(error = context.getString(com.meucuidado.R.string.form_water_target_max)) }
            return
        }
        val interval = s.reminderIntervalHours.toIntOrNull()
        if (interval == null || interval < 1) {
            _state.update { it.copy(error = context.getString(com.meucuidado.R.string.form_water_interval_min)) }
            return
        }
        if (interval > 24) {
            _state.update { it.copy(error = context.getString(com.meucuidado.R.string.form_water_interval_max)) }
            return
        }

        val startTime = s.reminderStartTime.ifBlank { "08:00" }
        val endTime   = s.reminderEndTime.ifBlank { "23:55" }
        val startMin  = startTime.split(":").let { (it.getOrNull(0)?.toIntOrNull() ?: 0) * 60 + (it.getOrNull(1)?.toIntOrNull() ?: 0) }
        val endMin    = endTime.split(":").let { (it.getOrNull(0)?.toIntOrNull() ?: 0) * 60 + (it.getOrNull(1)?.toIntOrNull() ?: 0) }
        if (endMin <= startMin) {
            _state.update { it.copy(error = context.getString(com.meucuidado.R.string.form_water_end_after_start)) }
            return
        }

        _state.update { it.copy(isSaving = true, error = null) }

        viewModelScope.launch {
            try {
                val config = WaterConfigEntity(
                    profileId                 = profileId,
                    dailyTargetMl         = targetMl,
                    reminderIntervalHours = interval,
                    reminderStartTime     = startTime,
                    reminderEndTime       = endTime,
                    remindersEnabled      = s.remindersEnabled,
                    isSuperReminder       = s.isSuperReminder
                )
                waterRepository.saveWaterConfig(config, s.profileName)
                _state.update { it.copy(isSaving = false, isSaved = true) }
            } catch (e: Exception) {
                _state.update { it.copy(isSaving = false, error = context.getString(com.meucuidado.R.string.error_save_detail, e.message)) }
            }
        }
    }

    fun delete(profileId: Long) {
        viewModelScope.launch {
            waterRepository.deleteWaterConfig(profileId)
            _state.update { it.copy(isDeleted = true) }
        }
    }

    fun clearError() = _state.update { it.copy(error = null) }
}
