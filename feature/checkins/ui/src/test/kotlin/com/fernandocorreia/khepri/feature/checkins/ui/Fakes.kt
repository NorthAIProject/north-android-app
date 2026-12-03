package com.fernandocorreia.khepri.feature.checkins.ui

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInCelebration
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInForm
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInMoment
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInReply
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInStreak
import com.fernandocorreia.khepri.feature.checkins.domain.model.GoalOption
import com.fernandocorreia.khepri.feature.checkins.domain.model.SavedCheckIn
import com.fernandocorreia.khepri.feature.checkins.domain.model.TodayCheckIns
import com.fernandocorreia.khepri.feature.checkins.domain.repository.CheckInRepository
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred

/**
 * Answers are set by hand; every call is counted. A gate, when set, holds that call until completed. A save that
 * succeeds is what the next load returns, as on the server, with [streakAfterSave] when set.
 */
class FakeCheckInRepository : CheckInRepository {
    var todayResult: Outcome<SavedCheckIn?> = Outcome.Ok(null)
    var streak: CheckInStreak = CheckInStreak.None
    var streakAfterSave: CheckInStreak? = null
    var goalsResult: Outcome<List<GoalOption>> = Outcome.Ok(goals)
    var saveResult: Outcome<SavedCheckIn> = Outcome.Ok(created)
    var replyResult: Outcome<CheckInReply?> = Outcome.Ok(note)
    var loads = 0
    val saves = mutableListOf<CheckInForm>()
    var replies = 0
    var loadGate: CompletableDeferred<Unit>? = null
    var saveGate: CompletableDeferred<Unit>? = null
    var replyGate: CompletableDeferred<Unit>? = null

    override suspend fun today(): Outcome<TodayCheckIns> {
        loads++
        loadGate?.await()
        return when (val result = todayResult) {
            is Outcome.Ok -> Outcome.Ok(TodayCheckIns(result.value, streak))
            is Outcome.Err -> result
        }
    }

    override suspend fun saveToday(form: CheckInForm): Outcome<SavedCheckIn> {
        saves += form
        saveGate?.await()
        return saveResult.also { result ->
            if (result is Outcome.Ok) {
                todayResult = Outcome.Ok(result.value.copy(celebration = null))
                streakAfterSave?.let { streak = it }
            }
        }
    }

    override suspend fun reply(): Outcome<CheckInReply?> {
        replies++
        replyGate?.await()
        return replyResult
    }

    override suspend fun goals(): Outcome<List<GoalOption>> = goalsResult
}

class FakeNavigator : Navigator {
    val opened = mutableListOf<AppDestination>()
    val closed = mutableListOf<Route>()
    var pops = 0

    override fun open(destination: AppDestination) {
        opened += destination
    }

    override fun open(link: String): Boolean = false

    override fun push(route: Route) = Unit

    override fun pop() {
        pops++
    }

    override fun close(route: Route) {
        closed += route
    }

    override fun popToRoot() = Unit

    override fun select(tab: AppTab) = Unit
}

val TODAY: LocalDate = LocalDate.of(2026, 12, 2)

val goals = listOf(GoalOption("g1", "Run a half marathon"), GoalOption("g2", "Sleep before 23:00"))

/** Today's check-in as filed this morning, on the phone, with every field. */
val filed =
    SavedCheckIn(
        id = "c1",
        date = TODAY,
        mood = 4,
        energy = 2,
        stress = 3,
        sleepQuality = 5,
        wins = "Long run done.",
        challenges = "Rain all morning.",
        notes = "Legs heavy.",
        tags = listOf("travel", "race week"),
        relatedGoalId = "g1",
        relatedGoalTitle = "Run a half marathon",
        source = "ios",
        createdAt = Instant.parse("2026-12-02T07:30:00Z"),
        updatedAt = Instant.parse("2026-12-02T20:15:00Z"),
    )

val moment = CheckInMoment("streak", "A full week", "Seven days in a row. One rest day earned.")

/** The answer to the save that created today's check-in. */
val created =
    filed.copy(
        mood = 3,
        energy = 3,
        stress = null,
        sleepQuality = null,
        wins = "",
        challenges = "",
        notes = "",
        tags = emptyList(),
        relatedGoalId = null,
        relatedGoalTitle = null,
        source = "android",
        updatedAt = filed.createdAt,
        celebration = CheckInCelebration(moment),
    )

val note = CheckInReply("Your mood follows your sleep. Protect tonight's.", isPattern = true)
