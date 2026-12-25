package com.fernandocorreia.khepri.feature.reviews.ui.weekly

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.LoadedPage
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeekDraft
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeeklyReview
import com.fernandocorreia.khepri.feature.reviews.domain.usecase.LoadWeeklyReview
import com.fernandocorreia.khepri.feature.reviews.domain.usecase.SaveWeek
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

/**
 * iOS `WeeklyReviewFlow`. What is chosen stays when the review is read again, and survives process death. Changed after
 * it was saved, the week can be saved again; iOS only offers Done.
 */
@HiltViewModel
class WeeklyReviewViewModel
@Inject
constructor(
    private val load: LoadWeeklyReview,
    private val saveWeek: SaveWeek,
    private val navigator: Navigator,
    private val clock: Clock,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val held = MutableStateFlow<Cached<WeeklyReview>?>(null)
    private val page = LoadedPage(held, ::read, clock, viewModelScope)
    private val own = MutableStateFlow(WeeklyReviewUiState(step = saved.step, draft = saved.draft))
    val state: StateFlow<WeeklyReviewUiState> =
        combine(own, page.state) { own, page -> own.copy(page = page) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), own.value)

    fun onEvent(event: WeeklyReviewEvent) {
        when (event) {
            WeeklyReviewEvent.Next -> move(1)
            WeeklyReviewEvent.Back -> if (own.value.step == WeekStep.Week) close() else move(-1)
            is WeeklyReviewEvent.Prioritize ->
                change { draft ->
                    val text = event.text.take(WeekDraft.MAX_LENGTH)
                    draft.copy(
                        priorities = draft.priorities.mapIndexed { at, was -> if (at == event.place) text else was }
                    )
                }
            is WeeklyReviewEvent.Move ->
                change { draft ->
                    val others = draft.goalOrder - event.id
                    val place = event.place.coerceIn(0, others.size)
                    draft.copy(goalOrder = others.take(place) + event.id + others.drop(place))
                }
            is WeeklyReviewEvent.PickVolume -> change { it.copy(volume = event.volume) }
            WeeklyReviewEvent.Save -> save()
            WeeklyReviewEvent.Retry -> page.refresh()
            WeeklyReviewEvent.Close -> close()
        }
    }

    private fun close() = navigator.close(Sheet.WeeklyReview)

    private suspend fun read(): Outcome<Unit> =
        when (val answer = load()) {
            is Outcome.Ok -> {
                val fresh = WeekDraft.of(answer.value)
                own.update {
                    // A choice not saved stays; one only read, or saved, follows the server.
                    val chosen = it.draft?.takeIf { draft -> draft != it.start }
                    it.copy(start = fresh, draft = chosen?.over(answer.value.goals) ?: fresh)
                }
                held.value = Cached(answer.value, clock.instant())
                Outcome.Ok(Unit)
            }
            is Outcome.Err -> answer
        }

    private fun move(by: Int) {
        val step = WeekStep.entries.getOrNull(own.value.step.ordinal + by) ?: return
        saved.step = step
        own.update { it.copy(step = step) }
    }

    private fun change(make: (WeekDraft) -> WeekDraft) {
        if (own.value.saving) return
        own.update { it.copy(draft = it.draft?.let(make), error = null) }
        keep()
    }

    private fun keep() {
        saved.draft = own.value.run { draft.takeIf { it != start } }
    }

    private fun save() {
        val draft = own.value.draft ?: return
        if (own.value.saving) return
        own.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            when (val answer = saveWeek(draft)) {
                is Outcome.Ok -> own.update { it.copy(saving = false, saved = true, start = draft) }
                is Outcome.Err -> {
                    // The goals may have changed elsewhere: their order is refused until it is read again.
                    if (answer.error is AppError.FieldValidation) page.reload()
                    own.update { it.copy(saving = false, error = answer.error.shown()) }
                }
            }
            keep()
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
