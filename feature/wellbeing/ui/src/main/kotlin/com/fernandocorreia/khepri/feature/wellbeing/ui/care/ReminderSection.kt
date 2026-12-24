package com.fernandocorreia.khepri.feature.wellbeing.ui.care

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ActionRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.RowAction
import com.fernandocorreia.khepri.core.ui.busy
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Reminder

@Composable
internal fun ReminderSection(
    reminders: List<Reminder>,
    state: CareUiState,
    onEvent: (CareEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    GroupedSection(
        modifier,
        header = stringResource(R.string.reminders),
        footer = stringResource(R.string.nudges_for_things_like_protein_after),
    ) {
        reminders.forEach { reminder ->
            key(reminder.id) { ReminderRow(reminder, reminder.id !in state.pending, onEvent) }
        }
        RefusalRow(state, CarePart.Reminders)
        AddRow(R.string.add_a_reminder, { onEvent(CareEvent.AddReminder) }, "care-add-reminder")
    }
}

/** A reminder and its switch: a tap anywhere on the row turns it on or off. */
@Composable
private fun ReminderRow(reminder: Reminder, enabled: Boolean, onEvent: (CareEvent) -> Unit) {
    val colors = KhepriTheme.colors
    val time = clockText(reminder.time)
    val delete =
        RowAction(stringResource(R.string.delete), R.drawable.ic_delete, "care-delete-reminder", destructive = true) {
            onEvent(CareEvent.DeleteReminder(reminder.id))
        }
    ActionRow(
        reminder.label,
        listOf(delete),
        "care-reminder-${reminder.id}",
        Modifier.busy(!enabled),
        enabled = enabled,
        onClick = { onEvent(CareEvent.SwitchReminder(reminder.id, !reminder.enabled)) },
        role = Role.Switch,
    ) {
        Column(
            Modifier.weight(1f).semantics { toggleableState = ToggleableState(reminder.enabled) },
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(reminder.label, style = MaterialTheme.typography.bodyLarge)
            Text(
                if (reminder.due) stringResource(R.string.x_due_now, time) else time,
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = if (reminder.due) colors.ember else colors.mutedForeground,
            )
        }
        Switch(
            checked = reminder.enabled,
            onCheckedChange = null,
            enabled = enabled,
            colors =
                SwitchDefaults.colors(
                    checkedTrackColor = colors.signal,
                    checkedThumbColor = colors.primaryForeground,
                    uncheckedTrackColor = colors.muted,
                    uncheckedBorderColor = colors.border,
                ),
        )
    }
}
