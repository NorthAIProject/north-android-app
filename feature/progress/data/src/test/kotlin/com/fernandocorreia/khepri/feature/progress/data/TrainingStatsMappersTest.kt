package com.fernandocorreia.khepri.feature.progress.data

import com.fernandocorreia.khepri.core.api.model.TrainingStatsBalanceDto
import com.fernandocorreia.khepri.core.api.model.TrainingStatsBodyDto
import com.fernandocorreia.khepri.core.api.model.TrainingStatsChangesDto
import com.fernandocorreia.khepri.core.api.model.TrainingStatsPlanDto
import com.fernandocorreia.khepri.core.api.model.TrainingStatsRepRecordsDto
import com.fernandocorreia.khepri.core.api.model.TrainingStatsStrengthDto
import com.fernandocorreia.khepri.feature.progress.data.remote.toBodyStats
import com.fernandocorreia.khepri.feature.progress.data.remote.toMonthlyChanges
import com.fernandocorreia.khepri.feature.progress.data.remote.toPlanAdherence
import com.fernandocorreia.khepri.feature.progress.data.remote.toRepRecords
import com.fernandocorreia.khepri.feature.progress.data.remote.toStrengthStats
import com.fernandocorreia.khepri.feature.progress.data.remote.toTrainingBalance
import com.fernandocorreia.khepri.feature.progress.domain.model.BalancePair
import com.fernandocorreia.khepri.feature.progress.domain.model.ChangeDirection
import com.fernandocorreia.khepri.feature.progress.domain.model.ChangeFamily
import com.fernandocorreia.khepri.feature.progress.domain.model.DoseBand
import com.fernandocorreia.khepri.feature.progress.domain.model.Girth
import com.fernandocorreia.khepri.feature.progress.domain.model.GirthPoint
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftHistory
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftPoint
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftStatus
import com.fernandocorreia.khepri.feature.progress.domain.model.LoadPosition
import com.fernandocorreia.khepri.feature.progress.domain.model.LoadWeek
import com.fernandocorreia.khepri.feature.progress.domain.model.MonthlyChanges
import com.fernandocorreia.khepri.feature.progress.domain.model.MuscleDose
import com.fernandocorreia.khepri.feature.progress.domain.model.PairSide
import com.fernandocorreia.khepri.feature.progress.domain.model.PlanAdherence
import com.fernandocorreia.khepri.feature.progress.domain.model.PlanRevision
import com.fernandocorreia.khepri.feature.progress.domain.model.PlanWeek
import com.fernandocorreia.khepri.feature.progress.domain.model.RepRecord
import com.fernandocorreia.khepri.feature.progress.domain.model.RepRecords
import com.fernandocorreia.khepri.feature.progress.domain.model.RevisionKind
import com.fernandocorreia.khepri.feature.progress.domain.model.StatChange
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsNeed
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsRange
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsState
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.domain.model.WeekVerdict
import com.fernandocorreia.khepri.feature.progress.domain.model.WeightPoint
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TrainingStatsMappersTest {
    private fun strength(name: String) = Goldens.decode(TrainingStatsStrengthDto.serializer(), name).toStrengthStats()

    private fun balance(name: String) = Goldens.decode(TrainingStatsBalanceDto.serializer(), name).toTrainingBalance()

    private fun plan(name: String) = Goldens.decode(TrainingStatsPlanDto.serializer(), name).toPlanAdherence()

    private fun body(name: String) = Goldens.decode(TrainingStatsBodyDto.serializer(), name).toBodyStats()

    private fun changes(name: String) = Goldens.decode(TrainingStatsChangesDto.serializer(), name).toMonthlyChanges()

    private fun day(month: Int, day: Int) = LocalDate.of(2026, month, day)

    @Test
    fun `the strength golden maps every lift, its record days and the plan change`() {
        val stats = strength("strength")

        assertEquals(StatsRange.Month to StatsUnits.Metric, stats.range to stats.units)
        assertEquals(listOf("barbell-squat", "bench-press", "cable curl"), stats.lifts.map { it.key })
        assertEquals(listOf("barbell-squat", "bench-press", null), stats.lifts.map { it.slug })
        assertEquals(
            listOf(LiftStatus.Progressing, LiftStatus.Plateau, LiftStatus.Insufficient),
            stats.lifts.map { it.status },
        )
        assertEquals(listOf(StatsState.Ready, StatsState.Ready, StatsState.NeedsData), stats.lifts.map { it.state })
        assertEquals(listOf(true, true, false), stats.lifts.map { it.showsLine })
        assertEquals(
            listOf(PlanRevision(day(10, 28), RevisionKind.Edited, "Plan edited: Upper Lower")),
            stats.revisions,
        )

        val squat = stats.lifts.first()
        assertEquals("Barbell Squat" to "Progressing", squat.name to squat.statusText)
        assertEquals(0 to 0.75, squat.sessionsSinceRecord to squat.slopePctPerWeek)
        assertEquals(9, squat.points.size)
        assertEquals(LiftPoint(day(10, 23), 135.8, isRecord = true), squat.points.first())
        assertEquals(LiftPoint(day(11, 20), 140.0, isRecord = true), squat.points.last())
        assertEquals(
            "Estimated max is rising about 0.8% a week, and the last session set a new best of 140.0 kg.",
            squat.read,
        )
        assertEquals(20, stats.lifts[1].sessionsSinceRecord)
        assertTrue(stats.lifts[1].points.none { it.isRecord })
    }

    @Test
    fun `the strength golden short of data maps what is missing and keeps its points`() {
        val stats = strength("strength_needs_data")

        val expected =
            LiftHistory(
                key = "goblet squat",
                name = "Goblet Squat",
                slug = null,
                status = LiftStatus.Insufficient,
                statusText = "Not enough sessions yet",
                sessionsSinceRecord = 1,
                slopePctPerWeek = null,
                state = StatsState.NeedsData,
                needs = listOf(StatsNeed("lift_sessions", 2, 6, "2 of 6 Goblet Squat sessions in the last six weeks")),
                points = listOf(LiftPoint(day(11, 17), 40.0, false), LiftPoint(day(11, 20), 40.0, false)),
                read = "2 of 6 sessions in the last six weeks. Too few to read a trend.",
            )
        assertEquals(listOf(expected), stats.lifts)
        assertFalse(expected.showsLine)
        assertEquals(emptyList<PlanRevision>(), stats.revisions)
    }

    @Test
    fun `the rep records golden maps its rows`() {
        val records = Goldens.decode(TrainingStatsRepRecordsDto.serializer(), "rep_records").toRepRecords()

        val rows =
            listOf(
                RepRecord(1, 132.5, day(10, 2)),
                RepRecord(5, 120.0, day(11, 20)),
                RepRecord(8, 102.5, day(6, 14)),
            )
        assertEquals(RepRecords(StatsUnits.Metric, "barbell-squat", "Barbell Squat", rows), records)
    }

    @Test
    fun `the body golden maps weight, its trend and the girths`() {
        val stats = body("body")

        assertEquals(StatsRange.Month to StatsUnits.Metric, stats.range to stats.units)
        val weight = stats.weight
        assertEquals(StatsState.Ready, weight.state)
        assertEquals(emptyList<StatsNeed>(), weight.needs)
        assertEquals(16 to 16, weight.raw.size to weight.trend.size)
        assertEquals(
            WeightPoint(day(10, 23), 81.25) to WeightPoint(day(11, 20), 79.7),
            weight.raw.first() to weight.raw.last(),
        )
        assertEquals(
            WeightPoint(day(10, 23), 82.06) to WeightPoint(day(11, 20), 80.82),
            weight.trend.first() to weight.trend.last(),
        )
        assertEquals(weight.raw.map { it.date }, weight.trend.map { it.date })
        assertEquals(-0.31, weight.ratePerWeekKg)
        assertEquals("Trend weight is 80.8 kg, falling about 0.31 kg a week.", weight.read)
        assertEquals(
            listOf(
                Girth("waist", "Waist", listOf(GirthPoint(day(10, 25), 86.0), GirthPoint(day(11, 15), 84.5))),
                Girth("hips", "Hips", listOf(GirthPoint(day(10, 25), 98.5), GirthPoint(day(11, 15), 98.0))),
                Girth("arm", "Arm", listOf(GirthPoint(day(10, 25), 36.0))),
            ),
            stats.measurements,
        )
    }

    @Test
    fun `the body golden short of data has no rate and still its points`() {
        val weight = body("body_needs_data").weight

        assertEquals(StatsState.NeedsData, weight.state)
        assertEquals(
            listOf(StatsNeed("weigh_ins", 2, 5, "2 of 5 days with a weigh-in in the last two weeks")),
            weight.needs,
        )
        assertEquals(listOf(WeightPoint(day(11, 16), 70.15), WeightPoint(day(11, 20), 69.7)), weight.raw)
        assertEquals(listOf(WeightPoint(day(11, 16), 70.15), WeightPoint(day(11, 20), 70.11)), weight.trend)
        assertNull(weight.ratePerWeekKg)
        assertEquals(emptyList<Girth>(), body("body_needs_data").measurements)
    }

    @Test
    fun `the balance golden maps weeks, doses, pairs and load`() {
        val stats = balance("balance")

        assertEquals(StatsUnits.Metric to StatsState.Ready, stats.units to stats.state)
        assertEquals(listOf(day(10, 26), day(11, 2), day(11, 9), day(11, 16)), stats.weeks.map { it.weekStart })
        assertEquals(day(11, 9) to day(11, 16), stats.defaultWeek?.weekStart to stats.runningWeek?.weekStart)
        assertTrue(stats.weeks.all { it.muscles.size == 10 })
        assertEquals(
            MuscleDose("quads", "Quads", 0.0, planned = 4.0, plannedLow = 3.2, plannedHigh = 4.8, previousSets = 4.0),
            stats.weeks.first().muscles.first(),
        )
        val delts = requireNotNull(stats.defaultWeek).muscles.single { it.muscle == "delts" }
        assertEquals(MuscleDose("delts", "Delts", 0.0, 1.6, 1.3, 1.9, previousSets = 0.8), delts)
        assertEquals(DoseBand(1.3, 1.9), delts.band)
        assertEquals(
            listOf(
                BalancePair(
                    "push_pull",
                    PairSide("push", "Push", 24),
                    PairSide("pull", "Pull", 19),
                    "Working sets, Push to Pull: 24 to 19, or 1.26 to 1. The plan as written is 1.27 to 1.",
                ),
                BalancePair(
                    "upper_lower",
                    PairSide("upper", "Upper body", 25),
                    PairSide("lower", "Lower body", 18),
                    "Working sets, Upper body to Lower body: 25 to 18, or 1.39 to 1. The plan as written is 1.00 to 1.",
                ),
            ),
            stats.pairs,
        )
        val load = stats.load
        assertEquals(StatsState.Ready to LoadPosition.Above, load.state to load.position)
        assertEquals(
            listOf(
                LoadWeek(day(10, 26), 7, 9.8),
                LoadWeek(day(11, 2), 8, 8.7),
                LoadWeek(day(11, 9), 17, 11.2),
                LoadWeek(day(11, 16), 14, 13.5),
            ),
            load.weekly,
        )
        assertEquals(load.weekly.dropLast(1), load.usualWeeks)
        assertEquals("Last week had 17 working sets, above the usual 11.", load.read)
        assertEquals(3, stats.unmappedSets)
        assertTrue(stats.read.startsWith("Last week 9 of 10 planned muscle groups landed inside their planned range."))
    }

    @Test
    fun `the balance golden short of data has empty weeks, no position and no usual week`() {
        val stats = balance("balance_needs_data")

        assertEquals(StatsState.NeedsData, stats.state)
        assertEquals(listOf(StatsNeed("sets", 0, 1, "Log a working set: none in these weeks")), stats.needs)
        assertEquals(8, stats.weeks.size)
        assertTrue(stats.weeks.all { it.muscles.isEmpty() && it.shownMuscles.isEmpty() })
        assertEquals(listOf(0 to 0, 0 to 0), stats.pairs.map { it.a.sets to it.b.sets })
        assertEquals(StatsState.NeedsData to LoadPosition.None, stats.load.state to stats.load.position)
        assertEquals(listOf(StatsNeed("load_days", 0, 28, "0 of 28 days of training history")), stats.load.needs)
        assertEquals(8, stats.load.weekly.size)
        assertEquals(emptyList<LoadWeek>(), stats.load.usualWeeks)
        assertEquals(0, stats.unmappedSets)
    }

    @Test
    fun `the plan golden maps its weeks, totals and plan changes`() {
        val stats = plan("plan")

        assertTrue(stats.hasPlan)
        assertEquals(StatsState.Ready, stats.state)
        assertEquals(8, stats.weeks.size)
        assertEquals(PlanWeek(day(9, 28), 0, 0, 0, 0, onTarget = false), stats.weeks.first())
        assertEquals(PlanWeek(day(10, 26), 2, 1, 16, 7, onTarget = false), stats.weeks[4])
        assertEquals(PlanWeek(day(11, 16), 2, 2, 16, 14, onTarget = true), stats.weeks.last())
        assertEquals(
            listOf(
                WeekVerdict.Empty,
                WeekVerdict.OnTarget,
                WeekVerdict.OnTarget,
                WeekVerdict.OnTarget,
                WeekVerdict.Short,
                WeekVerdict.OnTarget,
                WeekVerdict.OnTarget,
                WeekVerdict.Running,
            ),
            stats.judgedWeeks.map { it.verdict },
        )
        assertEquals(91 to 80, stats.sessionsPct to stats.setsPct)
        assertEquals(5 to 6, stats.weeksOnTarget to stats.weeksCounted)
        val verdicts = stats.judgedWeeks.map { it.verdict }
        assertEquals(stats.weeksOnTarget, verdicts.count { it == WeekVerdict.OnTarget })
        assertEquals(stats.weeksCounted, verdicts.count { it == WeekVerdict.OnTarget || it == WeekVerdict.Short })
        assertEquals(
            stats.weeks.map { it.onTarget }.dropLast(1),
            verdicts.dropLast(1).map { it == WeekVerdict.OnTarget },
        )
        assertEquals(
            listOf(
                PlanRevision(day(10, 7), RevisionKind.Generated, "New plan: Upper Lower"),
                PlanRevision(day(10, 28), RevisionKind.Edited, "Plan edited: Upper Lower"),
            ),
            stats.revisions,
        )
        assertEquals(
            "5 of 6 weeks on target. 10 of 11 planned sessions done (91%), and 80% of the prescribed sets.",
            stats.read,
        )
    }

    @Test
    fun `the plan golden without a plan is an answer, with no weeks and no percentages`() {
        val expected =
            PlanAdherence(
                hasPlan = false,
                state = StatsState.NeedsData,
                needs = listOf(StatsNeed("plan", 0, 1, "No training plan yet")),
                weeks = emptyList(),
                sessionsPct = null,
                setsPct = null,
                weeksOnTarget = 0,
                weeksCounted = 0,
                revisions = emptyList(),
                read = "No training plan yet, so there is nothing to set the training against.",
            )
        assertEquals(expected, plan("plan_no_plan"))
    }

    @Test
    fun `the changes golden maps each change with its family and direction`() {
        val stats = changes("changes")

        assertEquals(YearMonth.of(2026, 11), stats.month)
        assertEquals(StatsUnits.Metric to StatsState.Ready, stats.units to stats.state)
        assertEquals(
            listOf(
                StatChange(
                    "barbell-squat",
                    ChangeFamily.Strength,
                    ChangeDirection.Up,
                    "Barbell Squat: best estimated max up 16.7%, from 76.0 to 88.7 kg.",
                ),
                StatChange(
                    "bench-press",
                    ChangeFamily.Strength,
                    ChangeDirection.Down,
                    "Bench Press: best estimated max down 9.1%, from 83.6 to 76.0 kg.",
                ),
                StatChange(
                    "biceps",
                    ChangeFamily.Dose,
                    ChangeDirection.Up,
                    "Biceps: up from 1.3 to 7.6 sets a week on average.",
                ),
                StatChange(
                    "trend_weight",
                    ChangeFamily.Body,
                    ChangeDirection.Down,
                    "Trend weight down 0.9 kg, from 80.0 to 79.1 kg.",
                ),
                StatChange(
                    "sessions",
                    ChangeFamily.Adherence,
                    ChangeDirection.Down,
                    "Planned sessions done: down from 100% to 75%.",
                ),
            ),
            stats.items,
        )
        assertEquals("The month so far, 20 days, against the first 20 days of the month before.", stats.read)
    }

    @Test
    fun `the changes golden short of data has no items`() {
        val expected =
            MonthlyChanges(
                month = YearMonth.of(2026, 11),
                units = StatsUnits.Metric,
                state = StatsState.NeedsData,
                needs = listOf(StatsNeed("changes_data", 0, 1, "Nothing was measured in both months yet")),
                items = emptyList(),
                read = "Too little was logged in both months to compare them.",
            )
        assertEquals(expected, changes("changes_needs_data"))
    }

    @Test
    fun `strings a later server sends map to the neutral case, never a failure`() {
        val later = JsonPrimitive("from-a-later-server")
        val strength =
            Goldens.json("strength")
                .with("range", later)
                .with("units", later)
                .editFirst("lifts") { it.with("status", later).with("state", later) }
                .editFirst("revisions") { it.with("kind", later) }
        val lift = Goldens.decode(TrainingStatsStrengthDto.serializer(), strength).toStrengthStats()
        assertNull(lift.range)
        assertEquals(StatsUnits.Metric, lift.units)
        assertEquals(LiftStatus.Other to StatsState.Other, lift.lifts.first().status to lift.lifts.first().state)
        assertTrue(lift.lifts.first().showsLine)
        assertEquals("Progressing", lift.lifts.first().statusText)
        assertEquals(RevisionKind.Other, lift.revisions.single().kind)

        val changes =
            Goldens.json("changes").with("state", later).editFirst("items") {
                it.with("family", later).with("direction", later).with("unit", later)
            }
        val month = Goldens.decode(TrainingStatsChangesDto.serializer(), changes).toMonthlyChanges()
        assertEquals(StatsState.Other, month.state)
        assertEquals(
            ChangeFamily.Other to ChangeDirection.Other,
            month.items.first().family to month.items.first().direction,
        )
        assertEquals(5, month.items.size)

        val balance =
            Goldens.json("balance").with("state", later).edit("load") {
                it.with("position", later).with("state", later)
            }
        val mapped = Goldens.decode(TrainingStatsBalanceDto.serializer(), balance).toTrainingBalance()
        assertEquals(StatsState.Other to StatsState.Other, mapped.state to mapped.load.state)
        assertEquals(LoadPosition.None, mapped.load.position)
    }

    @Test
    fun `imperial is the only other unit`() {
        val imperial = Goldens.json("rep_records").with("units", JsonPrimitive("imperial"))
        assertEquals(
            StatsUnits.Imperial,
            Goldens.decode(TrainingStatsRepRecordsDto.serializer(), imperial).toRepRecords().units,
        )
    }

    @Test
    fun `a week with no plan has no band and is not outside the plan`() {
        val unplanned =
            Goldens.json("balance").editFirst("weeks") { week ->
                week.editFirst("muscles") {
                    it.with("planned", JsonNull).with("plannedLow", JsonNull).with("plannedHigh", JsonNull)
                }
            }
        val dose =
            Goldens.decode(TrainingStatsBalanceDto.serializer(), unplanned)
                .toTrainingBalance()
                .weeks
                .first()
                .muscles
                .first()
        assertNull(dose.band)
        assertFalse(dose.isOutsidePlan)
        assertEquals(4.0, dose.previousSets)
    }

    @Test
    fun `a month that is not a month cannot be mapped`() {
        val odd = Goldens.json("changes").with("month", JsonPrimitive("soon"))
        val dto = Goldens.decode(TrainingStatsChangesDto.serializer(), odd)
        assertThrows(RuntimeException::class.java) { dto.toMonthlyChanges() }
    }
}
