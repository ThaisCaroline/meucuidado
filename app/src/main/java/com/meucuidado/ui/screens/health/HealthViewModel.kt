package com.meucuidado.ui.screens.health

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meucuidado.data.db.entity.HealthEntryEntity
import com.meucuidado.data.db.entity.WeightRecordEntity
import com.meucuidado.data.repository.HealthRepository
import com.meucuidado.domain.HistoryWindow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

// Estado da aba de saúde
data class HealthUiState(
    val entries: List<HealthEntryEntity> = emptyList(),   // histórico do diário
    val latestWeight: WeightRecordEntity? = null,         // peso mais recente
    val hasOlderEntries: Boolean = false,                 // há anotações além dos últimos 12 meses
    val isLoading: Boolean = true
)

@HiltViewModel
class HealthViewModel @Inject constructor(
    private val healthRepository: HealthRepository
) : ViewModel() {

    private val _state = MutableStateFlow(HealthUiState())
    val state: StateFlow<HealthUiState> = _state.asStateFlow()

    // Carrega entradas do diário e o peso mais recente do perfil
    fun loadHealthData(profileId: Long) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }

            val cutoff = HistoryWindow.cutoff()
            combine(
                healthRepository.getEntriesSince(profileId, cutoff),
                healthRepository.getLatestWeight(profileId),
                healthRepository.countEntriesBefore(profileId, cutoff)
            ) { entries, latestWeight, olderCount ->
                HealthUiState(
                    entries = entries,
                    latestWeight = latestWeight,
                    hasOlderEntries = olderCount > 0,
                    isLoading = false
                )
            }.collect { newState ->
                _state.value = newState
            }
        }
    }

    // Remove uma entrada do diário
    fun deleteEntry(entryId: Long) {
        viewModelScope.launch {
            healthRepository.deleteEntry(entryId)
        }
    }
}
