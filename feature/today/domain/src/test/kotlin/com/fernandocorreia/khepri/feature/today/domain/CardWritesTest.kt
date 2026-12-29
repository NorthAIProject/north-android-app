package com.fernandocorreia.khepri.feature.today.domain

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.Recovery
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.today.domain.model.BodyEntry
import com.fernandocorreia.khepri.feature.today.domain.model.FirstWeek
import com.fernandocorreia.khepri.feature.today.domain.model.Headline
import com.fernandocorreia.khepri.feature.today.domain.model.LighterDay
import com.fernandocorreia.khepri.feature.today.domain.model.Outreach
import com.fernandocorreia.khepri.feature.today.domain.repository.TodayCardsRepository
import com.fernandocorreia.khepri.feature.today.domain.usecase.AnswerOutreach
import com.fernandocorreia.khepri.feature.today.domain.usecase.ChooseLighterDay
import com.fernandocorreia.khepri.feature.today.domain.usecase.FinishFirstWeek
import com.fernandocorreia.khepri.feature.today.domain.usecase.LogBody
import com.fernandocorreia.khepri.feature.today.domain.usecase.MarkFirstWeekDay
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CardWritesTest {
    private val bus = FakeDataChangeBus()
    private val writes = immediateAccountWrites()
    private val refused = Outcome.Err(AppError.Network(interrupted = false))

    private fun emitted(write: suspend () -> Outcome<*>): List<DataScope> {
        bus.emitted.clear()
        runTest { write() }
        return bus.emitted.toList()
    }

    @Test
    fun `an answer tells the screens it changes`() {
        val cards = AnsweringCards(refused = null)
        val training = listOf(DataScope.Training, DataScope.Day)
        assertEquals(training, emitted { AnswerOutreach(cards, bus, writes)("o1", "today") })
        assertEquals(training, emitted { ChooseLighterDay(cards, bus, writes)(lighter = true) })
        assertEquals(listOf(DataScope.Day), emitted { MarkFirstWeekDay(cards, bus, writes)() })
        assertEquals(listOf(DataScope.Day), emitted { FinishFirstWeek(cards, bus, writes)() })
    }

    @Test
    fun `a refused answer tells nobody`() {
        val cards = AnsweringCards(refused)
        assertEquals(emptyList<DataScope>(), emitted { AnswerOutreach(cards, bus, writes)("o1", "today") })
        assertEquals(emptyList<DataScope>(), emitted { ChooseLighterDay(cards, bus, writes)(lighter = true) })
        assertEquals(emptyList<DataScope>(), emitted { MarkFirstWeekDay(cards, bus, writes)() })
        assertEquals(emptyList<DataScope>(), emitted { FinishFirstWeek(cards, bus, writes)() })
        assertEquals(emptyList<DataScope>(), emitted { LogBody({ refused }, bus, writes)(BodyEntry.Sore("quads", 2)) })
    }

    @Test
    fun `a target weight changes Body and Goal too, the rest only the day`() {
        val log = LogBody({ Outcome.Ok(Unit) }, bus, writes)
        assertEquals(listOf(DataScope.Nutrition, DataScope.Day), emitted { log(BodyEntry.TargetWeight(70.0)) })
        assertEquals(listOf(DataScope.Nutrition, DataScope.Day), emitted { log(BodyEntry.TargetWeight(null)) })
        listOf(BodyEntry.Sore("quads", 2), BodyEntry.ClearSore("quads"), BodyEntry.Pressure(122, 79)).forEach {
            assertEquals(listOf(DataScope.Day), emitted { log(it) }, it.toString())
        }
    }
}

/** Answers every write, or refuses every one with [refused]. */
private class AnsweringCards(private val refused: Outcome.Err?) : TodayCardsRepository {
    private val week =
        FirstWeek("active", 1, 7, emptyList(), doneToday = false, doneCount = 0, action = null, review = null)

    override suspend fun firstWeek() = refused ?: Outcome.Ok(week)

    override suspend fun markDayDone() = refused ?: Outcome.Ok(week)

    override suspend fun finishWeek() = refused ?: Outcome.Ok(week)

    override suspend fun outreach(): Outcome<Outreach?> = refused ?: Outcome.Ok(null)

    override suspend fun answer(id: String, action: String) =
        refused ?: Outcome.Ok(Outreach(id, "missed_session", "Body", emptyList(), "Moved."))

    override suspend fun lighterDay() = chooseLighter(lighter = false)

    override suspend fun chooseLighter(lighter: Boolean) =
        refused ?: Outcome.Ok(LighterDay(offered = false, session = null, reason = null, lighter, byCoach = false))

    override suspend fun recovery(): Outcome<Recovery?> = refused ?: Outcome.Ok(null)

    override suspend fun news(): Outcome<List<Headline>> = refused ?: Outcome.Ok(emptyList())
}
