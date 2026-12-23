package com.fernandocorreia.khepri.feature.progress.domain

import com.fernandocorreia.khepri.feature.progress.domain.model.BalanceWeek
import com.fernandocorreia.khepri.feature.progress.domain.model.DoseBand
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftHistory
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftPoint
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftStatus
import com.fernandocorreia.khepri.feature.progress.domain.model.LoadPosition
import com.fernandocorreia.khepri.feature.progress.domain.model.LoadWeek
import com.fernandocorreia.khepri.feature.progress.domain.model.MuscleDose
import com.fernandocorreia.khepri.feature.progress.domain.model.PlanAdherence
import com.fernandocorreia.khepri.feature.progress.domain.model.PlanWeek
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsState
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.domain.model.TrainingBalance
import com.fernandocorreia.khepri.feature.progress.domain.model.WeekVerdict
import com.fernandocorreia.khepri.feature.progress.domain.model.WeeklyLoad
import java.time.LocalDate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The display rules of iOS `TrainingStatsStore` and the web's `balance.ts`, `plan.ts` and `links.ts`. */
class TrainingStatsRulesTest {
    private val monday = LocalDate.of(2026, 10, 26)

    private fun week(index: Int, vararg muscles: MuscleDose) =
        BalanceWeek(monday.plusWeeks(index.toLong()), muscles.toList())

    private fun balance(weeks: List<BalanceWeek>) =
        TrainingBalance(
            units = StatsUnits.Metric,
            weeks = weeks,
            pairs = emptyList(),
            load = WeeklyLoad(StatsState.Ready, emptyList(), emptyList(), LoadPosition.None, ""),
            unmappedSets = 0,
            state = StatsState.Ready,
            needs = emptyList(),
            read = "",
        )

    private fun dose(sets: Double = 0.0, planned: Double? = null, previous: Double = 0.0) =
        MuscleDose("quads", "Quads", sets, planned, planned?.times(0.8), planned?.times(1.2), previous)

    private fun lift(state: StatsState, points: Int) =
        LiftHistory(
            key = "bench-press",
            name = "Bench Press",
            slug = "bench-press",
            status = LiftStatus.Holding,
            statusText = "Holding",
            sessionsSinceRecord = 3,
            slopePctPerWeek = null,
            state = state,
            needs = emptyList(),
            points = List(points) { LiftPoint(monday.plusDays(it.toLong()), 90.0, isRecord = false) },
            read = "",
        )

    @Test
    fun `the week shown first is the last finished one, and the last week is always the running one`() {
        val weeks = List(4) { week(it) }
        val four = balance(weeks)
        assertEquals(weeks[2], four.defaultWeek)
        assertEquals(weeks[3], four.runningWeek)
        assertTrue(four.isRunning(weeks[3]))
        assertFalse(four.isRunning(weeks[2]))
    }

    @Test
    fun `one week is the running week and is the one shown, and no weeks show none`() {
        val only = balance(listOf(week(0)))
        assertEquals(only.weeks.single(), only.defaultWeek)
        assertTrue(only.isRunning(only.weeks.single()))
        assertNull(only.lastFinishedWeek)
        assertNull(balance(emptyList()).defaultWeek)
        assertNull(balance(emptyList()).runningWeek)
    }

    @Test
    fun `a ready lift draws its line from two points`() {
        assertFalse(lift(StatsState.Ready, points = 1).showsLine)
        assertTrue(lift(StatsState.Ready, points = 2).showsLine)
    }

    @Test
    fun `a lift short of data draws its line from six points`() {
        assertFalse(lift(StatsState.NeedsData, points = 5).showsLine)
        assertTrue(lift(StatsState.NeedsData, points = 6).showsLine)
    }

    @Test
    fun `a state this build does not know is drawn like a ready one`() {
        assertFalse(StatsState.Other.isShort)
        assertFalse(StatsState.Ready.isShort)
        assertTrue(StatsState.NeedsData.isShort)
        assertTrue(lift(StatsState.Other, points = 2).showsLine)
        assertFalse(lift(StatsState.Other, points = 1).showsLine)
    }

