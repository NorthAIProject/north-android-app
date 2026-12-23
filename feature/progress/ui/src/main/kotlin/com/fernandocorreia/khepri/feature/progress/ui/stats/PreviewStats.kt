package com.fernandocorreia.khepri.feature.progress.ui.stats

import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyStats
import com.fernandocorreia.khepri.feature.progress.domain.model.ChangeDirection
import com.fernandocorreia.khepri.feature.progress.domain.model.ChangeFamily
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftHistory
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftPoint
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftStatus
import com.fernandocorreia.khepri.feature.progress.domain.model.LoadPosition
import com.fernandocorreia.khepri.feature.progress.domain.model.MonthSteps
import com.fernandocorreia.khepri.feature.progress.domain.model.MonthlyChanges
import com.fernandocorreia.khepri.feature.progress.domain.model.PlanAdherence
import com.fernandocorreia.khepri.feature.progress.domain.model.PlanRevision
import com.fernandocorreia.khepri.feature.progress.domain.model.PlanWeek
import com.fernandocorreia.khepri.feature.progress.domain.model.RevisionKind
import com.fernandocorreia.khepri.feature.progress.domain.model.StatChange
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsNeed
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsRange
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsState
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.domain.model.StrengthStats
import com.fernandocorreia.khepri.feature.progress.domain.model.TrainingBalance
import com.fernandocorreia.khepri.feature.progress.domain.model.WeeklyLoad
import com.fernandocorreia.khepri.feature.progress.domain.model.WeightTrend
import com.fernandocorreia.khepri.feature.progress.ui.block.StatsBlock
import java.time.LocalDate
import java.time.YearMonth

/** A lift with a line, for `@Preview`s only. */
@Suppress("MagicNumber")
internal fun previewStrength(): StrengthStats {
    val start = LocalDate.of(2026, 10, 23)
    return StrengthStats(
        StatsRange.Quarter,
        StatsUnits.Metric,
        listOf(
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
                    listOf(135.8, 135.2, 136.9, 138.4, 140.0).mapIndexed { i, kg ->
                        LiftPoint(start.plusWeeks(i.toLong()), kg, isRecord = i > 1)
                    },
                read = "Estimated max is rising about 0.8% a week.",
            )
        ),
        listOf(PlanRevision(start.plusDays(5), RevisionKind.Edited, "Plan edited: Upper Lower")),
    )
}

/** A month and a plan with something in them, and the rest still too short to read, for `@Preview`s only. */
@Suppress("MagicNumber")
internal fun previewStats(): TrainingStatsUiState {
    val month = YearMonth.of(2026, 11)
    val changes =
        MonthlyChanges(
            month,
            StatsUnits.Metric,
            StatsState.Ready,
            emptyList(),
            listOf(
                StatChange(
                    "Biceps",
                    ChangeFamily.Strength,
                    ChangeDirection.Up,
                    "Biceps: up from 1.3 to 7.6 sets a week.",
                )
            ),
            "The month so far, against the same days of the month before.",
        )
    val plan =
        PlanAdherence(
            hasPlan = true,
            state = StatsState.Ready,
            needs = emptyList(),
            weeks =
                listOf(2, 2, 1, 1).mapIndexed { i, done ->
                    PlanWeek(LocalDate.of(2026, 10, 26).plusWeeks(i.toLong()), 2, done, 16, done * 8, done == 2)
                },
            sessionsPct = 83,
            setsPct = 83,
            weeksOnTarget = 2,
            weeksCounted = 3,
            revisions = emptyList(),
            read = "2 of 3 weeks on target.",
        )
    return previewShortStats()
        .copy(changes = shown(changes), month = month, plan = shown(plan), strength = shown(previewStrength()))
}

/** An account that has logged next to nothing, for `@Preview`s only. */
internal fun previewShortStats(): TrainingStatsUiState {
    val month = YearMonth.of(2026, 11)
    val short = StatsState.NeedsData
    fun needs(text: String) = listOf(StatsNeed("sets", 0, 1, text))
    val load = WeeklyLoad(short, emptyList(), emptyList(), LoadPosition.None, "")
    return TrainingStatsUiState(
        changes =
            shown(MonthlyChanges(month, StatsUnits.Metric, short, emptyList(), emptyList(), "Too little was logged.")),
        month = month,
        steps = MonthSteps(month.minusMonths(1), next = null),
        plan =
            shown(PlanAdherence(false, short, emptyList(), emptyList(), null, null, 0, 0, emptyList(), "No plan yet.")),
        strength = shown(previewStrength().copy(lifts = emptyList())),
        balance =
            shown(
                TrainingBalance(
                    StatsUnits.Metric,
                    emptyList(),
                    emptyList(),
                    load,
                    unmappedSets = 0,
                    short,
                    needs("Log a working set"),
                    "No working sets logged in these weeks.",
                )
            ),
        body =
            shown(
                BodyStats(
                    StatsRange.Quarter,
                    StatsUnits.Metric,
                    WeightTrend(
                        short,
                        emptyList(),
                        emptyList(),
                        emptyList(),
                        null,
                        "Too few weigh-ins to read a rate.",
                    ),
                    emptyList(),
                )
            ),
    )
}

internal fun <T> shown(value: T): StatsBlock<T> = StatsBlock(Loadable.Content(value))
