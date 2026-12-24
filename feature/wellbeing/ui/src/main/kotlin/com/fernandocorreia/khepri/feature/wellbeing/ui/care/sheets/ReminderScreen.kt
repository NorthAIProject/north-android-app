package com.fernandocorreia.khepri.feature.wellbeing.ui.care.sheets

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.ui.HoldSheet
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.TimeDialog
import com.fernandocorreia.khepri.core.ui.TimeRow
import com.fernandocorreia.khepri.feature.wellbeing.ui.form.FormSheet

@Composable
fun ReminderScreen(viewModel: ReminderViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HoldSheet(state.saving)
    ReminderContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun ReminderContent(
    state: ReminderUiState,
    onEvent: (ReminderEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    FormSheet(
        stringResource(R.string.new_reminder),
        state.save,
        onSave = { onEvent(ReminderEvent.Save) },
        onCancel = { onEvent(ReminderEvent.Cancel) },
        tag = "reminder-sheet",
        modifier = modifier,
    ) {
        NameField(
            state.label,
            R.string.e_g_protein_after_training,
            { onEvent(ReminderEvent.Label(it)) },
            "reminder-label",
        )
        GroupedSection {
            TimeRow(
                stringResource(R.string.at),
                state.time,
                onOpen = { onEvent(ReminderEvent.TimePicker(open = true)) },
                tag = "reminder-time",
                enabled = !state.saving,
            )
        }
        DaysSection(state.days, { onEvent(ReminderEvent.Day(it)) })
    }
    if (state.pickingTime) {
        TimeDialog(
            stringResource(R.string.at),
            state.time,
            onDismiss = { onEvent(ReminderEvent.TimePicker(open = false)) },
            onPick = { onEvent(ReminderEvent.Time(it)) },
        )
    }
}

@Preview
@Composable
private fun ReminderPreview() {
    KhepriTheme { ReminderContent(ReminderUiState("Protein after training"), onEvent = {}) }
}
