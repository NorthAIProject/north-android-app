package com.fernandocorreia.khepri.feature.progress.ui

import com.fernandocorreia.khepri.feature.progress.domain.model.BalancePair
import com.fernandocorreia.khepri.feature.progress.domain.model.BalanceWeek
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyStats
import com.fernandocorreia.khepri.feature.progress.domain.model.ChangeDirection
import com.fernandocorreia.khepri.feature.progress.domain.model.ChangeFamily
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
import com.fernandocorreia.khepri.feature.progress.domain.model.StrengthStats
import com.fernandocorreia.khepri.feature.progress.domain.model.TrainingBalance
import com.fernandocorreia.khepri.feature.progress.domain.model.WeeklyLoad
import com.fernandocorreia.khepri.feature.progress.domain.model.WeightPoint
import com.fernandocorreia.khepri.feature.progress.domain.model.WeightTrend
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

// What the contract's trainingstats_* goldens hold, in the app's own types.

val CLOCK: Clock = Clock.fixed(Instant.parse("2026-11-20T12:00:00Z"), ZoneOffset.UTC)
val NOVEMBER: YearMonth = YearMonth.of(2026, 11)
val OCTOBER: YearMonth = YearMonth.of(2026, 10)

private fun day(text: String): LocalDate = LocalDate.parse(text)

fun changes(month: YearMonth = NOVEMBER) =
    MonthlyChanges(
        month,
        StatsUnits.Metric,
        StatsState.Ready,
        emptyList(),
        listOf(
            change(ChangeDirection.Up, "Barbell Squat: best estimated max up 16.7%, from 76.0 to 88.7 kg."),
            change(ChangeDirection.Down, "Bench Press: best estimated max down 9.1%, from 83.6 to 76.0 kg."),
            change(ChangeDirection.Up, "Biceps: up from 1.3 to 7.6 sets a week on average."),
            change(ChangeDirection.Down, "Trend weight down 0.9 kg, from 80.0 to 79.1 kg."),
            change(ChangeDirection.Other, "Planned sessions done: down from 100% to 75%."),
        ),
        "The month so far, 20 days, against the first 20 days of the month before.",
    )

private fun change(direction: ChangeDirection, text: String) =
    StatChange(text.substringBefore(':'), ChangeFamily.Strength, direction, text)

val emptyChanges =
    MonthlyChanges(
        NOVEMBER,
        StatsUnits.Metric,
        StatsState.NeedsData,
        listOf(StatsNeed("changes_data", 0, 1, "Nothing was measured in both months yet")),
        emptyList(),
        "Too little was logged in both months to compare them.",
    )

fun plan(): PlanAdherence {
    val sessions = listOf(0 to 0, 1 to 1, 2 to 2, 2 to 2, 2 to 1, 2 to 2, 2 to 2, 2 to 1)
    return PlanAdherence(
        hasPlan = true,
        state = StatsState.Ready,
        needs = emptyList(),
        weeks =
            sessions.mapIndexed { i, (planned, done) ->
                PlanWeek(day("2026-09-28").plusWeeks(i.toLong()), planned, done, planned * 8, done * 7, done >= planned)
            },
        sessionsPct = 91,
        setsPct = 80,
        weeksOnTarget = 5,
        weeksCounted = 6,
        revisions =
            listOf(
                PlanRevision(day("2026-10-07"), RevisionKind.Generated, "New plan: Upper Lower"),
                PlanRevision(day("2026-10-28"), RevisionKind.Edited, "Plan edited: Upper Lower"),
            ),
        read = "5 of 6 weeks on target. 10 of 11 planned sessions done (91%), and 80% of the prescribed sets.",
    )
}

val noPlan =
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

private val sessionDays = listOf(0L, 4L, 7L, 11L, 14L, 18L, 21L, 25L, 28L)

val squat =
    LiftHistory(
        key = "barbell-squat",
        name = "Barbell Squat",
        slug = "barbell-squat",
        status = LiftStatus.Progressing,
        statusText = "Progressing",
        sessionsSinceRecord = 0,
        slopePctPerWeek = 0.75,
        state = StatsState.Ready,
        needs = emptyList(),
        points =
            sessionDays.zip(listOf(135.8, 135.2, 136.9, 136.4, 137.9, 138.4, 138.0, 139.5, 140.0)).map { (days, kg) ->
                LiftPoint(
                    day("2026-10-23").plusDays(days),
                    kg,
                    isRecord = kg in setOf(135.8, 136.9, 137.9, 138.4, 140.0),
                )
            },
        read = "Estimated max is rising about 0.8% a week, and the last session set a new best of 140.0 kg.",
    )

val bench =
    squat.copy(
        key = "bench-press",
        name = "Bench Press",
        status = LiftStatus.Plateau,
        statusText = "Plateau",
        points = sessionDays.map { LiftPoint(day("2026-10-23").plusDays(it), 90.0, isRecord = false) },
        read =
            "No new best in 20 sessions. Estimated max is flat over the last eight weeks; the mark to beat is 90.0 kg.",
    )

/** Two sessions and nothing to say yet. */
val curl =
    squat.copy(
        key = "cable curl",
        name = "Cable Curl",
        slug = null,
        status = LiftStatus.Insufficient,
        statusText = "Not enough sessions yet",
        state = StatsState.NeedsData,
        needs = listOf(StatsNeed("lift_sessions", 2, 6, "2 of 6 Cable Curl sessions in the last six weeks")),
        points = listOf(LiftPoint(day("2026-11-11"), 30.4, false), LiftPoint(day("2026-11-20"), 30.0, false)),
        read = "2 of 6 sessions in the last six weeks. Too few to read a trend.",
    )

