package com.fernandocorreia.khepri.feature.progress.ui.goals

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionPage
import com.fernandocorreia.khepri.feature.progress.domain.model.Goal
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalStatus
import com.fernandocorreia.khepri.feature.progress.ui.R as ProgressR
import com.fernandocorreia.khepri.feature.progress.ui.components.LinkRow
import com.fernandocorreia.khepri.feature.progress.ui.components.MeterBar
import com.fernandocorreia.khepri.feature.progress.ui.components.NothingHere
import java.time.LocalDate

@Composable
fun GoalsScreen(viewModel: GoalsViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    GoalsContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun GoalsContent(state: GoalsUiState, onEvent: (GoalsEvent) -> Unit, modifier: Modifier = Modifier) {
    SectionPage(
        title = stringResource(R.string.goals),
        page = state.page,
        onBack = { onEvent(GoalsEvent.Back) },
        onRefresh = { onEvent(GoalsEvent.Refresh) },
        tag = "goals",
        modifier = modifier,
        actions = {
            IconButton(onClick = { onEvent(GoalsEvent.New) }, modifier = Modifier.testTag("goals-new")) {
                Icon(painterResource(R.drawable.ic_add), stringResource(R.string.new_goal))
            }
        },
    ) { goals ->
        val (active, closed) = goals.partition { it.status == GoalStatus.Active }
        if (goals.isEmpty()) NoGoals(onAdd = { onEvent(GoalsEvent.New) })
        if (active.isNotEmpty()) GoalSection(R.string.active, active, onEvent)
        if (closed.isNotEmpty()) GoalSection(R.string.closed, closed, onEvent)
    }
}

@Composable
private fun NoGoals(onAdd: () -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        NothingHere(
            ProgressR.drawable.ic_goals,
            stringResource(R.string.no_goals_yet),
            stringResource(R.string.name_one_thing_you_want_to_get_done_your),
        )
        ProminentButton(stringResource(R.string.add_a_goal), onClick = onAdd, modifier = Modifier.testTag("goals-add"))
    }
}

@Composable
private fun GoalSection(@StringRes header: Int, goals: List<Goal>, onEvent: (GoalsEvent) -> Unit) {
    GroupedSection(header = stringResource(header)) {
        goals.forEach { goal -> key(goal.id) { GoalRow(goal, onClick = { onEvent(GoalsEvent.Open(goal.id)) }) } }
    }
}

@Composable
private fun GoalRow(goal: Goal, onClick: () -> Unit) {
    LinkRow(onClick, Modifier.testTag("goal-${goal.id}")) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(goal.title, style = MaterialTheme.typography.titleMedium)
                val status = goal.status.takeIf { it != GoalStatus.Active }?.label
                if (status != null) Eyebrow(stringResource(status))
            }
            if (goal.milestonesTotal > 0) Milestones(goal)
            Text(
                goal.caption(),
                style = MaterialTheme.typography.bodySmall,
                color = KhepriTheme.colors.mutedForeground,
            )
        }
    }
}

@Composable
private fun Milestones(goal: Goal) {
    val spoken = stringResource(R.string.x_of_x_milestones_done, goal.milestonesDone, goal.milestonesTotal)
    MeterBar(
        goal.milestonesDone.toDouble() / goal.milestonesTotal,
        Modifier.semantics { contentDescription = spoken },
    )
}

@Preview
@Composable
private fun GoalsPreview() {
    KhepriTheme { GoalsContent(GoalsUiState(PageState(Loadable.Content(previewGoals))), onEvent = {}) }
}

internal val previewGoals =
    listOf(
        Goal("half", "Run a half marathon", "fitness", GoalStatus.Active, LocalDate.of(2026, 12, 6), 1, 2),
        Goal("read", "Read before bed", "personal", GoalStatus.Active),
        Goal("piano", "Learn three songs on the piano", "learning", GoalStatus.Achieved, null, 3, 3),
        Goal("lisbon", "Move the garden forward", "garden", GoalStatus.Paused),
    )
