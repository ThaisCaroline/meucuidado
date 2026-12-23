package com.meucuidado.ui.screens.vaccine

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meucuidado.data.db.entity.VaccineEntity
import com.meucuidado.data.repository.VaccineRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class VaccineListViewModel @Inject constructor(
    private val vaccineRepository: VaccineRepository
) : ViewModel() {

    private val _profileId = MutableStateFlow(0L)

    val vaccines: StateFlow<List<VaccineEntity>> = _profileId
        .filter { it != 0L }
        .flatMapLatest { vaccineRepository.getVaccinesForProfile(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setProfileId(profileId: Long) {
        _profileId.value = profileId
    }

    fun delete(vaccine: VaccineEntity) {
        viewModelScope.launch { vaccineRepository.delete(vaccine.id) }
    }
}
