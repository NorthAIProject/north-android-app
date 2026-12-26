package com.fernandocorreia.khepri.feature.friends.ui.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.LoadedPage
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.friends.domain.model.WorkoutCard
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadProfileWorkout
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** [title] and [author] head the page before the workout is there. */
data class ProfileWorkoutUiState(
    val title: String,
    val author: String,
    val zone: ZoneId,
    val page: PageState<WorkoutCard> = PageState(),
)

sealed interface ProfileWorkoutEvent {
    data object Refresh : ProfileWorkoutEvent

    data object Back : ProfileWorkoutEvent
}

/**
 * iOS `WorkoutDetailScreen`: the card it was opened from at once, when this run of the app has shown one, then every
 * exercise. The card stays when those do not load.
 */
@HiltViewModel(assistedFactory = ProfileWorkoutViewModel.Factory::class)
class ProfileWorkoutViewModel
@AssistedInject
constructor(
    @Assisted private val route: Route.ProfileWorkout,
    private val load: LoadProfileWorkout,
    private val navigator: Navigator,
    private val clock: Clock,
) : ViewModel() {
    private val held = MutableStateFlow(load.seen(route.id)?.let { Cached(it, clock.instant()) })
    private val page = LoadedPage(held, ::read, clock, viewModelScope)
    private val empty = ProfileWorkoutUiState(route.title, route.author, clock.zone)
    val state: StateFlow<ProfileWorkoutUiState> =
        page.state
            .map { empty.copy(page = it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), empty)

    fun onEvent(event: ProfileWorkoutEvent) {
        when (event) {
            ProfileWorkoutEvent.Refresh -> page.refresh()
            ProfileWorkoutEvent.Back -> navigator.close(route)
        }
    }

    private suspend fun read(): Outcome<Unit> =
        when (val answer = load(route.handle, route.id)) {
            is Outcome.Ok -> {
                held.value = Cached(answer.value, clock.instant())
                Outcome.Ok(Unit)
            }
            is Outcome.Err -> answer
        }

    @AssistedFactory
    interface Factory {
        fun create(route: Route.ProfileWorkout): ProfileWorkoutViewModel
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