/** Bodyweight on the last day: nothing to estimate from. */
val pullUp =
    bench.copy(
        key = "pull-up",
        name = "Weighted Pull-Up With a Very Long Grip Name",
        status = LiftStatus.Other,
        statusText = "Resting",
        points = squat.points.dropLast(1) + LiftPoint(day("2026-11-20"), 0.0, false),
    )

val edited = PlanRevision(day("2026-10-28"), RevisionKind.Edited, "Plan edited: Upper Lower")

fun strength(
    lifts: List<LiftHistory> = listOf(squat, bench, curl, pullUp),
    revisions: List<PlanRevision> = listOf(edited),
    range: StatsRange = StatsRange.Quarter,
    units: StatsUnits = StatsUnits.Metric,
) = StrengthStats(range, units, lifts, revisions)

fun repRecords() =
    RepRecords(
        StatsUnits.Metric,
        "barbell-squat",
        "Barbell Squat",
        listOf(
            RepRecord(1, 132.5, day("2026-10-02")),
            RepRecord(5, 120.0, day("2026-11-20")),
            RepRecord(8, 102.5, day("2026-06-14")),
        ),
    )

private fun dose(label: String, sets: Double, planned: Double?, previous: Double) =
    MuscleDose(label.lowercase(), label, sets, planned, planned?.times(0.8), planned?.times(1.2), previous)

val WEEKS: List<LocalDate> = (0L..3L).map { day("2026-10-26").plusWeeks(it) }

fun balance(): TrainingBalance {
    val weeks =
        listOf(
            BalanceWeek(WEEKS[0], listOf(dose("Quads", 0.0, 4.0, 4.0), dose("Chest", 9.0, 4.0, 4.0))),
            BalanceWeek(WEEKS[1], listOf(dose("Quads", 2.0, 2.0, 0.0), dose("Chest", 2.0, 2.0, 9.0))),
            BalanceWeek(
                WEEKS[2],
                listOf(
                    dose("Quads", 4.0, 4.0, 2.0),
                    dose("Glutes", 4.6, 4.6, 2.8),
                    dose("Hamstrings", 3.0, 3.0, 2.0),
                    dose("Delts", 0.0, 1.6, 0.8),
                    dose("Biceps", 2.4, 1.2, 0.8),
                    dose("Calves", 1.0, 0.0, 0.0),
                    dose("Neck", 0.0, 0.0, 0.0),
                ),
            ),
            BalanceWeek(WEEKS[3], listOf(dose("Quads", 1.0, 4.0, 4.0), dose("Chest", 1.0, null, 0.0))),
        )
    return TrainingBalance(
        units = StatsUnits.Metric,
        weeks = weeks,
        pairs =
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
        load =
            WeeklyLoad(
                StatsState.Ready,
                emptyList(),
                listOf(7 to 9.8, 8 to 8.7, 17 to 11.2, 14 to 13.5).mapIndexed { i, (sets, usual) ->
                    LoadWeek(WEEKS[i], sets, usual)
                },
                LoadPosition.Above,
                "Last week had 17 working sets, above the usual 11.",
            ),
        unmappedSets = 3,
        state = StatsState.Ready,
        needs = emptyList(),
        read =
            "Last week 9 of 10 planned muscle groups landed inside their planned range. Below it: Delts. 3 working " +
                "sets in these weeks were exercises outside the catalog, so their muscles are not counted.",
    )
}

val emptyBalance =
    balance()
        .copy(
            weeks = WEEKS.map { BalanceWeek(it, emptyList()) },
            state = StatsState.NeedsData,
            needs = listOf(StatsNeed("sets", 0, 1, "Log a working set: none in these weeks")),
            read = "No working sets logged in these weeks, so there is no balance to read.",
        )

fun body(): BodyStats {
    val raw = listOf(81.25, 81.35, 81.35, 81.4, 80.7, 80.75, 80.8, 80.85, 80.9, 80.2, 80.25, 80.3, 80.35, 80.4, 79.7)
    val trend =
        listOf(82.06, 81.99, 81.93, 81.87, 81.76, 81.66, 81.57, 81.44, 81.38, 81.27, 81.16, 81.08, 81.0, 80.94, 80.82)
    fun points(kilos: List<Double>) = kilos.mapIndexed { i, kg -> WeightPoint(day("2026-10-23").plusDays(2L * i), kg) }
    return BodyStats(
        StatsRange.Quarter,
        StatsUnits.Metric,
        WeightTrend(
            StatsState.Ready,
            emptyList(),
            points(raw),
            points(trend),
            -0.31,
            "Trend weight is 80.8 kg, falling about 0.31 kg a week.",
        ),
        listOf(
            girth("Waist", 86.0, 84.5),
            girth("Hips", 98.5, 98.0),
            Girth("arm", "Arm", listOf(GirthPoint(day("2026-10-25"), 36.0))),
        ),
    )
}

private fun girth(label: String, first: Double, last: Double) =
    Girth(
        label.lowercase(),
        label,
        listOf(GirthPoint(day("2026-10-25"), first), GirthPoint(day("2026-11-15"), last)),
    )

val emptyBody =
    BodyStats(
        StatsRange.Quarter,
        StatsUnits.Metric,
        WeightTrend(
            StatsState.NeedsData,
            listOf(StatsNeed("weigh_ins", 2, 5, "2 of 5 days with a weigh-in in the last two weeks")),
            emptyList(),
            emptyList(),
            null,
            "2 of 5 days with a weigh-in in the last two weeks. Too few to read a rate.",
        ),
        emptyList(),
    )
