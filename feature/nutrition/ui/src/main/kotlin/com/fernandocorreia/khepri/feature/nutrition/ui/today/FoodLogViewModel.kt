package com.fernandocorreia.khepri.feature.nutrition.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.AccountClock
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.dates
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
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.nutrition.domain.model.BodyAndGoal
import com.fernandocorreia.khepri.feature.nutrition.domain.model.FoodLog
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.DeleteEatenFood
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.ObserveFoodLog
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.RefreshFoodLog
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FoodLogUiState(
    val page: PageState<FoodLog> = PageState(),
    /** The entries being deleted. */
    val deleting: Set<String> = emptySet(),
    /** Why the last delete failed. */
    val error: AppError? = null,
)

sealed interface FoodLogEvent {
    data object Refresh : FoodLogEvent

    data class Delete(val entryId: String) : FoodLogEvent

    data object LogFood : FoodLogEvent

    data object ScanMeal : FoodLogEvent

    data object ImportPlan : FoodLogEvent

    data object SetGoal : FoodLogEvent
}

/** iOS `FoodLogView`: what was eaten today against the goal. */
@HiltViewModel
class FoodLogViewModel
@Inject
constructor(
    observe: ObserveFoodLog,
    refresh: RefreshFoodLog,
    private val delete: DeleteEatenFood,
    private val navigator: Navigator,
    @AccountClock private val clock: Clock,
    bus: DataChangeBus,
) : ViewModel() {
    private val page = LoadedPage(observe(), { refresh() }, clock, viewModelScope)
    private val mutable = MutableStateFlow(FoodLogUiState())
    private var day: LocalDate? = null

    /** Reads again when the account's day turns over a screen left open. */
    private val days =
        clock.dates().onEach {
            if (day != null && day != it) page.reload()
            day = it
        }

    // The page keeps its own five seconds after the screen goes; this adds none.
    val state: StateFlow<FoodLogUiState> =
        combine(page.state, mutable, days) { page, own, _ -> own.copy(page = page) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), FoodLogUiState())

    init {
        viewModelScope.launch { bus.reloads(DataScope.Nutrition).collect { page.reload() } }
    }

    fun onEvent(event: FoodLogEvent) {
        when (event) {
            FoodLogEvent.Refresh -> page.refresh()
            is FoodLogEvent.Delete -> remove(event.entryId)
            FoodLogEvent.LogFood -> navigator.push(Sheet.LogFood)
            FoodLogEvent.ScanMeal -> navigator.push(Sheet.ScanMeal)
            FoodLogEvent.ImportPlan -> navigator.push(Sheet.PlanImport(PlanKind.Meal))
            FoodLogEvent.SetGoal -> navigator.push(Route.BodyAndGoal)
        }
    }

    private fun remove(entryId: String) {
        if (entryId in mutable.value.deleting) return
        mutable.update { it.copy(deleting = it.deleting + entryId, error = null) }
        viewModelScope.launch {
            val failed = delete(entryId) as? Outcome.Err
            mutable.update { it.copy(deleting = it.deleting - entryId, error = failed?.error?.shown()) }
        }
    }
}
