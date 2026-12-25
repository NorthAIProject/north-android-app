package com.fernandocorreia.khepri.feature.progress.ui.area

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalProgress
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalsPage
import com.fernandocorreia.khepri.feature.progress.ui.components.Figure
import com.fernandocorreia.khepri.feature.progress.ui.components.FigureGrid
import com.fernandocorreia.khepri.feature.progress.ui.components.Meter
import com.fernandocorreia.khepri.feature.progress.ui.components.NO_VALUE
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText
import com.fernandocorreia.khepri.feature.progress.ui.components.SegmentSection
import com.fernandocorreia.khepri.feature.progress.ui.components.SeriesSection

@Composable
internal fun GoalsArea(page: GoalsPage) {
    GroupedSection {
        FigureGrid(
            listOf(
                Figure(stringResource(R.string.active), page.active.toString()),
                Figure(stringResource(R.string.average), stringResource(R.string.x_x_10, page.avgProgress)),
                Figure(stringResource(R.string.overdue), page.overdue.toString()),
                Figure(stringResource(R.string.streak), stringResource(R.string.x_d, page.streak)),
            )
        )
    }
    if (page.goals.isNotEmpty()) {
        GroupedSection(Modifier.testTag("area-goals"), header = stringResource(R.string.goals)) {
            page.goals.forEach { GoalRow(it) }
        }
    }
    SegmentSection(stringResource(R.string.by_status), page.statuses)
    SeriesSection(stringResource(R.string.updates), page.updates)
}

@Composable
private fun GoalRow(goal: GoalProgress) {
    GroupedRow {
        Column(Modifier.weight(1f), Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
            val progress = goal.progress
            Meter(
                goal.title,
                progress?.let { stringResource(R.string.x_x_10, it) } ?: NO_VALUE,
                progress?.let { it / PERCENT },
            )
            goal.deadline?.let { Deadline(it, goal.isOverdue) }
        }
    }
}

@Composable
private fun Deadline(deadline: String, isOverdue: Boolean) {
    if (isOverdue) {
        Text(
            stringResource(R.string.overdue_x, deadline),
            style = MaterialTheme.typography.bodySmall,
            color = KhepriTheme.colors.destructive,
        )
    } else {
        QuietText(stringResource(R.string.due_x, deadline))
    }
}

private const val PERCENT = 100.0
