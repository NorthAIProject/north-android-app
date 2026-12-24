package com.fernandocorreia.khepri.feature.today.ui.quickadd

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.AddButton
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.DateDialog
import com.fernandocorreia.khepri.core.ui.DateRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.today.domain.model.DayEntry
import com.fernandocorreia.khepri.feature.today.domain.model.DayMilestone
import java.time.LocalDate

/** "Months since" the dentist or a haircut: each marked done today, and new ones with the day they were last done. */
@Composable
internal fun TrackerSection(state: QuickAddUiState, onEvent: (QuickAddEvent) -> Unit, modifier: Modifier = Modifier) {
    val form = state.form
    val canAdd = state.canAdd(AddSection.Trackers)
    val lastDone = form.lastDone ?: state.today
    GroupedSection(modifier, header = stringResource(R.string.months_since)) {
        state.trackers.forEach { tracker ->
            Tracker(tracker, canAdd, onDone = { onEvent(QuickAddEvent.Add(DayEntry.TrackerDone(tracker.id))) })
        }
        ControlRow {
            KhepriTextField(
                value = form.tracker,
                onValueChange = { onEvent(QuickAddEvent.TrackerName(it)) },
                label = stringResource(R.string.dentist_haircut),
                keyboardOptions =
                    KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                modifier = Modifier.testTag("tracker-name"),
            )
        }
        DateRow(
            stringResource(R.string.last_done),
            lastDone,
            onOpen = { onEvent(QuickAddEvent.Show(AddPicker.LastDone)) },
            "tracker-date",
        )
        AddActionRow(
            stringResource(R.string.add_tracker),
            { onEvent(QuickAddEvent.AddTyped(AddSection.Trackers)) },
            enabled = canAdd && form.tracker.isNotBlank(),
            tag = "tracker-add",
        )
        NoteRow(AddSection.Trackers, state.notes[AddSection.Trackers])
    }
    if (state.picker == AddPicker.LastDone) {
        DateDialog(
            lastDone,
            latest = state.today,
            onDismiss = { onEvent(QuickAddEvent.Show(null)) },
            onPick = { onEvent(QuickAddEvent.LastDonePicked(it)) },
        )
    }
}

@Composable
private fun Tracker(tracker: DayMilestone, canAdd: Boolean, onDone: () -> Unit) {
    val action = stringResource(R.string.done_today)
    ControlRow {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                tracker.name,
                style = MaterialTheme.typography.bodyLarge,
                color = KhepriTheme.colors.foreground,
                modifier = Modifier.weight(1f),
            )
            AddButton(
                action,
                onDone,
                canAdd,
                "tracker-done-${tracker.id}",
                // Several rows have the same button: TalkBack says whose it is.
                Modifier.semantics { contentDescription = "$action, ${tracker.name}" },
            )
        }
    }
}

@Preview
@Composable
private fun TrackerSectionPreview() {
    KhepriTheme {
        TrackerSection(
            QuickAddUiState(
                LocalDate.of(2026, 12, 23),
                trackers = listOf(DayMilestone("t1", "Dentist", monthsSince = 7, fraction = 1.0, due = true)),
            ),
            onEvent = {},
        )
    }
}
