package com.fernandocorreia.khepri.feature.today.ui.firstweek

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.today.domain.model.FirstWeek
import com.fernandocorreia.khepri.feature.today.domain.usecase.FinishFirstWeek
import com.fernandocorreia.khepri.feature.today.domain.usecase.TodayCardReads
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** The week looked back on. */
data class FirstWeekReviewed(val text: String, val daysDone: Int, val totalDays: Int)

/** Where the review sends the person next. */
enum class NextStep(val destination: AppDestination) {
    Habit(AppDestination.Section("care")),
    Training(AppDestination.Tab(AppTab.Training)),
    Crew(AppDestination.Section("crews")),
}

sealed interface FirstWeekReviewEvent {
    data class Open(val next: NextStep) : FirstWeekReviewEvent

    data object Retry : FirstWeekReviewEvent

    data object Done : FirstWeekReviewEvent
}

/** iOS `FirstWeekReviewStore`. Opening the review ends the week, so it is asked for once, not by each collector. */
@HiltViewModel
class FirstWeekReviewViewModel
@Inject
constructor(
    private val finish: FinishFirstWeek,
    private val reads: TodayCardReads,
    private val navigator: Navigator,
) : ViewModel() {
    private val mutable = MutableStateFlow<Loadable<FirstWeekReviewed>>(Loadable.Loading)
    val state: StateFlow<Loadable<FirstWeekReviewed>> = mutable.asStateFlow()
    private var opening: Job? = null

    init {
        open()
    }

    fun onEvent(event: FirstWeekReviewEvent) {
        when (event) {
            is FirstWeekReviewEvent.Open -> {
                navigator.close(Sheet.FirstWeekReview)
                navigator.open(event.next.destination)
            }
            FirstWeekReviewEvent.Retry -> open()
            FirstWeekReviewEvent.Done -> navigator.close(Sheet.FirstWeekReview)
        }
    }

    private fun open() {
        if (opening?.isActive == true) return
        mutable.value = Loadable.Loading
        opening = viewModelScope.launch {
            val finished = finish()
            // Refused when the week was ended elsewhere: its review is still there to read.
            val review = finished.review() ?: reads.firstWeek().review()
            if (review != null) {
                mutable.value = Loadable.Content(review)
            } else {
                val error = (finished as? Outcome.Err)?.error ?: AppError.InvalidResponse
                error.shown()?.let { mutable.value = Loadable.Failed(it) }
            }
        }
    }
}

private fun Outcome<FirstWeek>.review(): FirstWeekReviewed? {
    val week = (this as? Outcome.Ok)?.value ?: return null
    return week.review?.let { FirstWeekReviewed(it.text, it.daysDone, week.totalDays) }
}
