package com.fernandocorreia.khepri.feature.wellbeing.ui.care

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ActionRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.RowAction
import com.fernandocorreia.khepri.core.ui.busy
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Habit

@Composable
internal fun HabitSection(
    habits: List<Habit>,
    state: CareUiState,
    onEvent: (CareEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    GroupedSection(modifier, header = stringResource(R.string.habits)) {
        habits.forEach { habit -> key(habit.id) { HabitRow(habit, habit.id !in state.pending, onEvent) } }
        RefusalRow(state, CarePart.Habits)
        AddRow(R.string.add_a_habit, { onEvent(CareEvent.AddHabit) }, "care-add-habit")
    }
}

/** A habit: a tap marks it done today, or not. */
@Composable
private fun HabitRow(habit: Habit, enabled: Boolean, onEvent: (CareEvent) -> Unit) {
    val spoken = stringResource(if (habit.doneToday) R.string.done else R.string.not_done)
    val delete =
        RowAction(stringResource(R.string.delete), R.drawable.ic_delete, "care-delete-habit", destructive = true) {
            onEvent(CareEvent.DeleteHabit(habit.id))
        }
    ActionRow(
        habit.name,
        listOf(delete),
        "care-habit-${habit.id}",
        Modifier.busy(!enabled),
        enabled = enabled,
        onClick = { onEvent(CareEvent.MarkHabit(habit.id, !habit.doneToday)) },
        role = Role.Checkbox,
    ) {
        Icon(
            painterResource(if (habit.doneToday) R.drawable.ic_check_circle else R.drawable.ic_circle),
            contentDescription = null,
            tint = KhepriTheme.colors.signal,
            modifier = Modifier.size(24.dp),
        )
        Column(
            Modifier.weight(1f).semantics {
                toggleableState = ToggleableState(habit.doneToday)
                stateDescription = spoken
            },
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(habit.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                habit.words(),
                style = MaterialTheme.typography.bodySmall,
                color = KhepriTheme.colors.mutedForeground,
            )
        }
    }
}

@Composable
private fun Habit.words(): String =
    when {
        streak > 0 -> stringResource(R.string.x_day_streak, streak)
        scheduledToday -> stringResource(R.string.due_today)
        else -> stringResource(R.string.not_today)
    }

/** iOS's plain button at the end of a section, which opens the form for one more. */
@Composable
internal fun AddRow(label: Int, onClick: () -> Unit, tag: String, modifier: Modifier = Modifier) {
    NavigationRow(
        stringResource(label),
        onClick = onClick,
        icon = painterResource(R.drawable.ic_add),
        chevron = false,
        tint = KhepriTheme.colors.signal,
        modifier = modifier.testTag(tag),
    )
}
