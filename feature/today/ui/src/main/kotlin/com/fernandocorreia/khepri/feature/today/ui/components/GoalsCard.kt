package com.fernandocorreia.khepri.feature.today.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.goalAreaName
import com.fernandocorreia.khepri.core.ui.wholeNumber
import com.fernandocorreia.khepri.feature.today.domain.model.TodayGoal
import com.fernandocorreia.khepri.feature.today.ui.myday.Ring

/** iOS `GoalsCard`: the active goals, each with how far it is. */
@Composable
internal fun GoalsCard(goals: List<TodayGoal>, modifier: Modifier = Modifier) {
    SurfaceCard(modifier.testTag("goals-card")) {
        Column {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Eyebrow(stringResource(R.string.goals), Modifier.weight(1f))
                if (goals.isNotEmpty()) {
                    Quiet(stringResource(R.string.x_active, goals.size))
                }
            }
            if (goals.isEmpty()) Quiet(stringResource(R.string.no_active_goals_yet), Modifier.padding(top = 12.dp))
            goals.forEachIndexed { index, goal ->
                if (index > 0) HorizontalDivider(color = KhepriTheme.colors.hairline)
                Goal(goal)
            }
        }
    }
}

@Composable
private fun Goal(goal: TodayGoal) {
    Row(
        Modifier.fillMaxWidth()
            .padding(vertical = 12.dp)
            .semantics(mergeDescendants = true) {}
            .testTag("goal-${goal.id}"),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
            Text(goal.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                goalAreaName(goal.category),
                style = MaterialTheme.typography.bodySmall,
                color = KhepriTheme.colors.mutedForeground,
            )
        }
        val progress = goal.progress
        if (progress != null) {
            Progress(progress)
        } else if (goal.milestonesTotal > 0) {
            val spoken = stringResource(R.string.x_of_x_milestones_done, goal.milestonesDone, goal.milestonesTotal)
            Quiet(
                "${goal.milestonesDone}/${goal.milestonesTotal}",
                Modifier.clearAndSetSemantics { contentDescription = spoken },
            )
        }
    }
}

@Composable
private fun Progress(percent: Int) {
    val spoken = stringResource(R.string.progress) + " " + stringResource(R.string.x_x_10, percent)
    // Grows with the number inside it.
    val side = with(LocalDensity.current) { 40.sp.toDp() }
    Ring(
        fraction = percent / 100.0,
        color = KhepriTheme.colors.signal,
        lineWidth = 4.dp,
        modifier = Modifier.size(side).clearAndSetSemantics { contentDescription = spoken },
    ) {
        Text(
            wholeNumber(percent.toDouble()),
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
        )
    }
}

@Composable
private fun Quiet(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
        color = KhepriTheme.colors.mutedForeground,
    )
}

@Preview
@Composable
private fun GoalsCardPreview() {
    KhepriTheme {
        GoalsCard(
            listOf(
                TodayGoal("1", "Run 10 km", "fitness", progress = 40, milestonesDone = 0, milestonesTotal = 0),
                TodayGoal("2", "Finish the course", "learning", null, milestonesDone = 1, milestonesTotal = 4),
            )
        )
    }
}
