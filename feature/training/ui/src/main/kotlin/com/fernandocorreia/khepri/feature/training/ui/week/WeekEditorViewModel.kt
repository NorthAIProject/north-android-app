package com.fernandocorreia.khepri.feature.training.ui.week

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.feature.training.domain.model.SessionChoice
import com.fernandocorreia.khepri.feature.training.domain.model.Training
import com.fernandocorreia.khepri.feature.training.domain.model.Week
import com.fernandocorreia.khepri.feature.training.domain.model.WeekRequest
import com.fernandocorreia.khepri.feature.training.domain.usecase.LoadWeek
import com.fernandocorreia.khepri.feature.training.domain.usecase.ObserveTraining
import com.fernandocorreia.khepri.feature.training.domain.usecase.ResetWeek
import com.fernandocorreia.khepri.feature.training.domain.usecase.SaveWeek
import com.fernandocorreia.khepri.feature.training.domain.usecase.SuggestWeek
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * iOS `WeekEditorSheet`: every change asks the server what week it would make, so the sessions are seen landing on
 * their days before anything is saved. A new question drops the one before it.
 */
@HiltViewModel
class WeekEditorViewModel
@Inject
constructor(
    private val observe: ObserveTraining,
    private val loadWeek: LoadWeek,
    private val suggestWeek: SuggestWeek,
    private val saveWeek: SaveWeek,
    private val resetWeek: ResetWeek,
    private val navigator: Navigator,
) : ViewModel() {
    private val mutable = MutableStateFlow(WeekEditorUiState())
    val state: StateFlow<WeekEditorUiState> = mutable.asStateFlow()
    private var question: Job? = null

    /** The choices behind the week on screen. A change with no answer goes back to them. */
    private var answered = WeekEditorUiState()

    init {
        load(next = false)
    }

    fun onEvent(event: WeekEditorEvent) {
        val now = mutable.value
        if (now.saving) return
        when (event) {
            is WeekEditorEvent.ShowWeek -> if (event.next != now.next) load(event.next)
            WeekEditorEvent.Retry -> load(now.next)
            WeekEditorEvent.UsualWeek -> write { resetWeek(now.next) }
            WeekEditorEvent.Save -> if (now.canSave) write { saveWeek(now.request(), now.next) }
            WeekEditorEvent.Cancel -> navigator.close(Sheet.WeekEditor)
            else -> if (now.week != null) change(now, event)
        }
    }

    private fun change(now: WeekEditorUiState, event: WeekEditorEvent) {
        when (event) {
            is WeekEditorEvent.Count -> suggestFor(event.days, now.sourceId, HELD_BUTTON_MS)
            is WeekEditorEvent.UseMatching -> suggestFor(event.plan.days.size, event.plan.id)
            is WeekEditorEvent.Toggle -> if (event.weekday !in now.trained) suggest(now.toggled(event.weekday))
            is WeekEditorEvent.Source -> suggest(now.copy(sourceId = event.planId, pinned = emptyMap()))
            is WeekEditorEvent.Pin -> suggest(now.copy(pinned = now.pinned.with(event.weekday, event.choice)))
            else -> Unit
        }
    }

    private fun load(next: Boolean) {
        question?.cancel()
        mutable.value = WeekEditorUiState(next = next)
        question = viewModelScope.launch {
            val answer = loadWeek(next)
            val training = observe().first()?.value
            mutable.update {
                when (answer) {
                    is Outcome.Ok -> it.starting(answer.value, training).also { start -> answered = start }
                    is Outcome.Err -> it.copy(asking = false, error = answer.error)
                }
            }
        }
    }

    /** Lets the server choose which days, when [days] of them are asked for. */
    private fun suggestFor(days: Int, sourceId: String?, wait: Long = 0) {
        val asked = mutable.value.copy(sourceId = sourceId, count = days, pinned = emptyMap())
        ask(asked, WeekRequest.forCount(sourceId, days), wait)
    }

    private fun suggest(asked: WeekEditorUiState) = ask(asked.copy(count = asked.weekdays.size), asked.request())

    private fun ask(asked: WeekEditorUiState, request: WeekRequest, wait: Long = 0) {
        question?.cancel()
        mutable.value = asked.copy(asking = true, error = null)
        question = viewModelScope.launch {
            delay(wait)
            val answer = suggestWeek(request, asked.next)
            mutable.update {
                when (answer) {
                    is Outcome.Ok ->
                        it.showing(answer.value.week)
                            .copy(matching = answer.value.matchingPlans.filter { plan -> plan.id != it.sourceId })
                            .also { made -> answered = made }
                    is Outcome.Err -> answered.copy(error = answer.error)
                }
            }
        }
    }

    private fun write(call: suspend () -> Outcome<Unit>) {
        question?.cancel()
        mutable.update { it.copy(asking = false, saving = true, error = null) }
        viewModelScope.launch {
            when (val outcome = call()) {
                is Outcome.Ok -> navigator.close(Sheet.WeekEditor)
                is Outcome.Err -> mutable.update { it.copy(saving = false, error = outcome.error) }
            }
        }
    }

    internal companion object {
        /** A held stepper button steps faster than this, so only the number it stops on is asked about. */
        const val HELD_BUTTON_MS = 200L
    }
}

private fun WeekEditorUiState.request() = WeekRequest.forWeekdays(sourceId, weekdays, pinned)

private fun WeekEditorUiState.toggled(weekday: String) =
    copy(weekdays = if (weekday in weekdays) weekdays - weekday else weekdays + weekday, pinned = pinned - weekday)

private fun Map<String, SessionChoice>.with(weekday: String, choice: SessionChoice?) =
    if (choice == null) this - weekday else this + (weekday to choice)

private fun WeekEditorUiState.showing(week: Week): WeekEditorUiState {
    val weekdays = week.sessions.mapTo(mutableSetOf()) { it.weekday }
    return copy(week = week, weekdays = weekdays, count = weekdays.size, asking = false)
}

/** A day that takes its session from another plan starts pinned to it, so changing the others leaves it. */
private fun WeekEditorUiState.starting(week: Week, training: Training?): WeekEditorUiState {
    val others = week.sessions.filter { !it.completed && training?.isFollowed(it.planId) != true }
    return showing(week)
        .copy(
            plans = training?.allPlans.orEmpty(),
            sourceId = training?.plan?.id,
            pinned = others.associate { it.weekday to SessionChoice(it.planId, it.dayIndex) },
        )
}