    @Test
    fun `a band is drawn only when the plan asked something of the muscle`() {
        assertEquals(DoseBand(3.2, 4.8), dose(planned = 4.0).band)
        assertNull(dose(planned = 0.0).band)
        assertNull(dose(planned = null).band)
        assertNull(MuscleDose("abs", "Abs", 1.0, planned = 2.0, plannedLow = null, plannedHigh = 2.4, 0.0).band)
    }

    @Test
    fun `a muscle the plan left out is outside it, and a week with no plan says nothing`() {
        assertTrue(dose(planned = 0.0).isOutsidePlan)
        assertFalse(dose(planned = 4.0).isOutsidePlan)
        assertFalse(dose(planned = null).isOutsidePlan)
    }

    @Test
    fun `a muscle with nothing trained, planned or done the week before has no row`() {
        val trained = dose(sets = 1.6)
        val planned = dose(planned = 4.0)
        val before = dose(previous = 2.0)
        val nothing = dose()
        val outside = dose(planned = 0.0)
        assertEquals(listOf(trained, planned, before), week(0, trained, planned, nothing, before, outside).shownMuscles)
    }

    @Test
    fun `the running week is never judged`() {
        val weeks = listOf(planWeek(planned = 3, done = 3), planWeek(planned = 3, done = 0))
        assertEquals(listOf(WeekVerdict.OnTarget, WeekVerdict.Running), plan(weeks).judgedWeeks.map { it.verdict })
        assertEquals(
            listOf(WeekVerdict.Running),
            plan(listOf(planWeek(planned = 0, done = 0))).judgedWeeks.map { it.verdict },
        )
    }

    @Test
    fun `a week with nothing planned is empty, never missed`() {
        val weeks =
            listOf(
                planWeek(planned = 0, done = 0),
                planWeek(planned = 0, done = 2),
                planWeek(planned = 2, done = 1),
                planWeek(planned = 2, done = 2),
                planWeek(planned = 2, done = 3),
                planWeek(planned = 2, done = 0),
            )
        assertEquals(
            listOf(
                WeekVerdict.Empty,
                WeekVerdict.Empty,
                WeekVerdict.Short,
                WeekVerdict.OnTarget,
                WeekVerdict.OnTarget,
                WeekVerdict.Running,
            ),
            plan(weeks).judgedWeeks.map { it.verdict },
        )
        assertEquals(weeks, plan(weeks).judgedWeeks.map { it.week })
        assertEquals(emptyList<WeekVerdict>(), plan(emptyList()).judgedWeeks.map { it.verdict })
    }

    @Test
    fun `the usual week stops at the last finished week and skips weeks before the first set`() {
        val weekly =
            listOf(
                LoadWeek(monday, sets = 0, baseline = 0.0),
                LoadWeek(monday.plusWeeks(1), sets = 8, baseline = 8.7),
                LoadWeek(monday.plusWeeks(2), sets = 17, baseline = 11.2),
                LoadWeek(monday.plusWeeks(3), sets = 14, baseline = 13.5),
            )
        val load = WeeklyLoad(StatsState.Ready, emptyList(), weekly, LoadPosition.Above, "")
        assertEquals(weekly.subList(1, 3), load.usualWeeks)
        assertEquals(emptyList<LoadWeek>(), load.copy(weekly = weekly.takeLast(1)).usualWeeks)
        assertEquals(emptyList<LoadWeek>(), load.copy(weekly = emptyList()).usualWeeks)
    }

    private var nextWeek = 0L

    private fun planWeek(planned: Int, done: Int) =
        PlanWeek(monday.plusWeeks(nextWeek++), planned, done, setsPrescribed = 0, setsDone = 0, onTarget = false)

    private fun plan(weeks: List<PlanWeek>) =
        PlanAdherence(
            hasPlan = true,
            state = StatsState.Ready,
            needs = emptyList(),
            weeks = weeks,
            sessionsPct = null,
            setsPct = null,
            weeksOnTarget = 0,
            weeksCounted = 0,
            revisions = emptyList(),
            read = "",
        )
}
