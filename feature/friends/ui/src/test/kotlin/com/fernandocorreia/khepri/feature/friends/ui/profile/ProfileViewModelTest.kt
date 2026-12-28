package com.fernandocorreia.khepri.feature.friends.ui.profile

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.friends.domain.model.Profile
import com.fernandocorreia.khepri.feature.friends.domain.model.SharedAwards
import com.fernandocorreia.khepri.feature.friends.domain.usecase.ChangeConnection
import com.fernandocorreia.khepri.feature.friends.domain.usecase.Follow
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadProfile
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadProfileWorkout
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadProfileWorkouts
import com.fernandocorreia.khepri.feature.friends.ui.FakeProfiles
import com.fernandocorreia.khepri.feature.friends.ui.FakeSocial
import com.fernandocorreia.khepri.feature.friends.ui.FriendsModelTest
import com.fernandocorreia.khepri.feature.friends.ui.awards.previewStreak
import com.fernandocorreia.khepri.feature.friends.ui.components.previewPushDay
import com.fernandocorreia.khepri.feature.friends.ui.components.previewRun
import com.fernandocorreia.khepri.feature.friends.ui.workout.ProfileWorkoutEvent
import com.fernandocorreia.khepri.feature.friends.ui.workout.ProfileWorkoutViewModel
import com.fernandocorreia.khepri.feature.friends.ui.workout.ProfileWorkoutsEvent
import com.fernandocorreia.khepri.feature.friends.ui.workout.ProfileWorkoutsViewModel
import kotlinx.coroutines.CompletableDeferred
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** A profile, then the workouts and the workout it leads to. */
class ProfileViewModelTest : FriendsModelTest() {
    private val profiles = FakeProfiles()
    private val server = FakeSocial()
    private val model by lazy {
        ProfileViewModel(
                Route.Profile("ana_runs"),
                LoadProfile(profiles),
                Follow(server, social),
                ChangeConnection(server, social),
                navigator,
                clock,
                bus,
            )
            .also { watch(it.state) }
    }
    private val state
        get() = model.state.value

    private val shown: Profile
        get() = (state.page.content as Loadable.Content).value

    private fun send(event: ProfileEvent) {
        model.onEvent(event)
        settle()
    }

    @Test
    fun `following turns the button at once and reads the page again`() {
        model
        profiles.gate = CompletableDeferred()
        send(ProfileEvent.Follow(shown))
        assertEquals(listOf("follow ana_runs"), server.asked)
        assertEquals(true to 1205, shown.isFollowing to shown.followers)
        assertEquals(2, profiles.asked.size)
    }

    @Test
    fun `unfollowing goes by the person's id`() {
        profiles.person = Outcome.Ok(previewProfile.copy(isFollowing = true))
        model
        profiles.gate = CompletableDeferred()
        send(ProfileEvent.Follow(shown))
        assertEquals(listOf("Unfollow a"), server.asked)
        assertFalse(shown.isFollowing)
    }

    @Test
    fun `a refused follow keeps the page and says why`() {
        model
        server.refusal = offline
        send(ProfileEvent.Follow(shown))
        assertEquals(previewProfile, shown)
        assertEquals(offline, state.error)
    }

    @Test
    fun `it leads to the workouts and to one of them`() {
        model
        send(ProfileEvent.AllWorkouts(shown))
        send(ProfileEvent.Workout(shown, previewRun))
        assertEquals(
            listOf(
                Route.ProfileWorkouts("ana_runs", "Ana Maria Reis"),
                Route.ProfileWorkout("ana_runs", "s2", "Running", "Ana Maria Reis"),
            ),
            navigator.pushed,
        )
    }

    private fun newWorkouts() =
        ProfileWorkoutsViewModel(
            Route.ProfileWorkouts("ana_runs", "Ana Maria Reis"),
            LoadProfileWorkouts(profiles),
            navigator,
            clock,
        )

    private fun workouts() = newWorkouts().also { watch(it.state) }

