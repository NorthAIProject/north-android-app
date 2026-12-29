package com.fernandocorreia.khepri.feature.today.ui.today

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.feature.today.domain.model.Headline
import com.fernandocorreia.khepri.feature.today.ui.FakeTodayCards
import com.fernandocorreia.khepri.feature.today.ui.OFFLINE
import com.fernandocorreia.khepri.feature.today.ui.TODAY
import com.fernandocorreia.khepri.feature.today.ui.firstWeek
import com.fernandocorreia.khepri.feature.today.ui.lighterOffer
import com.fernandocorreia.khepri.feature.today.ui.lowRecovery
import com.fernandocorreia.khepri.feature.today.ui.missedSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class CardsHolderTest {
    private val dispatcher = StandardTestDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val cards = FakeTodayCards()
    private val holder = cards.holder(FakeDataChangeBus()).create(scope)
    private val state
        get() = holder.state.value

    @AfterEach fun stop() = scope.cancel()

    private fun settle() = dispatcher.scheduler.runCurrent()

    private fun pass(ms: Long) {
        dispatcher.scheduler.advanceTimeBy(ms)
        settle()
    }

    private fun refresh() {
        holder.refresh(TODAY)
        settle()
    }

    private fun full() {
        cards.week = Outcome.Ok(firstWeek())
        cards.message = Outcome.Ok(missedSession)
        cards.lighter = Outcome.Ok(lighterOffer)
        cards.body = Outcome.Ok(lowRecovery)
        cards.headlines = Outcome.Ok(listOf(Headline("Naps", "BBC", "https://example.com")))
    }

    @Test
    fun `the cards appear together once all have answered`() {
        full()
        val news = cards.hold("news")
        refresh()
        assertEquals(CardsState(), state)
        news.complete(Unit)
        settle()
        assertEquals(firstWeek(), state.firstWeek)
        assertEquals(missedSession, state.outreach)
        assertEquals(lighterOffer, state.lighterDay)
        assertEquals(lowRecovery, state.recovery)
        assertEquals("Naps", state.news.single().title)
    }

    @Test
    fun `after two seconds the ones that answered appear, and the late one joins`() {
        full()
        val news = cards.hold("news")
        refresh()
        pass(1_999)
        assertEquals(CardsState(), state)
        pass(1)
        assertEquals(missedSession, state.outreach)
        assertEquals(emptyList<Headline>(), state.news)
        news.complete(Unit)
        settle()
        assertEquals("Naps", state.news.single().title)
    }

    @Test
    fun `a failed read keeps the card, an empty answer removes it`() {
        full()
        refresh()
        cards.week = OFFLINE
        cards.message = OFFLINE
        cards.lighter = OFFLINE
        cards.body = OFFLINE
        cards.headlines = OFFLINE
        val before = state
        refresh()
        assertEquals(before, state)
        cards.message = Outcome.Ok(null)
        cards.body = Outcome.Ok(null)
        cards.headlines = Outcome.Ok(emptyList())
        refresh()
        assertNull(state.outreach)
        assertNull(state.recovery)
        assertEquals(emptyList<Headline>(), state.news)
        assertEquals(firstWeek(), state.firstWeek)
    }

    @Test
    fun `a new day drops the old day's cards`() {
        full()
        refresh()
        assertNotNull(state.outreach)
        cards.message = OFFLINE
        cards.lighter = OFFLINE
        cards.week = Outcome.Ok(firstWeek(day = 4))
        holder.refresh(TODAY.plusDays(1))
        settle()
        assertNull(state.outreach)
        assertNull(state.lighterDay)
        assertEquals(4, state.firstWeek?.day)
        val calls = cards.calls.size
        holder.answer("today")
        settle()
        assertEquals(calls, cards.calls.size)
    }

    @Test
    fun `a read that began before an answer does not undo it`() {
        full()
        refresh()
        val read = cards.hold("message")
        refresh()
        holder.answer("today")
        settle()
        assertEquals("Moved: it's on today.", state.outreach?.outcome)
        read.complete(Unit)
        settle()
        assertEquals("Moved: it's on today.", state.outreach?.outcome)
    }

    @Test
    fun `a refresh during an answer leaves that card to the answer`() {
        full()
        refresh()
        val sent = cards.hold("answer o1 today")
        holder.answer("today")
        settle()
        cards.calls.clear()
        refresh()
        assertEquals(setOf("week", "lighter", "recovery", "news"), cards.calls.toSet())
        sent.complete(Unit)
        settle()
        assertEquals("Moved: it's on today.", state.outreach?.outcome)
    }

    @Test
    fun `a double tap answers once`() {
        full()
        refresh()
        val sent = cards.hold("answer o1 today")
        val chosen = cards.hold("choose true")
        val done = cards.hold("done")
        cards.calls.clear()
        repeat(2) {
            holder.answer("today")
            holder.chooseLighter(true)
            holder.markDone()
            settle()
        }
        assertEquals(TodayCard.entries.take(3).toSet(), state.sending)
        listOf(sent, chosen, done).forEach { it.complete(Unit) }
        settle()
        assertEquals(emptySet<TodayCard>(), state.sending)
        // Answered and done, a third tap has nothing to say.
        holder.answer("today")
        holder.markDone()
        settle()
        assertEquals(listOf("answer o1 today", "choose true", "done"), cards.calls.sorted())
    }

    @Test
    fun `a failed Done keeps the week and says why, until the next try`() {
        full()
        cards.doneAnswer = OFFLINE
        refresh()
        holder.markDone()
        settle()
        assertEquals(firstWeek(), state.firstWeek)
        assertEquals(OFFLINE.error, state.errors[TodayCard.FirstWeek])
        cards.doneAnswer = Outcome.Ok(firstWeek(done = setOf(1, 3)))
        holder.markDone()
        settle()
        assertEquals(true, state.firstWeek?.doneToday)
        assertEquals(emptyMap<TodayCard, AppError>(), state.errors)
    }

    @Test
    fun `a message answered elsewhere is read again and says why`() {
        full()
        refresh()
        val conflict = AppError.Conflict("Already answered.", newerVersionJson = null)
        cards.messageAnswer = Outcome.Err(conflict)
        cards.message = Outcome.Ok(missedSession.copy(actions = emptyList(), outcome = "Let go."))
        holder.answer("today")
        settle()
        assertEquals("Let go.", state.outreach?.outcome)
        assertEquals(conflict, state.errors[TodayCard.Outreach])
        refresh()
        assertEquals(emptyMap<TodayCard, AppError>(), state.errors)
    }

    @Test
    fun `signed out shows nothing`() {
        full()
        refresh()
        cards.lighterAnswer = Outcome.Err(AppError.SignedOut)
        holder.chooseLighter(true)
        settle()
        assertEquals(emptyMap<TodayCard, AppError>(), state.errors)
        assertEquals(emptySet<TodayCard>(), state.sending)
        assertEquals(lighterOffer, state.lighterDay)
    }

    @Test
    fun `an outreach about recovery hides the lighter day, one about a session does not`() {
        full()
        refresh()
        assertEquals(lighterOffer, state.shownLighterDay)
        cards.message = Outcome.Ok(missedSession.copy(trigger = "low_recovery"))
        refresh()
        assertNull(state.shownLighterDay)
    }
}
