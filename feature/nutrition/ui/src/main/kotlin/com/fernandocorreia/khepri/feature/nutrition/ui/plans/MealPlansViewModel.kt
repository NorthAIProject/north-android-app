package com.fernandocorreia.khepri.feature.nutrition.ui.plans

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PlanKind
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.LoadedPage
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlanSummary
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.DeleteMealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.ObserveMealPlans
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.RefreshMealPlans
import com.fernandocorreia.khepri.feature.nutrition.ui.components.shown
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MealPlansUiState(
    val page: PageState<List<MealPlanSummary>> = PageState(),
    /** The plan the person is asked about before it is deleted. */
    val asking: MealPlanSummary? = null,
    /** The ones being deleted. */
    val deleting: Set<String> = emptySet(),
    /** Why the last delete failed. */
    val error: AppError? = null,
)

sealed interface MealPlansEvent {
    data object Refresh : MealPlansEvent

    data class Open(val plan: MealPlanSummary) : MealPlansEvent

    data class AskDelete(val plan: MealPlanSummary) : MealPlansEvent

    /** Deletes the plan asked about. */
    data object Delete : MealPlansEvent

    data object Keep : MealPlansEvent

    data object NewPlan : MealPlansEvent

    data object ImportPlan : MealPlansEvent

    data object BuildPlan : MealPlansEvent
}

/** iOS `MealPlansView`: the person's plans, and the ways to a new one. */
@HiltViewModel
class MealPlansViewModel
@Inject
constructor(
    observe: ObserveMealPlans,
    refresh: RefreshMealPlans,
    private val delete: DeleteMealPlan,
    private val navigator: Navigator,
    clock: Clock,
    bus: DataChangeBus,
) : ViewModel() {
    private val page = LoadedPage(observe(), { refresh() }, clock, viewModelScope)
    private val mutable = MutableStateFlow(MealPlansUiState())
    val state: StateFlow<MealPlansUiState> =
        combine(page.state, mutable) { page, own -> own.copy(page = page) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), MealPlansUiState())

    init {
        viewModelScope.launch { bus.reloads(DataScope.Nutrition).collect { page.reload() } }
    }

    fun onEvent(event: MealPlansEvent) {
        when (event) {
            MealPlansEvent.Refresh -> page.refresh()
            is MealPlansEvent.Open -> navigator.push(Route.MealPlan(event.plan.id, event.plan.name))
            is MealPlansEvent.AskDelete -> mutable.update { it.copy(asking = event.plan) }
            MealPlansEvent.Delete -> mutable.value.asking?.let { remove(it.id) }
            MealPlansEvent.Keep -> mutable.update { it.copy(asking = null) }
            MealPlansEvent.NewPlan -> navigator.push(Sheet.NewMealPlan)
            MealPlansEvent.ImportPlan -> navigator.push(Sheet.PlanImport(PlanKind.Meal))
            MealPlansEvent.BuildPlan -> navigator.push(Sheet.BuildMealPlan)
        }
    }

    private fun remove(planId: String) {
        mutable.update { it.copy(asking = null, deleting = it.deleting + planId, error = null) }
        viewModelScope.launch {
            val failed = delete(planId) as? Outcome.Err
            mutable.update { it.copy(deleting = it.deleting - planId, error = failed?.error?.shown()) }
        }
    }
}
