package com.fernandocorreia.khepri.feature.workout.ui.navigation

import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import com.fernandocorreia.khepri.feature.workout.ui.Gym
import com.fernandocorreia.khepri.feature.workout.ui.fullBody
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WorkoutReturnTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val scope = TestScope(dispatcher)
    private val gym = Gym(scope, dispatcher)

    private fun launch() =
        WorkoutReturn(
            gym.holder,
            gym.navigator,
            gym.presence,
            gym.signedIn,
            scope.backgroundScope,
            scope.backgroundScope,
        )

    @Test
    fun `a workout a killed app left opens at launch, and again when its account signs back in`() = scope.runTest {
        val left = Workout(fullBody, gym.clock.instant())
        gym.store.saved = left
        launch()
        assertEquals(listOf<Route>(Route.Workout), gym.navigator.pushed)
        assertEquals(left, gym.presence.shown)
        gym.account.value = null
        gym.holder.afterLogout(SignOutReason.Unauthorized)
        gym.account.value = "ana"
        assertEquals(2, gym.navigator.pushed.size)
    }

    @Test
    fun `with none left, or nobody signed in, nothing opens`() = scope.runTest {
        gym.account.value = null
        gym.store.saved = Workout(fullBody, gym.clock.instant())
        gym.presence.shown = gym.store.saved
        launch()
        assertTrue(gym.navigator.pushed.isEmpty())
        assertNull(gym.presence.shown, "a killed app's notification is taken away")
        gym.store.saved = null
        gym.account.value = "ana"
        assertTrue(gym.navigator.pushed.isEmpty())
    }
}
