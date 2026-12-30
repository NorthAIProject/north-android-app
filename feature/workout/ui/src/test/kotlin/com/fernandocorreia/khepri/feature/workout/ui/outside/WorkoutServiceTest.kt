package com.fernandocorreia.khepri.feature.workout.ui.outside

import android.app.Notification
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import com.fernandocorreia.khepri.feature.workout.ui.Gym
import com.fernandocorreia.khepri.feature.workout.ui.fullBody
import com.fernandocorreia.khepri.feature.workout.ui.navigation.WorkoutReturn
import javax.inject.Provider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class WorkoutServiceTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val dispatcher = StandardTestDispatcher()
    private val scope = TestScope(dispatcher)
    private val gym = Gym(scope, dispatcher)
    private val words = OngoingWorkout(context)

    private val returned by lazy {
        val background = scope.backgroundScope
        WorkoutReturn(gym.holder, gym.navigator, gym.presence, gym.signedIn, background, background)
    }

    // Not created: that is where Hilt would fill it in.
    private val service =
        Robolectric.buildService(WorkoutService::class.java).get().apply {
            holder = gym.holder
            ongoing = words
            presence = ServicePresence(context, WorkoutNotifications(context, words))
            workouts = Provider { returned }
        }

    /** What Android was handed with the last start. It shows it late, over anything posted meanwhile. */
    private val held: Notification
        get() = shadowOf(service).lastForegroundNotification

    @Before fun setUp() = Dispatchers.setMain(dispatcher)

    @After fun tearDown() = Dispatchers.resetMain()

    private suspend fun rest() {
        gym.holder.start("plan-1", 0, "Monday")
        requireNotNull(gym.holder.session.value).completeSet()
        scope.runCurrent()
    }

    private fun press(action: String) {
        service.onStartCommand(Intent(action), 0, 1)
        scope.runCurrent()
    }

    @Test
    fun `started again after a kill, with nobody in front, it picks the workout up`() = scope.runTest {
        val left = Workout(fullBody, gym.clock.instant())
        gym.store.saved = left
        service.onStartCommand(null, 0, 1)
        scope.runCurrent()
        assertEquals(left.startedAt, gym.holder.session.value?.workout?.value?.startedAt)
        assertFalse(shadowOf(service).isStoppedBySelf)
    }

    @Test
    fun `a rest skipped from the notification is over in the one it leaves behind`() = scope.runTest {
        rest()
        press(WorkoutService.SKIP_REST)
        assertEquals("Working", held.extras.getCharSequence(Notification.EXTRA_SUB_TEXT).toString())
    }

    @Test
    fun `a rest made longer there runs to its new end`() = scope.runTest {
        rest()
        val before = requireNotNull(gym.holder.session.value?.workout?.value?.restEnd?.endsAt)
        press(WorkoutService.LONGER_REST)
        assertEquals(before.plusSeconds(15).toEpochMilli(), held.`when`)
    }
}
