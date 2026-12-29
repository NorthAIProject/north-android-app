package com.fernandocorreia.khepri.feature.today.ui

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.Recovery
import com.fernandocorreia.khepri.core.model.RecoverySignal
import com.fernandocorreia.khepri.core.model.UsualState
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.today.domain.model.FirstWeek
import com.fernandocorreia.khepri.feature.today.domain.model.FirstWeekDay
import com.fernandocorreia.khepri.feature.today.domain.model.Headline
import com.fernandocorreia.khepri.feature.today.domain.model.LighterDay
import com.fernandocorreia.khepri.feature.today.domain.model.Outreach
import com.fernandocorreia.khepri.feature.today.domain.model.TodayGoal
import com.fernandocorreia.khepri.feature.today.domain.repository.TodayCardsRepository
import com.fernandocorreia.khepri.feature.today.domain.usecase.AnswerOutreach
import com.fernandocorreia.khepri.feature.today.domain.usecase.ChooseLighterDay
import com.fernandocorreia.khepri.feature.today.domain.usecase.MarkFirstWeekDay
import com.fernandocorreia.khepri.feature.today.domain.usecase.TodayCardReads
import com.fernandocorreia.khepri.feature.today.ui.today.CardsHolder
import kotlinx.coroutines.CompletableDeferred

internal val OFFLINE = Outcome.Err(AppError.Network(interrupted = false))

internal fun firstWeek(day: Int = 3, done: Set<Int> = setOf(1), status: String = "active") =
    FirstWeek(
        status = status,
        day = day,
        totalDays = 7,
        days = (1..7).map { FirstWeekDay(it, it in done) },
        doneToday = day in done,
        doneCount = done.size,
        action = "Wind down 30 minutes before bed, then log how you slept.",
        review = null,
    )

internal val missedSession =
    Outreach(
        "o1",
        "missed_session",
        "Thursday's Upper B didn't happen. Today is free if you want it, or let it go.",
        listOf("today", "let_go"),
        outcome = null,
    )

internal val lighterOffer =
    LighterDay(
        offered = true,
        session = "Lower body",
        reason = "Heart rate variability is below your usual: 38ms, usually 51ms–53ms.",
        lighter = false,
        byCoach = false,
    )

internal val lowRecovery =
    Recovery(
        points = 24,
        label = "Under your usual",
        isStrained = true,
        signals =
            listOf(
                RecoverySignal("hrv", "Heart rate variability", "38ms", UsualState.Below),
                RecoverySignal("resting-heart-rate", "Resting heart rate", "60bpm", UsualState.Above),
                RecoverySignal("sleep", "Sleep", "7.6h", UsualState.Usual),
            ),
    )

internal val activeGoals =
    listOf(
        TodayGoal("g1", "Run 10 km", "fitness", progress = 0, milestonesDone = 0, milestonesTotal = 3),
        TodayGoal("g2", "Finish the Portuguese course", "learning", null, milestonesDone = 1, milestonesTotal = 4),
        TodayGoal("g3", "Call home every week", "family", null, milestonesDone = 0, milestonesTotal = 0),
    )

internal val someNews =
    listOf(
        Headline("Short naps help more than long ones, a study of 3,000 people finds", "BBC", "https://example.com/1"),
        Headline("What zone 2 is for", "Guardian", "https://example.com/2"),
    )

/** By default no card has anything to say. Reads and writes are recorded; a gate named after a read holds it back. */
internal class FakeTodayCards : TodayCardsRepository {
    var week: Outcome<FirstWeek> = Outcome.Ok(firstWeek(status = "none"))
    var message: Outcome<Outreach?> = Outcome.Ok(null)
    var lighter: Outcome<LighterDay> =
        Outcome.Ok(LighterDay(offered = false, session = null, reason = null, lighter = false, byCoach = false))
    var body: Outcome<Recovery?> = Outcome.Ok(null)
    var headlines: Outcome<List<Headline>> = Outcome.Ok(emptyList())

    var doneAnswer: Outcome<FirstWeek> = Outcome.Ok(firstWeek(done = setOf(1, 3)))
    var finishAnswer: Outcome<FirstWeek> = OFFLINE
    var messageAnswer: Outcome<Outreach> =
        Outcome.Ok(missedSession.copy(actions = emptyList(), outcome = "Moved: it's on today."))
    var lighterAnswer: Outcome<LighterDay> = Outcome.Ok(lighterOffer.copy(offered = false, lighter = true))

    val calls = mutableListOf<String>()
    val gates = mutableMapOf<String, CompletableDeferred<Unit>>()

    fun hold(call: String) = CompletableDeferred<Unit>().also { gates[call] = it }

    /** Answers with what is set when the call was made, as a server that read it then would. */
    private suspend fun <T> answer(call: String, value: T): T {
        calls += call
        gates[call]?.await()
        return value
    }

    override suspend fun firstWeek() = answer("week", week)

    override suspend fun markDayDone() = answer("done", doneAnswer)

    override suspend fun finishWeek() = answer("finish", finishAnswer)

    override suspend fun outreach() = answer("message", message)

    override suspend fun answer(id: String, action: String) = answer("answer $id $action", messageAnswer)

    override suspend fun lighterDay() = answer("lighter", lighter)

    override suspend fun chooseLighter(lighter: Boolean) = answer("choose $lighter", lighterAnswer)

    override suspend fun recovery() = answer("recovery", body)

    override suspend fun news() = answer("news", headlines)

    fun holder(bus: FakeDataChangeBus): CardsHolder.Factory {
        val writes = immediateAccountWrites()
        return CardsHolder.Factory(
            TodayCardReads(this),
            MarkFirstWeekDay(this, bus, writes),
            AnswerOutreach(this, bus, writes),
            ChooseLighterDay(this, bus, writes),
        )
    }
}
