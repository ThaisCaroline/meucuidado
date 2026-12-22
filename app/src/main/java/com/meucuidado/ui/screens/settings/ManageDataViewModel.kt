package com.meucuidado.ui.screens.settings

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meucuidado.R
import com.meucuidado.data.db.entity.PetEntity
import com.meucuidado.data.repository.HistoryRepository
import com.meucuidado.data.repository.PetRepository
import com.meucuidado.domain.ReportArea
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

// O que apagar em cada área: tudo (até agora) ou só o que é mais antigo que um período
enum class ClearOption(val days: Int?, @StringRes val labelRes: Int) {
    ALL(null, R.string.manage_opt_all),
    OLDER_1Y(365, R.string.manage_opt_1y),
    OLDER_6M(182, R.string.manage_opt_6m),
    OLDER_3M(91, R.string.manage_opt_3m);

    // Instante-limite: só registros anteriores a ele são apagados
    fun cutoff(now: Long = System.currentTimeMillis()): Long =
        if (days == null) now else now - days * 86_400_000L
}

data class AreaInfo(val area: ReportArea, val count: Int, val oldest: Long?)

// Pedido de limpeza esperando a confirmação da pessoa
data class PendingClear(val areas: List<ReportArea>, val option: ClearOption, val count: Int)

data class ManageDataUiState(
    val pets: List<PetEntity> = emptyList(),
    val selectedPetId: Long? = null,            // null = todos os perfis
    val infos: List<AreaInfo> = emptyList(),
    val pending: PendingClear? = null,
    val deletedMessage: Int? = null,            // quantos registros saíram (mostrado uma vez)
    val isLoading: Boolean = true
)

@HiltViewModel
class ManageDataViewModel @Inject constructor(
    private val historyRepository: HistoryRepository,
    private val petRepository: PetRepository
) : ViewModel() {

    private val _state = MutableStateFlow(ManageDataUiState())
    val state: StateFlow<ManageDataUiState> = _state.asStateFlow()

    val areas: List<ReportArea> = historyRepository.areas

    init { refresh() }

    private fun petIds(s: ManageDataUiState): List<Long> =
        s.selectedPetId?.let { listOf(it) } ?: s.pets.map { it.id }

    fun refresh() {
        viewModelScope.launch {
            val pets = petRepository.getAllPets().first()
            _state.update { it.copy(pets = pets, selectedPetId = it.selectedPetId?.takeIf { id -> pets.any { p -> p.id == id } }) }
            val s = _state.value
            val ids = petIds(s)
            val infos = areas.map { AreaInfo(it, historyRepository.count(it, ids, Long.MAX_VALUE), historyRepository.oldest(it, ids)) }
            _state.update { it.copy(infos = infos, isLoading = false) }
        }
    }

    fun selectPet(id: Long?) {
        _state.update { it.copy(selectedPetId = id) }
        refresh()
    }

    // Conta o que seria apagado e abre a confirmação
    fun prepare(selected: List<ReportArea>, option: ClearOption) {
        viewModelScope.launch {
            val ids = petIds(_state.value)
            val cutoff = option.cutoff()
            val total = selected.sumOf { historyRepository.count(it, ids, cutoff) }
            _state.update { it.copy(pending = PendingClear(selected, option, total)) }
        }
    }

    fun cancelPending() { _state.update { it.copy(pending = null) } }

    fun confirm() {
        val pending = _state.value.pending ?: return
        viewModelScope.launch {
            val deleted = historyRepository.clear(pending.areas, petIds(_state.value), pending.option.cutoff())
            _state.update { it.copy(pending = null, deletedMessage = deleted) }
            refresh()
        }
    }

    fun messageShown() { _state.update { it.copy(deletedMessage = null) } }
}