    private fun ProfileWorkoutsViewModel.cards() =
        (state.value.page.content as Loadable.Content).value.cards.map { it.id }

    private fun ProfileWorkoutsViewModel.more() {
        onEvent(ProfileWorkoutsEvent.More)
        settle()
    }

    @Test
    fun `more adds the next page until there is none, and a card in both shows once`() {
        val list = workouts()
        assertEquals(listOf("s1"), list.cards())
        list.more()
        assertEquals(listOf("s1", "s2"), list.cards())
        assertNull((list.state.value.page.content as Loadable.Content).value.before)
        list.more()
        assertEquals(listOf("first", "before ${previewPushDay.endedAt}"), profiles.asked)
    }

    @Test
    fun `more that fails keeps the list and can be asked again`() {
        val list = workouts()
        profiles.refusal = offline
        list.more()
        assertEquals(offline, list.state.value.moreError)
        assertEquals(listOf("s1"), list.cards())
        profiles.refusal = null
        list.more()
        assertNull(list.state.value.moreError)
        assertEquals(listOf("s1", "s2"), list.cards())
    }

    @Test
    fun `coming back keeps the pages, and a pull starts again`() {
        val list = newWorkouts()
        val watcher = watch(list.state)
        list.more()
        cover(watcher)
        watch(list.state)
        assertEquals(listOf("s1", "s2"), list.cards())
        assertEquals(2, profiles.asked.size)
        list.onEvent(ProfileWorkoutsEvent.Refresh)
        settle()
        assertEquals(listOf("s1"), list.cards())
    }

    @Test
    fun `after a pull that failed, coming back reads again`() {
        val list = newWorkouts()
        val watcher = watch(list.state)
        profiles.refusal = offline
        list.onEvent(ProfileWorkoutsEvent.Refresh)
        settle()
        assertNotNull(list.state.value.page.stale)
        cover(watcher)
        watch(list.state)
        assertNotNull(list.state.value.page.stale)
        assertEquals(3, profiles.asked.size)
    }

    private fun workout() =
        ProfileWorkoutViewModel(
                Route.ProfileWorkout("ana_runs", "s1", "Push day", "Ana Maria Reis"),
                LoadProfileWorkout(profiles),
                navigator,
                clock,
            )
            .also { watch(it.state) }

    @Test
    fun `a workout opens with no card at all after the app was restarted`() {
        profiles.gate = CompletableDeferred()
        val page = workout()
        assertEquals(Loadable.Loading, page.state.value.page.content)
        assertEquals("Push day" to "Ana Maria Reis", page.state.value.title to page.state.value.author)
        profiles.gate?.complete(Unit)
        settle()
        assertEquals(Loadable.Content(previewPushDay), page.state.value.page.content)
    }

    @Test
    fun `it starts from the card that was tapped, and keeps it when the rest does not load`() {
        profiles.card = previewPushDay.copy(exercises = previewPushDay.exercises.take(1))
        profiles.refusal = offline
        val page = workout()
        assertEquals(Loadable.Content(profiles.card), page.state.value.page.content)
        assertNotNull(page.state.value.page.stale)
        profiles.refusal = null
        page.onEvent(ProfileWorkoutEvent.Refresh)
        settle()
        assertEquals(Loadable.Content(previewPushDay), page.state.value.page.content)
    }

    @Test
    fun `a coin opens its award over the profile and closes`() {
        model
        send(ProfileEvent.OpenAward(previewStreak))
        assertEquals(previewStreak, state.opened)
        send(ProfileEvent.CloseAward)
        assertNull(state.opened)
    }

    @Test
    fun `all of somebody's awards are a page of theirs, and your own are your awards`() {
        model
        send(ProfileEvent.AllAwards(shown))
        send(ProfileEvent.AllAwards(shown.copy(isSelf = true)))
        send(ProfileEvent.AllAwards(shown.copy(awards = SharedAwards.Hidden)))
        assertEquals(
            listOf(Route.ProfileAwards("ana_runs", "Ana Maria Reis"), Route.Section("awards")),
            navigator.pushed,
        )
    }
}
