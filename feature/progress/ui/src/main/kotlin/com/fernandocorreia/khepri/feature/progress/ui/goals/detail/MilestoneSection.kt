package com.fernandocorreia.khepri.feature.progress.ui.goals.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ActionRow
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.RowAction
import com.fernandocorreia.khepri.core.ui.abbreviatedDate
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.busy
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalMilestone

@Composable
internal fun MilestoneSection(
    milestones: List<GoalMilestone>,
    state: GoalUiState,
    onEvent: (GoalEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    GroupedSection(modifier, header = stringResource(R.string.milestones)) {
        milestones.forEach { milestone ->
            key(milestone.id) { MilestoneRow(milestone, milestone.id !in state.pending, onEvent) }
        }
        RefusalRow(state, GoalPart.Milestones)
        NewMilestone(state, onEvent)
    }
}

/** A milestone: a tap marks it done, or not. */
@Composable
private fun MilestoneRow(milestone: GoalMilestone, enabled: Boolean, onEvent: (GoalEvent) -> Unit) {
    val spoken = stringResource(if (milestone.done) R.string.done else R.string.not_done)
    val actions =
        listOf(
            RowAction(stringResource(R.string.edit), R.drawable.ic_edit, "milestone-edit") {
                onEvent(GoalEvent.EditMilestone(milestone))
            },
            RowAction(
                stringResource(R.string.delete),
                R.drawable.ic_delete,
                "milestone-delete",
                destructive = true,
            ) {
                onEvent(GoalEvent.DeleteMilestone(milestone.id))
            },
        )
    ActionRow(
        milestone.title,
        actions,
        "milestone-${milestone.id}",
        Modifier.busy(!enabled),
        enabled = enabled,
        onClick = { onEvent(GoalEvent.Mark(milestone.id, !milestone.done)) },
        role = Role.Checkbox,
    ) {
        Icon(
            painterResource(if (milestone.done) R.drawable.ic_check_circle else R.drawable.ic_circle),
            contentDescription = null,
            tint = KhepriTheme.colors.signal,
            modifier = Modifier.size(24.dp),
        )
        Column(
            Modifier.weight(1f).semantics {
                toggleableState = ToggleableState(milestone.done)
                stateDescription = spoken
            },
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                milestone.title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (milestone.done) KhepriTheme.colors.mutedForeground else KhepriTheme.colors.foreground,
                textDecoration = if (milestone.done) TextDecoration.LineThrough else null,
            )
            milestone.due?.let {
                Text(
                    stringResource(R.string.by_x_2, abbreviatedDate(it, appLocale())),
                    style = MaterialTheme.typography.bodySmall,
                    color = KhepriTheme.colors.mutedForeground,
                )
            }
        }
    }
}

@Composable
private fun NewMilestone(state: GoalUiState, onEvent: (GoalEvent) -> Unit) {
    ControlRow {
        Row(
            horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            KhepriTextField(
                value = state.milestone,
                onValueChange = { onEvent(GoalEvent.Type(it)) },
                label = stringResource(R.string.add_a_milestone),
                keyboardOptions =
                    KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onEvent(GoalEvent.AddMilestone) }),
                modifier = Modifier.weight(1f).testTag("goal-new-milestone"),
            )
            if (state.milestone.isNotBlank()) {
                TextButton(
                    onClick = { onEvent(GoalEvent.AddMilestone) },
                    enabled = state.canAdd,
                    modifier = Modifier.testTag("goal-add-milestone"),
                ) {
                    Text(stringResource(R.string.add))
                }
            }
        }
    }
}
