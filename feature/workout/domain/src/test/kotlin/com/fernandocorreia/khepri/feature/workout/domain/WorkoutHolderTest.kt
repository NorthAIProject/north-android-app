package com.fernandocorreia.khepri.feature.workout.domain

import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.common.WorkoutDays
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.WorkoutDay
import com.fernandocorreia.khepri.core.testing.TestDispatcherProvider
import com.fernandocorreia.khepri.feature.workout.domain.model.OwedEnd
import java.time.Duration
import javax.inject.Provider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WorkoutHolderTest {
    private val account = MutableStateFlow<String?>("a")
    private var day: Outcome<WorkoutDay> = Outcome.Ok(fullBody)
    private val signedIn =
        object : SignedInState {
            override val account = this@WorkoutHolderTest.account
        }

    /** A holder over [gym]; another one is another process. */
    private fun TestScope.holder(gym: Gym) =
        WorkoutHolder(
            Provider { WorkoutDays { _, _, _ -> day } },
            Provider { gym.ports },
            Provider { signedIn },
            gym.clock,
            TestDispatcherProvider(StandardTestDispatcher(testScheduler)),
            backgroundScope,
        )

    @Test
    fun `starting twice is one workout`() = runTest {
        val gym = Gym(this)
        val holder = holder(gym)
        val answers = List(2) { async { holder.start("plan", 0, "Monday") } }.awaitAll()
        runCurrent()
        assertEquals(List(2) { Outcome.Ok(Unit) }, answers)
        assertEquals(listOf("start Monday"), gym.timer.calls)
    }

    @Test
    fun `a killed app's workout is picked up, and starting a day opens it`() = runTest {
        val gym = Gym(this)
        holder(gym).start("plan", 0, "Monday")
        runCurrent()
        val next = holder(gym)
        assertEquals(Outcome.Ok(Unit), next.start("plan", 1, "Friday"))
        runCurrent()
        assertEquals("Monday", next.session.value?.workout?.value?.day?.weekday)
        assertEquals(listOf("start Monday"), gym.timer.calls)
    }

    @Test
    fun `with nothing left there is nothing to pick up`() = runTest {
        val holder = holder(Gym(this))
        holder.restore()
        assertNull(holder.session.value)
    }

    @Test
    fun `one that is over makes way, and can be let go`() = runTest {
        val gym = Gym(this)
        val holder = holder(gym)
        holder.start("plan", 0, "Monday")
        val first = holder.session.value
        holder.close()
        assertEquals(first, holder.session.value)
        first?.finish()
        runCurrent()
        holder.start("plan", 0, "Monday")
        assertTrue(holder.session.value !== first)
        holder.session.value?.finish()
        holder.close()
        assertNull(holder.session.value)
    }

    @Test
    fun `a day that cannot be read, or has nothing in it, starts nothing`() = runTest {
        val gym = Gym(this)
        val holder = holder(gym)
        day = Outcome.Err(offline)
        assertEquals(day, holder.start("plan", 0, "Monday"))
        day = Outcome.Ok(fullBody.copy(exercises = emptyList()))
        assertEquals(Outcome.Err(AppError.NotFound(null)), holder.start("plan", 0, "Monday"))
        assertTrue(gym.timer.calls.isEmpty())
        assertNull(gym.store.saved)
    }

    @Test
    fun `signing out leaves nothing on screen, and the next account starts clean`() = runTest {
        val gym = Gym(this)
        val holder = holder(gym)
        holder.start("plan", 0, "Monday")
        holder.session.value?.completeSet()
        runCurrent()
        account.value = null
        holder.afterLogout(SignOutReason.Unauthorized)
        assertNull(holder.session.value)
        assertTrue(gym.presence.ended)
        assertNull(gym.alerts.waiting)
        assertEquals(Outcome.Err(AppError.SignedOut), holder.start("plan", 0, "Monday"))
        // The same account again: its workout was kept.
        account.value = "a"
        holder.restore()
        assertEquals(2, holder.session.value?.workout?.value?.setNumber)
    }

    @Test
    fun `an end a killed app still owed is told at the next launch`() = runTest {
        val gym = Gym(this)
        gym.owed.add(OwedEnd("s0", gym.now, gym.now, Duration.ofMinutes(5), discarded = false))
        holder(gym).restore()
        runCurrent()
        assertEquals(listOf("stop s0"), gym.timer.calls)
        assertTrue(gym.owed.kept.isEmpty())
    }

    @Test
    fun `signing out on purpose stops the server's timer, and what is still running writes nothing`() = runTest {
        val gym = Gym(this)
        val holder = holder(gym)
        holder.start("plan", 0, "Monday")
        runCurrent()
        val left = requireNotNull(holder.session.value)
        holder.beforeLogout()
        assertEquals("cancel s1", gym.timer.calls.last())
        account.value = null
        holder.afterLogout(SignOutReason.Explicit)
        gym.store.clear()
        left.completeSet(set(20.0, 8))
        runCurrent()
        assertNull(gym.store.saved)
    }

    @Test
    fun `the next workout waits for one just closed to be over on the server`() = runTest {
        val gym = Gym(this)
        val holder = holder(gym)
        gym.timer.gate = CompletableDeferred()
        holder.start("plan", 0, "Monday")
        runCurrent()
        requireNotNull(holder.session.value).discard()
        holder.close()
        holder.start("plan", 0, "Monday")
        runCurrent()
        assertEquals(1, gym.timer.calls.size)
        gym.timer.gate?.complete(Unit)
        runCurrent()
        assertEquals(listOf("cancel s1", "start Monday"), gym.timer.calls.drop(1))
    }
}
