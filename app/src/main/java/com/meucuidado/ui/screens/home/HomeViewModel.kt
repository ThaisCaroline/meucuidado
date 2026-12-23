package com.meucuidado.ui.screens.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meucuidado.data.db.entity.ProfileEntity
import com.meucuidado.data.repository.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
    private val todayKey get() = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

    // StateFlow é um "stream" de estado que sempre tem um valor atual.
    // A tela observa este StateFlow e redesenha automaticamente quando muda.
    //
    // stateIn() converte o Flow do repositório em StateFlow:
    //   - scope: viewModelScope = o Flow vive enquanto o ViewModel existir
    //   - started: SharingStarted.WhileSubscribed(5000) = mantém o Flow ativo
    //     por 5 segundos após a tela sair (evita recarregar dados ao girar a tela)
    //   - initialValue: emptyList() = enquanto o banco não responde, a lista está vazia
    val profiles: StateFlow<List<ProfileEntity>> = profileRepository
        .getAllProfiles()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val birthdayProfiles: StateFlow<List<ProfileEntity>> = profileRepository
        .getAllProfiles()
        .map { list -> list.filter { isBirthdayToday(it) } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Busca e espécie da tela inicial, salvos entre aberturas do app
    private val _searchQuery = MutableStateFlow(prefs.getString(KEY_SEARCH, "") ?: "")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedSpecies = MutableStateFlow(prefs.getString(KEY_SPECIES, null))
    val selectedSpecies: StateFlow<String?> = _selectedSpecies.asStateFlow()

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
        prefs.edit().putString(KEY_SEARCH, query).apply()
    }

    fun setSelectedSpecies(key: String?) {
        _selectedSpecies.value = key
        prefs.edit().apply {
            if (key == null) remove(KEY_SPECIES) else putString(KEY_SPECIES, key)
        }.apply()
    }

    fun deleteProfile(profile: ProfileEntity) {
        viewModelScope.launch {
            profileRepository.deleteProfile(profile)
        }
    }

    private companion object {
        const val KEY_SEARCH = "home_search_query"
        const val KEY_SPECIES = "home_selected_species"
    }

    fun wasBirthdayBannerShownToday(profileId: Long): Boolean =
        prefs.getString("birthday_banner_$profileId", null) == todayKey

    fun markBirthdayBannerShown(profileId: Long) =
        prefs.edit().putString("birthday_banner_$profileId", todayKey).apply()

    private fun isBirthdayToday(profile: ProfileEntity): Boolean {
        val birthDate = profile.birthDate ?: return false
        val today = Calendar.getInstance()
        val birth = Calendar.getInstance().apply { timeInMillis = birthDate }
        return today.get(Calendar.MONTH) == birth.get(Calendar.MONTH) &&
               today.get(Calendar.DAY_OF_MONTH) == birth.get(Calendar.DAY_OF_MONTH)
    }
}
