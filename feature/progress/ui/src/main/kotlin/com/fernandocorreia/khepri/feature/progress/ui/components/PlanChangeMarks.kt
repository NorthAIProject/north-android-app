package com.fernandocorreia.khepri.feature.progress.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.charts.DateRule
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.progress.domain.model.PlanRevision
import com.fernandocorreia.khepri.feature.progress.domain.model.RevisionKind
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** From this font scale rows stack and a chart's rules lose their words. */
internal const val LARGE_TEXT_SCALE = 1.5f

@Composable @ReadOnlyComposable internal fun isLargeText(): Boolean = LocalDensity.current.fontScale >= LARGE_TEXT_SCALE

/**
 * Where each change of plan falls on a chart of weeks, counted in weeks from [firstMonday] to the middle of its day.
 */
internal fun weekPositions(revisions: List<PlanRevision>, firstMonday: LocalDate): List<Float> = revisions.map {
    (ChronoUnit.DAYS.between(firstMonday, it.date) + HALF_DAY) / DAYS_PER_WEEK
}

/**
 * Whether each rule on a chart from [first] to [last] has room for its word: the chart draws them side by side without
 * keeping them apart, and one near the end is written towards the start, so two need half the width between them.
 */
internal fun ruleWordsFit(rules: List<LocalDate>, first: LocalDate, last: LocalDate): Boolean {
    val span = ChronoUnit.DAYS.between(first, last)
    val drawn = rules.filter { it in first..last }.sorted()
    return drawn.zipWithNext().all { (a, b) -> ChronoUnit.DAYS.between(a, b) >= span * ROOM_FOR_TWO_WORDS }
}

/** The changes of plan as rules on a chart from [first] to [last], with a word each when every word has room. */
@Composable
internal fun planRules(revisions: List<PlanRevision>, first: LocalDate, last: LocalDate): List<DateRule> {
    val words = !isLargeText() && ruleWordsFit(revisions.map { it.date }, first, last)
    return revisions.map { DateRule(it.date, if (words) it.kind.word() else "") }
}

@Composable
private fun RevisionKind.word(): String =
    when (this) {
        RevisionKind.Generated -> stringResource(R.string.stats_rule_new_plan)
        RevisionKind.Edited -> stringResource(R.string.stats_rule_edited)
        RevisionKind.Switched -> stringResource(R.string.stats_rule_switched)
        RevisionKind.Other -> ""
    }

private const val HALF_DAY = 0.5f
private const val DAYS_PER_WEEK = 7f
private const val ROOM_FOR_TWO_WORDS = 0.5
