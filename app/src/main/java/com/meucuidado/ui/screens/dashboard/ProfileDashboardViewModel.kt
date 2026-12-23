package com.meucuidado.ui.screens.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meucuidado.data.db.entity.ProfileEntity
import com.meucuidado.data.repository.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ProfileDashboardViewModel @Inject constructor(
    private val profileRepository: ProfileRepository
) : ViewModel() {

    private val _profileId = MutableStateFlow(-1L)

    // Sempre inicializado — emite null até loadProfile() ser chamado
    val profile: StateFlow<ProfileEntity?> = _profileId
        .flatMapLatest { id ->
            if (id == -1L) flowOf(null)
            else profileRepository.getProfileById(id)
        }
        .stateIn(
            scope        = viewModelScope,
            started      = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    fun loadProfile(profileId: Long) {
        _profileId.value = profileId
    }
}
