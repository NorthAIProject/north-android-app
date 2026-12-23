package com.fernandocorreia.khepri.feature.progress.ui.stats

import com.fernandocorreia.khepri.feature.progress.domain.model.BalanceWeek
import com.fernandocorreia.khepri.feature.progress.domain.model.TrainingBalance
import java.time.LocalDate

/** The week of sets on screen and the Mondays either side of it that the server sent. */
internal data class ShownWeek(val week: BalanceWeek, val name: WeekName, val previous: LocalDate?, val next: LocalDate?)

internal enum class WeekName {
    Running,
    LastFinished,
    Earlier,
}

/** The week starting on [picked], or [TrainingBalance.defaultWeek] when none was picked or it is no longer sent. */
internal fun TrainingBalance.shownWeek(picked: LocalDate?): ShownWeek? {
    val week = weeks.firstOrNull { it.weekStart == picked } ?: defaultWeek ?: return null
    val index = weeks.indexOf(week)
    val name =
        when {
            isRunning(week) -> WeekName.Running
            week == lastFinishedWeek -> WeekName.LastFinished
            else -> WeekName.Earlier
        }
    return ShownWeek(week, name, weeks.getOrNull(index - 1)?.weekStart, weeks.getOrNull(index + 1)?.weekStart)
}

/** The longest bar, range or mark of any week, so stepping through them moves the bars and never the scale. */
internal val TrainingBalance.setsScale: Double
    get() =
        weeks
            .flatMap { it.shownMuscles }
            .maxOfOrNull { maxOf(it.sets, it.band?.high ?: 0.0, it.previousSets) }
            ?.coerceAtLeast(1.0) ?: 1.0
