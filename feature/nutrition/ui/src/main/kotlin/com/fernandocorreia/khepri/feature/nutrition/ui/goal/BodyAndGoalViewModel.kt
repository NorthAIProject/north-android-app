package com.fernandocorreia.khepri.feature.nutrition.ui.goal

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.AccountClock
import com.fernandocorreia.khepri.core.common.AccountUnits
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.LoadedPage
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.nutrition.domain.model.BodyAndGoal
import com.fernandocorreia.khepri.feature.nutrition.domain.model.GoalChoice
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.ObserveBodyAndGoal
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.RefreshBodyAndGoal
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.SaveMeasurements
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.WorkOutGoal
import com.fernandocorreia.khepri.feature.nutrition.ui.components.shown
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * iOS `BodyAndGoalScreen`: the body's measurements and the daily goal worked out from them. Unlike iOS, working out the
 * goal saves the measurements on screen first, so it is never worked out from others.
 */
@HiltViewModel
class BodyAndGoalViewModel
@Inject
constructor(
    observe: ObserveBodyAndGoal,
    refresh: RefreshBodyAndGoal,
    private val save: SaveMeasurements,
    private val workOut: WorkOutGoal,
    private val units: AccountUnits,
    private val navigator: Navigator,
    private val saved: SavedStateHandle,
    @AccountClock private val clock: Clock,
    bus: DataChangeBus,
) : ViewModel() {
    private data class Own(
        val choice: GoalChoice? = null,
        val open: BodyMenu? = null,
        val saving: BodyWrite? = null,
        val failed: BodyAndGoalUiState.Failed? = null,
    )

    private val page = LoadedPage(observe(), { refresh() }, clock, viewModelScope)
    private val edits = BodyEdits(saved, today = { LocalDate.now(clock) })
    private val own = MutableStateFlow(Own(choice = savedChoice()))

    /** Null until it is known which units the measurements read in. */
    private val imperial = MutableStateFlow<Boolean?>(null)

    val state: StateFlow<BodyAndGoalUiState> =
        combine(page.state, edits.changes, own, imperial) { page, _, own, imperial ->
                if (imperial == null) BodyAndGoalUiState() else render(page, own, imperial)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), BodyAndGoalUiState())

    private val stored: BodyAndGoal?
        get() = (page.state.value.content as? Loadable.Content)?.value

    init {
        viewModelScope.launch {
            if (units.imperial.first() == null) units.refresh()
            units.imperial.collect { imperial.value = it == true }
        }
        viewModelScope.launch { bus.reloads(DataScope.Nutrition).collect { page.reload() } }
    }

    fun onEvent(event: BodyAndGoalEvent) {
        when (event) {
            BodyAndGoalEvent.Refresh -> page.refresh()
            BodyAndGoalEvent.Back -> navigator.close(Route.BodyAndGoal)
            is BodyAndGoalEvent.Open -> own.update { it.copy(open = event.menu) }
            BodyAndGoalEvent.Close -> own.update { it.copy(open = null) }
            else -> if (own.value.saving == null) edit(event)
        }
    }

    private fun edit(event: BodyAndGoalEvent) {
        when (event) {
            is BodyAndGoalEvent.Weight -> edits.weight = event.amount
            is BodyAndGoalEvent.Height -> edits.height = event.amount
            is BodyAndGoalEvent.Born -> edits.born = event.date
            is BodyAndGoalEvent.Sex -> edits.sex = event.sex
            is BodyAndGoalEvent.Choose -> choose(event.choice)
            BodyAndGoalEvent.SaveMeasurements -> launchWrites(BodyWrite.Measurements)
            BodyAndGoalEvent.WorkOut -> launchWrites(BodyWrite.Goal)
            else -> Unit
        }
        own.update { it.copy(open = null) }
    }

    private fun render(page: PageState<BodyAndGoal>, own: Own, imperial: Boolean): BodyAndGoalUiState {
        val loaded = (page.content as? Loadable.Content)?.value
        return BodyAndGoalUiState(
            page = page,
            body = edits.form(loaded?.measurements, imperial),
            choice = own.choice ?: loaded?.goal?.choice ?: BodyAndGoalUiState.USUAL_CHOICE,
            open = own.open,
            saving = own.saving,
            failed = own.failed,
            today = LocalDate.now(clock),
        )
    }

    private fun choose(choice: GoalChoice) {
        saved[ACTIVITY] = choice.activity
        saved[GOAL] = choice.goal
        saved[SPLIT] = choice.split
        own.update { it.copy(choice = choice) }
    }

    private fun savedChoice(): GoalChoice? =
        saved.get<String>(ACTIVITY)?.let { GoalChoice(it, saved[GOAL] ?: "", saved[SPLIT] ?: "") }

    private fun launchWrites(asked: BodyWrite) {
        // Not `state.value`, which can be a frame behind what was just typed.
        val shown = imperial.value?.let { render(page.state.value, own.value, it) }
        val current = stored
        if (shown == null || current == null || !shown.canWorkOut) return
        viewModelScope.launch {
            val isBodySaved =
                !shown.body.isChanged ||
                    write(BodyWrite.Measurements, asked) {
                        save(edits.measurements(shown.body, current.measurements)).also {
                            if (it is Outcome.Ok) edits.forget()
                        }
                    }
            if (isBodySaved && asked == BodyWrite.Goal) write(BodyWrite.Goal, asked) { workOut(shown.choice) }
        }
    }

    /** Whether it was written; if not, the page says why under what [asked] for it. */
    private suspend fun write(kind: BodyWrite, asked: BodyWrite, call: suspend () -> Outcome<Unit>): Boolean {
        own.update { it.copy(saving = kind, failed = null) }
        val error = (call() as? Outcome.Err)?.error
        own.update { own ->
            own.copy(saving = null, failed = error?.shown()?.let { BodyAndGoalUiState.Failed(asked, it) })
        }
        return error == null
    }

    private companion object {
        const val ACTIVITY = "activity"
        const val GOAL = "goal"
        const val SPLIT = "split"
    }
}
