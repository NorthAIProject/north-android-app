package com.fernandocorreia.khepri.shortcuts

import com.fernandocorreia.khepri.core.common.DayAtAGlance
import com.fernandocorreia.khepri.core.common.DayNumbers
import com.fernandocorreia.khepri.core.common.SessionOutlook
import com.fernandocorreia.khepri.core.common.SessionReading
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.widgets.domain.model.Glance
import com.fernandocorreia.khepri.feature.widgets.domain.model.HeldMood
import com.fernandocorreia.khepri.feature.widgets.domain.repository.WidgetRepository
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.LogGlass
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.WidgetTaps
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WaterShortcutTest {
    private val offline = AppError.Network(interrupted = false)
    private val outlook = MutableStateFlow(SessionOutlook.SignedIn)
    private val glasses = mutableListOf<Int>()
    private var answer: Outcome<Unit> = Outcome.Ok(Unit)
    private var numbers: Outcome<DayNumbers> = Outcome.Ok(DayNumbers(3, isCheckedIn = true, 750, 2000))
    private var gate: CompletableDeferred<Unit>? = null

    private val session =
        object : SessionReading {
            override val outlook = this@WaterShortcutTest.outlook
        }
    private val day =
        object : DayAtAGlance {
            override suspend fun read() = numbers

            override suspend fun logWater(ml: Int): Outcome<Unit> {
                glasses += ml
                gate?.await()
                return answer
            }
        }
    private val nothingStored =
        object : WidgetRepository {
            override fun glance() = flowOf<Glance?>(null)

            override suspend fun keep(glance: Glance) = Outcome.Ok(Unit)

            override suspend fun forgetDay() = Unit

            override fun mood() = flowOf<HeldMood?>(null)

            override suspend fun hold(mood: HeldMood?) = Unit
        }
    private val water = WaterShortcut(session, LogGlass(day, nothingStored, WidgetTaps { session }), day)

    @Test
    fun `a glass is logged, and the day's total said`() = runTest {
        assertEquals(WaterSaid.Logged(ml = 250, today = 750), water())
        assertEquals(listOf(250), glasses)
    }

    @Test
    fun `without the total it still says that it was logged`() = runTest {
        numbers = Outcome.Err(offline)
        assertEquals(WaterSaid.Logged(ml = 250, today = null), water())
    }

    @Test
    fun `one that was not saved is said, and not tried again`() = runTest {
        answer = Outcome.Err(offline)
        assertEquals(WaterSaid.NotSaved, water())
        assertEquals(1, glasses.size)
    }

    @Test
    fun `a session that turns out to be over is not a glass that was logged`() = runTest {
        answer = Outcome.Err(AppError.SignedOut)
        gate = CompletableDeferred()
        val said = async { water() }
        runCurrent()
        outlook.value = SessionOutlook.SignedOut
        gate?.complete(Unit)
        assertEquals(WaterSaid.SignInFirst, said.await())
    }

    @Test
    fun `two taps log one glass`() = runTest {
        gate = CompletableDeferred()
        val first = async { water() }
        runCurrent()
        assertNull(water())
        gate?.complete(Unit)
        assertEquals(WaterSaid.Logged(ml = 250, today = 750), first.await())
        assertEquals(1, glasses.size)
    }

    @Test
    fun `signed out it asks to sign in, and a session that cannot be read is not that`() = runTest {
        outlook.value = SessionOutlook.SignedOut
        assertEquals(WaterSaid.SignInFirst, water())
        outlook.value = SessionOutlook.Reading
        assertEquals(WaterSaid.NotSaved, water())
        assertEquals(emptyList<Int>(), glasses)
    }
}
