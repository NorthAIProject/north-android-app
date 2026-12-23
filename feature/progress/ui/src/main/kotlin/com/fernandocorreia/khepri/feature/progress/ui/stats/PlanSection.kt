package com.fernandocorreia.khepri.feature.progress.ui.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.charts.WeekColumn
import com.fernandocorreia.khepri.core.charts.WeekColumns
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.dayAndMonth
import com.fernandocorreia.khepri.feature.progress.domain.model.JudgedPlanWeek
import com.fernandocorreia.khepri.feature.progress.domain.model.PlanAdherence
import com.fernandocorreia.khepri.feature.progress.domain.model.WeekVerdict
import com.fernandocorreia.khepri.feature.progress.ui.components.BlockContent
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.ChartKeys
import com.fernandocorreia.khepri.feature.progress.ui.components.KeyMark
import com.fernandocorreia.khepri.feature.progress.ui.components.MissingData
import com.fernandocorreia.khepri.feature.progress.ui.components.PlanChanges
import com.fernandocorreia.khepri.feature.progress.ui.components.StatsSection
import com.fernandocorreia.khepri.feature.progress.ui.components.weekPositions

@Composable
internal fun PlanSection(
    state: TrainingStatsUiState,
    onEvent: (TrainingStatsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    StatsSection(stringResource(R.string.plan_and_done), modifier.testTag("stats-plan")) {
        BlockContent(state.plan, "stats-plan", onRetry = { onEvent(TrainingStatsEvent.Retry(StatsPart.Plan)) }) {
            Plan(it)
        }
    }
}

@Composable
private fun Plan(plan: PlanAdherence) {
    if (plan.state.isShort) {
        MissingData(plan.needs, plan.read)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
        BodyText(plan.read)
        val weeks = plan.judgedWeeks
        if (weeks.isNotEmpty()) {
            PlanWeeks(plan, weeks)
            ChartKeys(
                buildList {
                    add(KeyMark.Filled to stringResource(R.string.done))
                    if (weeks.any { it.verdict == WeekVerdict.Short }) {
                        add(KeyMark.Hollow to stringResource(R.string.stats_planned_not_done))
                    }
                    if (weeks.any { it.verdict == WeekVerdict.Running && it.week.done < it.week.planned }) {
                        add(KeyMark.Dashed to stringResource(R.string.stats_still_to_come))
                    }
                    if (plan.revisions.isNotEmpty()) add(KeyMark.Rule to stringResource(R.string.plan_changed))
                }
            )
        }
        if (plan.revisions.isNotEmpty()) PlanChanges(plan.revisions)
    }
}

@Composable
private fun PlanWeeks(plan: PlanAdherence, weeks: List<JudgedPlanWeek>) {
    val locale = appLocale()
    val thisWeek = stringResource(R.string.this_week)
    val spoken =
        listOf(stringResource(R.string.planned_and_done_sessions_by_week), plan.read) + weeks.map { spokenWeek(it) }
    WeekColumns(
        weeks.map { (week, verdict) ->
            WeekColumn(
                if (verdict == WeekVerdict.Running) thisWeek else dayAndMonth(week.weekStart, locale),
                week.planned,
                week.done,
            )
        },
        description = sentences(spoken),
        modifier = Modifier.fillMaxWidth().height(CHART_HEIGHT),
        rules = weekPositions(plan.revisions, weeks.first().week.weekStart),
    )
}

/** "5 Oct: planned 2, done 1". A week with nothing planned is said to be that, never short. */
@Composable
private fun spokenWeek(judged: JudgedPlanWeek): String {
    val week = judged.week
    val name =
        if (judged.verdict == WeekVerdict.Running) stringResource(R.string.this_week_so_far_2)
        else dayAndMonth(week.weekStart, appLocale())
    return if (week.planned <= 0 && week.done <= 0) stringResource(R.string.stats_week_nothing_planned, name)
    else stringResource(R.string.stats_week_planned_done, name, week.planned, week.done)
}

/** Joins what a chart says to accessibility services, with one full stop after each part. */
internal fun sentences(parts: List<String>): String =
    parts.filter { it.isNotBlank() }.joinToString(" ") { if (it.last() in ".!?") it else "$it." }

private val CHART_HEIGHT = 140.dp
