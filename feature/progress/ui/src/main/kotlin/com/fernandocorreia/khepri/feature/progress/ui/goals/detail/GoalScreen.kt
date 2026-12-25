package com.fernandocorreia.khepri.feature.progress.ui.goals.detail

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ActionMenu
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.DialogAnswer
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.IconLine
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.MenuRow
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.core.ui.QuestionDialog
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.RowAction
import com.fernandocorreia.khepri.core.ui.SectionPage
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.busy
import com.fernandocorreia.khepri.core.ui.longDate
import com.fernandocorreia.khepri.feature.progress.domain.model.Goal
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalDetail
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalMilestone
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalNote
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalStatus
import com.fernandocorreia.khepri.feature.progress.ui.R as ProgressR
import com.fernandocorreia.khepri.feature.progress.ui.goals.label
import com.fernandocorreia.khepri.feature.progress.ui.goals.previewGoals
import java.time.Instant
import java.time.LocalDate

@Composable
fun GoalScreen(viewModel: GoalViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    GoalContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun GoalContent(state: GoalUiState, onEvent: (GoalEvent) -> Unit, modifier: Modifier = Modifier) {
    val shown = (state.page.content as? Loadable.Content)?.value
    SectionPage(
        title = shown?.goal?.title.orEmpty(),
        page = state.page,
        onBack = { onEvent(GoalEvent.Back) },
        onRefresh = { onEvent(GoalEvent.Refresh) },
        tag = "goal",
        modifier = modifier.imePadding(),
        actions = { if (shown != null) GoalOptions(state, onEvent) },
        failedTitle = stringResource(R.string.this_goal_did_not_load),
    ) { detail ->
        AboutSection(detail, state, onEvent)
        MilestoneSection(detail.milestones, state, onEvent)
        NoteSection(detail.notes, state.now, onEvent)
    }
    if (state.overlay == GoalOverlay.Delete) {
        QuestionDialog(
            title = stringResource(R.string.delete_this_goal),
            text = stringResource(R.string.its_milestones_and_notes_go_with_it),
            onDismiss = { onEvent(GoalEvent.Show(null)) },
            confirm = {
                DialogAnswer(
                    stringResource(R.string.delete_goal),
                    "goal-delete-confirm",
                    onClick = { onEvent(GoalEvent.Delete) },
                    destructive = true,
                )
            },
            dismiss = {
                DialogAnswer(
                    stringResource(R.string.cancel),
                    "goal-delete-cancel",
                    onClick = { onEvent(GoalEvent.Show(null)) },
                )
            },
        )
    }
}

@Composable
private fun GoalOptions(state: GoalUiState, onEvent: (GoalEvent) -> Unit) {
    Box {
        IconButton(
            onClick = { onEvent(GoalEvent.Show(GoalOverlay.Options)) },
            enabled = GoalUiState.GOAL !in state.pending,
            modifier = Modifier.testTag("goal-options"),
        ) {
            Icon(painterResource(R.drawable.ic_more), stringResource(R.string.goal_options))
        }
        ActionMenu(
            state.overlay == GoalOverlay.Options,
            listOf(
                RowAction(stringResource(R.string.edit), R.drawable.ic_edit, "goal-edit") { onEvent(GoalEvent.Edit) },
                RowAction(
                    stringResource(R.string.delete_goal),
                    R.drawable.ic_delete,
                    "goal-delete",
                    destructive = true,
                ) {
                    onEvent(GoalEvent.Show(GoalOverlay.Delete))
                },
            ),
            // A pick has said what stands open next, and the menu closes before it runs.
            onDismiss = { onEvent(GoalEvent.Show(null)) },
        )
    }
}

/** Why the goal matters and how its end is known, with its day and its status. */
@Composable
private fun AboutSection(detail: GoalDetail, state: GoalUiState, onEvent: (GoalEvent) -> Unit) {
    val goal = detail.goal
    GroupedSection(Modifier.busy(GoalUiState.GOAL in state.pending)) {
        GroupedRow {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
                Text(goal.title, style = MaterialTheme.typography.titleLarge)
                if (detail.motivation.isNotEmpty()) {
                    Text(detail.motivation, style = MaterialTheme.typography.bodyLarge)
                }
                if (detail.success.isNotEmpty()) AboutLine(detail.success, ProgressR.drawable.ic_finish)
                goal.due?.let {
                    AboutLine(
                        stringResource(R.string.by_x_2, longDate(it, appLocale())),
                        ProgressR.drawable.ic_calendar,
                    )
                }
            }
        }
        MenuRow(
            stringResource(R.string.status),
            goal.status.label?.let { stringResource(it) }.orEmpty(),
            GoalStatus.entries.mapNotNull { status -> status.label?.let { status to stringResource(it) } },
            goal.status,
            state.overlay == GoalOverlay.Status,
            onOpen = { onEvent(GoalEvent.Show(GoalOverlay.Status)) },
            onDismiss = { onEvent(GoalEvent.Show(null)) },
            onPick = { onEvent(GoalEvent.PickStatus(it)) },
            tag = "goal-status",
            enabled = GoalUiState.GOAL !in state.pending,
        )
        RefusalRow(state, GoalPart.Goal)
    }
}

@Composable
private fun AboutLine(text: String, @DrawableRes icon: Int) {
    IconLine(text, icon, KhepriTheme.colors.mutedForeground, style = MaterialTheme.typography.bodyMedium)
}

/** Why the last change in [part] was not made, as a row of its section. */
@Composable
internal fun RefusalRow(state: GoalUiState, part: GoalPart, modifier: Modifier = Modifier) {
    val refusal = state.refusal?.takeIf { it.part == part } ?: return
    ControlRow(modifier) { ErrorLine(refusal.error, "goal-error-${part.name.lowercase()}") }
}

@Preview
@Composable
private fun GoalPreview() {
    KhepriTheme {
        GoalContent(GoalUiState(PageState(Loadable.Content(previewGoal)), now = previewGoalNow), onEvent = {})
    }
}

internal val previewGoalNow: Instant = Instant.parse("2026-10-14T18:00:00Z")

internal val previewGoal =
    GoalDetail(
        previewGoals.first(),
        motivation = "Prove I can keep a plan for three months.",
        success = "Finish under 2:10.",
        milestones =
            listOf(
                GoalMilestone("ten", "Run 10 km", done = true),
                GoalMilestone("sixteen", "Run 16 km", done = false, LocalDate.of(2026, 11, 1)),
            ),
        notes =
            listOf(
                GoalNote("easy", "Ran 12 km, felt easy.", 40, Instant.parse("2026-10-14T08:00:00Z")),
                GoalNote("shoes", "New shoes. The knee is quiet.", null, Instant.parse("2026-10-07T08:00:00Z")),
            ),
    )
