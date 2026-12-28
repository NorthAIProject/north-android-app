package com.fernandocorreia.khepri.feature.friends.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.LivePage
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.friends.domain.model.Award
import com.fernandocorreia.khepri.feature.friends.domain.model.AwardsLink
import com.fernandocorreia.khepri.feature.friends.domain.model.ConnectionChange
import com.fernandocorreia.khepri.feature.friends.domain.model.Profile
import com.fernandocorreia.khepri.feature.friends.domain.model.WorkoutCard
import com.fernandocorreia.khepri.feature.friends.domain.usecase.ChangeConnection
import com.fernandocorreia.khepri.feature.friends.domain.usecase.Follow
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadProfile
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

/** [zone] is the reader's, for the days of the workouts and the awards. */
data class ProfileUiState(
    val handle: String,
    val zone: ZoneId,
    val page: PageState<Profile> = PageState(),
    /** A follow or an unfollow is being sent. */
    val sending: Boolean = false,
    val error: AppError? = null,
    /** The award shown large over the page. */
    val opened: Award? = null,
)

sealed interface ProfileEvent {
    data class Follow(val profile: Profile) : ProfileEvent

    data class Workout(val profile: Profile, val card: WorkoutCard) : ProfileEvent

    data class AllWorkouts(val profile: Profile) : ProfileEvent

    data class OpenAward(val award: Award) : ProfileEvent

    data object CloseAward : ProfileEvent

    data class AllAwards(val profile: Profile) : ProfileEvent

    data object Refresh : ProfileEvent

    data object Back : ProfileEvent
}

/** iOS `ProfileScreen`. */
@HiltViewModel(assistedFactory = ProfileViewModel.Factory::class)
class ProfileViewModel
@AssistedInject
constructor(
    @Assisted private val route: Route.Profile,
    load: LoadProfile,
    private val follow: Follow,
    private val change: ChangeConnection,
    private val navigator: Navigator,
    clock: Clock,
    bus: DataChangeBus,
) : ViewModel() {
    private val page = LivePage(clock, viewModelScope) { load(route.handle) }
    private val own = MutableStateFlow(ProfileUiState(route.handle, clock.zone))
    val state: StateFlow<ProfileUiState> =
        combine(own, page.state) { own, page -> own.copy(page = page) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), own.value)

    init {
        viewModelScope.launch { bus.reloads(DataScope.Social).collect { page.reload() } }
    }

    fun onEvent(event: ProfileEvent) {
        when (event) {
            is ProfileEvent.Follow -> follow(event.profile)
            is ProfileEvent.Workout -> open(event.profile, event.card)
            is ProfileEvent.AllWorkouts -> navigator.push(Route.ProfileWorkouts(route.handle, event.profile.name))
            is ProfileEvent.OpenAward -> own.update { it.copy(opened = event.award) }
            ProfileEvent.CloseAward -> own.update { it.copy(opened = null) }
            is ProfileEvent.AllAwards -> openAwards(event.profile)
            ProfileEvent.Refresh -> page.refresh()
            ProfileEvent.Back -> navigator.close(route)
        }
    }

    private fun open(profile: Profile, card: WorkoutCard) =
        navigator.push(Route.ProfileWorkout(route.handle, card.id, card.name, profile.name))

    private fun openAwards(profile: Profile) {
        when (profile.awardsLink) {
            AwardsLink.Mine -> navigator.push(Route.Section("awards"))
            AwardsLink.Theirs -> navigator.push(Route.ProfileAwards(route.handle, profile.name))
            null -> Unit
        }
    }

    private fun follow(profile: Profile) {
        if (own.value.sending) return
        own.update { it.copy(sending = true, error = null) }
        viewModelScope.launch {
            val answer =
                if (profile.isFollowing) change(profile.id, ConnectionChange.Unfollow) else follow(route.handle)
            if (answer is Outcome.Ok) page.edit { it.withFollowing(!profile.isFollowing) }
            own.update { it.copy(sending = false, error = (answer as? Outcome.Err)?.error?.shown()) }
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(route: Route.Profile): ProfileViewModel
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

private fun Profile.withFollowing(following: Boolean) =
    if (isFollowing == following) this
    else copy(isFollowing = following, followers = (followers + if (following) 1 else -1).coerceAtLeast(0))
