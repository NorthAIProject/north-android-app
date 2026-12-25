package com.fernandocorreia.khepri.feature.progress.ui.insights

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.model.InsightsArea
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.progress.domain.model.AreaScore
import com.fernandocorreia.khepri.feature.progress.ui.R as ProgressR

/** Every area's score over the window, and the way to see them week by week. */
@Composable
internal fun AreasSection(scores: List<AreaScore>, range: String, open: (Route) -> Unit) {
    if (scores.isEmpty()) return
    GroupedSection(header = stringResource(R.string.areas)) {
        NavigationRow(
            stringResource(R.string.by_week),
            onClick = { open(Route.InsightsAreas) },
            Modifier.testTag("insights-by-week"),
            icon = painterResource(ProgressR.drawable.ic_by_week),
        )
        scores.forEach { score ->
            val area = InsightsArea.of(score.key)
            ScoreRow(
                score,
                onClick = area?.let { { open(Route.InsightsPage(it, range)) } },
                Modifier.testTag("insights-area-${score.key}"),
            )
        }
    }
}

/** iOS's More: the pages with no score of their own. Horizon is the same logs looking ahead. */
@Composable
internal fun MoreSection(range: String, open: (Route) -> Unit) {
    GroupedSection(header = stringResource(R.string.more)) {
        MoreRow(R.string.training_stats, ProgressR.drawable.ic_stats, "training-stats") { open(Route.TrainingStats) }
        MoreRow(R.string.horizon, ProgressR.drawable.ic_horizon, "horizon") { open(Sheet.Horizon) }
        MoreRow(R.string.consistency, ProgressR.drawable.ic_consistency, "consistency") { open(Route.Consistency) }
        AreaRow(InsightsArea.Sleep, ProgressR.drawable.ic_sleep, range, open)
        AreaRow(InsightsArea.Cardio, ProgressR.drawable.ic_exercise, range, open)
        AreaRow(InsightsArea.Patterns, ProgressR.drawable.ic_patterns, range, open)
        MoreRow(R.string.timeline, ProgressR.drawable.ic_timeline, "timeline") { open(Route.InsightsTimeline(range)) }
        AreaRow(InsightsArea.Coach, ProgressR.drawable.ic_coach, range, open)
        AreaRow(InsightsArea.Spend, ProgressR.drawable.ic_spend, range, open)
    }
}

@Composable
private fun AreaRow(area: InsightsArea, icon: Int, range: String, open: (Route) -> Unit) {
    MoreRow(area.title, icon, area.key) { open(Route.InsightsPage(area, range)) }
}

@Composable
private fun MoreRow(label: Int, icon: Int, tag: String, onClick: () -> Unit) {
    NavigationRow(
        stringResource(label),
        onClick,
        Modifier.testTag("insights-$tag"),
        icon = painterResource(icon),
    )
}

/** The name of an area's page. */
internal val InsightsArea.title: Int
    get() =
        when (this) {
            InsightsArea.Body -> R.string.body
            InsightsArea.Mind -> R.string.mind
            InsightsArea.Progress -> R.string.goals
            InsightsArea.Training -> R.string.training
            InsightsArea.Nutrition -> R.string.nutrition
            InsightsArea.Sleep -> R.string.sleep
            InsightsArea.Cardio -> R.string.cardio
            InsightsArea.Patterns -> R.string.patterns
            InsightsArea.Coach -> R.string.coach
            InsightsArea.Spend -> R.string.ai_spend
        }
