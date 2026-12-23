package com.fernandocorreia.khepri.feature.nutrition.ui.speak

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlanEdit
import com.fernandocorreia.khepri.feature.nutrition.domain.model.NewPortion
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.EditMealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.ReadMealText
import com.fernandocorreia.khepri.feature.nutrition.ui.components.shown
import com.fernandocorreia.khepri.feature.nutrition.ui.plan.PlanEditing
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * iOS `SpeakMealSheet`, typed until dictation arrives: a meal in a sentence, read into foods to check. Nothing is added
 * until Add, which sends every kept row as one batch. The sentence survives process death; the rows are read again.
 */
@HiltViewModel(assistedFactory = SpeakMealViewModel.Factory::class)
class SpeakMealViewModel
@AssistedInject
constructor(
    @Assisted private val route: Sheet.SpeakMeal,
    private val read: ReadMealText,
    edit: EditMealPlan,
    private val navigator: Navigator,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val editing = PlanEditing(route.planId, edit, viewModelScope)
    private val own = MutableStateFlow(SpeakMealUiState(text = saved[TEXT] ?: ""))
    val state: StateFlow<SpeakMealUiState> =
        combine(own, editing.state) { own, edit -> own.copy(edit = edit) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), own.value)

    fun onEvent(event: SpeakMealEvent) {
        val now = own.value.copy(edit = editing.state.value)
        if (now.busy) return
        when (event) {
            is SpeakMealEvent.Text -> {
                saved[TEXT] = event.text
                own.update { it.copy(text = event.text) }
            }
            SpeakMealEvent.Find -> if (now.canFind) launchRead(now.text)
            is SpeakMealEvent.OpenChoices -> own.update { it.copy(choosing = event.row) }
            SpeakMealEvent.CloseChoices -> own.update { it.copy(choosing = null) }
            is SpeakMealEvent.Include -> row(event.row) { copy(included = event.included) }
            is SpeakMealEvent.Choose -> row(event.row) { choosing(event.ingredientId) }
            is SpeakMealEvent.Grams -> row(event.row) { copy(grams = event.count.toDouble()) }
            SpeakMealEvent.Add -> if (now.canAdd) add(now.kept)
            SpeakMealEvent.SaveAnyway -> editing.saveAnyway()
            SpeakMealEvent.LeaveOut -> editing.leaveOut()
            SpeakMealEvent.Cancel -> navigator.close(route)
        }
    }

    private fun row(index: Int, change: SpokenFood.() -> SpokenFood) {
        own.update { now ->
            now.copy(
                foods = now.foods?.mapIndexed { at, food -> if (at == index) food.change() else food },
                choosing = null,
            )
        }
    }

    private fun launchRead(text: String) {
        own.update { it.copy(reading = true, error = null) }
        viewModelScope.launch {
            val answer = read(text)
            own.update {
                when (answer) {
                    is Outcome.Ok ->
                        it.copy(
                            reading = false,
                            foods = answer.value.foods.map(::SpokenFood),
                            unparsed = answer.value.unparsed,
                        )
                    is Outcome.Err -> it.copy(reading = false, error = answer.error.shown())
                }
            }
        }
    }

    private fun add(foods: List<SpokenFood>) {
        val portions = foods.mapNotNull { food -> food.ingredientId?.let { NewPortion(it, food.grams) } }
        editing.send(MealPlanEdit.AddPortions(route.mealId, portions)) { navigator.close(route) }
    }

    @AssistedFactory
    interface Factory {
        fun create(route: Sheet.SpeakMeal): SpeakMealViewModel
    }

    private companion object {
        const val TEXT = "text"
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
