package com.fernandocorreia.khepri.feature.nutrition.ui.ingredients

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PlanMacros
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.nutrition.domain.model.NewIngredient
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.CreateIngredient
import com.fernandocorreia.khepri.feature.nutrition.ui.components.shown
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A blank amount counts as none, except the calories, which a food cannot do without. */
data class NewIngredientUiState(
    val name: String = "",
    val calories: Double? = null,
    val proteinG: Double? = null,
    val fatG: Double? = null,
    val carbG: Double? = null,
    val saving: Boolean = false,
    val error: AppError? = null,
) {
    val canSave: Boolean
        get() = name.isNotBlank() && calories != null && !saving
}

sealed interface NewIngredientEvent {
    data class Name(val text: String) : NewIngredientEvent

    data class Calories(val kcal: Double?) : NewIngredientEvent

    data class Protein(val grams: Double?) : NewIngredientEvent

    data class Fat(val grams: Double?) : NewIngredientEvent

    data class Carbs(val grams: Double?) : NewIngredientEvent

    data object Save : NewIngredientEvent

    data object Cancel : NewIngredientEvent
}

/** iOS `IngredientForm`. What was typed comes back after process death. */
@HiltViewModel
class NewIngredientViewModel
@Inject
constructor(
    private val create: CreateIngredient,
    private val navigator: Navigator,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val mutable =
        MutableStateFlow(
            NewIngredientUiState(
                name = saved[NAME] ?: "",
                calories = saved[CALORIES],
                proteinG = saved[PROTEIN],
                fatG = saved[FAT],
                carbG = saved[CARBS],
            )
        )
    val state: StateFlow<NewIngredientUiState> = mutable.asStateFlow()

    fun onEvent(event: NewIngredientEvent) {
        if (mutable.value.saving) return
        when (event) {
            is NewIngredientEvent.Name -> edit(NAME, event.text) { copy(name = event.text) }
            is NewIngredientEvent.Calories -> edit(CALORIES, event.kcal) { copy(calories = event.kcal) }
            is NewIngredientEvent.Protein -> edit(PROTEIN, event.grams) { copy(proteinG = event.grams) }
            is NewIngredientEvent.Fat -> edit(FAT, event.grams) { copy(fatG = event.grams) }
            is NewIngredientEvent.Carbs -> edit(CARBS, event.grams) { copy(carbG = event.grams) }
            NewIngredientEvent.Save -> if (mutable.value.canSave) save(mutable.value)
            NewIngredientEvent.Cancel -> navigator.close(Sheet.NewIngredient)
        }
    }

    private fun edit(key: String, value: Any?, change: NewIngredientUiState.() -> NewIngredientUiState) {
        saved[key] = value
        mutable.update { it.change() }
    }

    private fun save(form: NewIngredientUiState) {
        val per100g =
            PlanMacros(
                calories = form.calories ?: 0.0,
                proteinG = form.proteinG ?: 0.0,
                carbG = form.carbG ?: 0.0,
                fatG = form.fatG ?: 0.0,
            )
        mutable.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            when (val outcome = create(NewIngredient(form.name.trim(), per100g))) {
                is Outcome.Ok -> navigator.close(Sheet.NewIngredient)
                is Outcome.Err -> mutable.update { it.copy(saving = false, error = outcome.error.shown()) }
            }
        }
    }

    private companion object {
        const val NAME = "name"
        const val CALORIES = "calories"
        const val PROTEIN = "protein"
        const val FAT = "fat"
        const val CARBS = "carbs"
    }
}
