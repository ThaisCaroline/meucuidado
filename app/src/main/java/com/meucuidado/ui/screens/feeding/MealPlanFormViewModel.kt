package com.meucuidado.ui.screens.feeding

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meucuidado.data.db.entity.MealEntity
import com.meucuidado.data.db.entity.MealPlanEntity
import com.meucuidado.data.repository.FeedingRepository
import com.meucuidado.data.repository.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

// Estado do formulário do plano de refeições: um plano tem um nome/orientação opcional, restrições
// e uma lista de refeições (horário + o que comer). Sem gramas e sem meta calórica.
data class MealPlanFormState(
    val profileName: String = "",
    val editingPlanId: Long? = null,           // null = criando novo plano; != null = editando existente
    val foodDetails: String = "",              // nome ou orientação do plano (ex.: "dieta da nutricionista")
    val restrictions: String = "",
    val meals: List<MealTimeEntry> = listOf(
        MealTimeEntry("07:00", ""),
        MealTimeEntry("12:00", ""),
        MealTimeEntry("19:00", "")
    ),
    val reminderEnabled: Boolean = true,
    val isSuperReminder: Boolean = false,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
    val error: String? = null
)

// Uma refeição do plano: horário (HH:mm) e o que comer
data class MealTimeEntry(
    val time: String,
    val description: String
)

private const val DESCRIPTION_MAX = 80

@HiltViewModel
class MealPlanFormViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val feedingRepository: FeedingRepository,
    private val profileRepository: ProfileRepository
) : ViewModel() {

    private val _state = MutableStateFlow(MealPlanFormState())
    val state: StateFlow<MealPlanFormState> = _state.asStateFlow()

    // A tela chama de novo ao girar o aparelho: recarregar apagaria o que ainda não foi salvo
    private var formLoaded = false

    fun loadPlan(profileId: Long, planId: Long?) {
        if (formLoaded) return
        formLoaded = true
        viewModelScope.launch {
            val profile = profileRepository.getProfileById(profileId).first()
            _state.update { it.copy(profileName = profile?.name ?: "", editingPlanId = planId) }

            if (planId != null) {
                val plan = feedingRepository.getMealPlanById(planId) ?: return@launch
                val savedMeals = feedingRepository.getMealsForPlan(plan.id).first()
                val mealEntries = if (savedMeals.isNotEmpty()) {
                    savedMeals.map { m -> MealTimeEntry(m.timeOfDay, m.description.orEmpty()) }
                } else {
                    listOf(MealTimeEntry("07:00", ""), MealTimeEntry("19:00", ""))
                }
                _state.update {
                    it.copy(
                        foodDetails     = plan.foodDetails ?: "",
                        restrictions    = plan.restrictions ?: "",
                        meals           = mealEntries,
                        reminderEnabled = plan.reminderEnabled,
                        isSuperReminder = plan.isSuperReminder
                    )
                }
            }
        }
    }

    fun setReminderOptions(reminderEnabled: Boolean, isSuperReminder: Boolean) {
        _state.update { it.copy(reminderEnabled = reminderEnabled, isSuperReminder = isSuperReminder) }
    }

    fun updateFoodDetails(value: String)  = _state.update { it.copy(foodDetails = value) }
    fun updateRestrictions(value: String) = _state.update { it.copy(restrictions = value.take(150)) }

    fun addMealEntry() {
        _state.update { it.copy(meals = it.meals + MealTimeEntry("", "")) }
    }

    fun removeMealEntry(index: Int) {
        _state.update { it.copy(meals = it.meals.toMutableList().also { list -> list.removeAt(index) }) }
    }

    fun updateMealTime(index: Int, time: String) {
        _state.update { state ->
            val updated = state.meals.toMutableList()
            updated[index] = updated[index].copy(time = time)
            state.copy(meals = updated)
        }
    }

    fun updateMealDescription(index: Int, text: String) {
        _state.update { state ->
            val updated = state.meals.toMutableList()
            updated[index] = updated[index].copy(description = text.take(DESCRIPTION_MAX))
            state.copy(meals = updated)
        }
    }

    // "7" → "07:00" · "7:3" → "07:30" · "730" → "07:30"
    private fun normalizeTime(raw: String): String {
        val s = raw.trim()
        val expanded = when {
            Regex("""^\d{1,2}:\d{2}$""").matches(s) -> s
            Regex("""^\d{1,2}:\d$""").matches(s)    -> "${s}0"
            Regex("""^\d{1,2}:$""").matches(s)      -> "${s}00"
            Regex("""^\d{1,2}$""").matches(s)       -> "$s:00"
            else -> s
        }
        val parts = expanded.split(":")
        return if (parts.size == 2) "${parts[0].padStart(2, '0')}:${parts[1]}" else expanded
    }

    fun savePlan(profileId: Long, profileName: String) {
        _state.update { s -> s.copy(meals = s.meals.map { it.copy(time = normalizeTime(it.time)) }) }
        val s = _state.value

        val validMeals = s.meals.filter { it.time.isNotBlank() }
        if (validMeals.isEmpty()) {
            _state.update { it.copy(error = context.getString(com.meucuidado.R.string.form_meal_plan_need_meal)) }
            return
        }
        if (validMeals.size > 12) {
            _state.update { it.copy(error = context.getString(com.meucuidado.R.string.form_meal_plan_max_meals)) }
            return
        }
        val timeRegex = Regex("""^([01]\d|2[0-3]):[0-5]\d$""")
        if (validMeals.any { !it.time.matches(timeRegex) }) {
            _state.update { it.copy(error = context.getString(com.meucuidado.R.string.form_meal_plan_time_format)) }
            return
        }

        _state.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            try {
                val plan = MealPlanEntity(
                    profileId           = profileId,
                    foodType        = "OTHER",   // não existe mais "tipo de alimento"; mantido só por compatibilidade do banco
                    foodDetails     = s.foodDetails.trim().ifBlank { null },
                    restrictions    = s.restrictions.trim().ifBlank { null },
                    isActive        = true,
                    reminderEnabled = s.reminderEnabled,
                    isSuperReminder = s.isSuperReminder
                )
                val meals = validMeals.map { entry ->
                    MealEntity(
                        mealPlanId    = 0L,  // substituído no repositório
                        timeOfDay     = entry.time,
                        quantityGrams = 0.0,
                        quantityUnit  = "g",
                        description   = entry.description.trim().ifBlank { null }
                    )
                }
                feedingRepository.setMealPlan(plan, meals, profileName, planIdToReplace = s.editingPlanId)
                _state.update { it.copy(isSaving = false, isSaved = true) }
            } catch (e: Exception) {
                _state.update { it.copy(isSaving = false, error = context.getString(com.meucuidado.R.string.error_save_detail, e.message ?: "")) }
            }
        }
    }

    fun clearError() = _state.update { it.copy(error = null) }
}
