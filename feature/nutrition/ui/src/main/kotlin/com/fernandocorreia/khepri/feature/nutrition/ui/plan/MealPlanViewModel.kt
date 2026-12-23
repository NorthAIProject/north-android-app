package com.fernandocorreia.khepri.feature.nutrition.ui.plan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.LoadedPage
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlanEdit
import com.fernandocorreia.khepri.feature.nutrition.domain.model.addOption
import com.fernandocorreia.khepri.feature.nutrition.domain.model.toAdvanced
import com.fernandocorreia.khepri.feature.nutrition.domain.model.toEasy
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.EditMealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.ObserveMealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.RefreshMealPlan
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** iOS `MealPlanView`: one plan, shaped a change at a time. The server owns every rule; this shows its answers. */
@HiltViewModel(assistedFactory = MealPlanViewModel.Factory::class)
class MealPlanViewModel
@AssistedInject
constructor(
    @Assisted private val route: Route.MealPlan,
    observe: ObserveMealPlan,
    refresh: RefreshMealPlan,
    edit: EditMealPlan,
    private val navigator: Navigator,
    clock: Clock,
    bus: DataChangeBus,
) : ViewModel() {
    private val page = LoadedPage(observe(route.id), { refresh(route.id) }, clock, viewModelScope)
    private val editing = PlanEditing(route.id, edit, viewModelScope)
    private val asking = MutableStateFlow<PlanQuestion?>(null)
    val state: StateFlow<MealPlanUiState> =
        combine(page.state, editing.state, asking) { page, edit, asking ->
                val name = (page.content as? Loadable.Content)?.value?.name ?: route.name
                MealPlanUiState(name, page, edit, asking)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), MealPlanUiState(route.name))

    private val plan: MealPlan?
        get() = (page.state.value.content as? Loadable.Content)?.value

    init {
        viewModelScope.launch { bus.reloads(DataScope.Nutrition).collect { page.reload() } }
    }

    fun onEvent(event: MealPlanEvent) {
        when (event) {
            MealPlanEvent.Refresh -> page.refresh()
            MealPlanEvent.Back -> navigator.close(route)
            MealPlanEvent.SetGoal -> navigator.push(Route.BodyAndGoal)
            MealPlanEvent.Settings -> navigator.push(Sheet.MealPlanSettings(route.id))
            is MealPlanEvent.ChangeTarget -> navigator.push(Sheet.MealDayTarget(route.id, event.dayId))
            is MealPlanEvent.AddIngredient -> navigator.push(Sheet.MealPortion(route.id, event.mealId))
            is MealPlanEvent.SayIngredients -> navigator.push(Sheet.SpeakMeal(route.id, event.mealId))
            MealPlanEvent.SaveAnyway -> editing.saveAnyway()
            MealPlanEvent.LeaveOut -> editing.leaveOut()
            is MealPlanEvent.Ask -> asking.value = event.question
            is MealPlanEvent.Type -> asking.update { it?.typed(event.text) }
            MealPlanEvent.Dismiss -> asking.value = null
            else -> change(event)
        }
    }

    private fun change(event: MealPlanEvent) {
        when (event) {
            is MealPlanEvent.Change -> send(event.edit)
            is MealPlanEvent.RemoveDay ->
                if (event.day.meals.isEmpty()) send(MealPlanEdit.RemoveDay(event.day.id))
                else asking.value = PlanQuestion.RemoveDay(event.day)
            is MealPlanEvent.RemoveMeal ->
                if (event.meal.alternatives.isEmpty()) send(MealPlanEdit.RemoveMeal(event.meal.id))
                else asking.value = PlanQuestion.RemoveMeal(event.meal)
            MealPlanEvent.SwitchMode ->
                plan?.let {
                    if (it.isAdvanced) asking.value = PlanQuestion.SwitchToEasy(it.carbType) else send(it.toAdvanced())
                }
            is MealPlanEvent.SwitchToEasy -> plan?.let { send(it.toEasy(event.preset)) }
            MealPlanEvent.Agree -> asking.value?.agreed()?.let(::send)
            else -> Unit
        }
    }

    private fun send(edit: MealPlanEdit) {
        asking.value = null
        editing.send(edit)
    }

    private fun PlanQuestion.typed(text: String): PlanQuestion =
        when (this) {
            is PlanQuestion.NewMeal -> copy(text = text)
            is PlanQuestion.NewOption -> copy(text = text)
            else -> this
        }

    private fun PlanQuestion.agreed(): MealPlanEdit? =
        when (this) {
            is PlanQuestion.NewMeal -> text.trim().ifEmpty { null }?.let { MealPlanEdit.AddMeal(dayId, it) }
            is PlanQuestion.NewOption -> addOption(mealId, text)
            is PlanQuestion.RemoveDay -> MealPlanEdit.RemoveDay(day.id)
            is PlanQuestion.RemoveMeal -> MealPlanEdit.RemoveMeal(meal.id)
            is PlanQuestion.SwitchToEasy -> null
        }

    @AssistedFactory
    interface Factory {
        fun create(route: Route.MealPlan): MealPlanViewModel
    }
}
