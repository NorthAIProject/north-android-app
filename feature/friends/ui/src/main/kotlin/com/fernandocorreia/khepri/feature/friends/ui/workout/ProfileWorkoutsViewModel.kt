package com.fernandocorreia.khepri.feature.friends.ui.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.LivePage
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.friends.domain.model.WorkoutCard
import com.fernandocorreia.khepri.feature.friends.domain.model.WorkoutPage
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadProfileWorkouts
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The pages read so far as one; its [WorkoutPage.before] asks for the next. */
data class ProfileWorkoutsUiState(
    val zone: ZoneId,
    val page: PageState<WorkoutPage> = PageState(),
    val loadingMore: Boolean = false,
    val moreError: AppError? = null,
)

sealed interface ProfileWorkoutsEvent {
    data class Open(val card: WorkoutCard) : ProfileWorkoutsEvent

    data object More : ProfileWorkoutsEvent

    data object Refresh : ProfileWorkoutsEvent

    data object Back : ProfileWorkoutsEvent
}

/** iOS `ProfileWorkoutsScreen`. Coming back from a workout keeps the pages; a pull starts from the first again. */
@HiltViewModel(assistedFactory = ProfileWorkoutsViewModel.Factory::class)
class ProfileWorkoutsViewModel
@AssistedInject
constructor(
    @Assisted private val route: Route.ProfileWorkouts,
    private val load: LoadProfileWorkouts,
    private val navigator: Navigator,
    clock: Clock,
) : ViewModel() {
    private val page: LivePage<WorkoutPage> = LivePage(clock, viewModelScope, ::first)
    private val own = MutableStateFlow(ProfileWorkoutsUiState(clock.zone))
    private var pulled = false
    val state: StateFlow<ProfileWorkoutsUiState> =
        combine(own, page.state) { own, page -> own.copy(page = page) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), own.value)

    fun onEvent(event: ProfileWorkoutsEvent) {
        when (event) {
            is ProfileWorkoutsEvent.Open -> {
                val (id, name) = event.card
                navigator.push(Route.ProfileWorkout(route.handle, id, name, route.name))
            }
            ProfileWorkoutsEvent.More -> more()
            ProfileWorkoutsEvent.Refresh -> {
                pulled = true
                own.update { it.copy(moreError = null) }
                page.refresh()
            }
            ProfileWorkoutsEvent.Back -> navigator.close(route)
        }
    }

    private suspend fun first(): Outcome<WorkoutPage> {
        val read = page.value.takeUnless { pulled }
        return if (read != null) Outcome.Ok(read) else load(route.handle).also { if (it is Outcome.Ok) pulled = false }
    }

    private fun more() {
        val cursor = page.value?.before ?: return
        if (own.value.loadingMore) return
        own.update { it.copy(loadingMore = true, moreError = null) }
        viewModelScope.launch {
            val answer = load(route.handle, cursor)
            // A pull meanwhile starts the list again: this page belongs to the old one.
            if (answer is Outcome.Ok) page.edit { if (it.before == cursor) it + answer.value else it }
            own.update { it.copy(loadingMore = false, moreError = (answer as? Outcome.Err)?.error?.shown()) }
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(route: Route.ProfileWorkouts): ProfileWorkoutsViewModel
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

private operator fun WorkoutPage.plus(next: WorkoutPage) =
    WorkoutPage((cards + next.cards).distinctBy(WorkoutCard::id), next.before, next.shared)
