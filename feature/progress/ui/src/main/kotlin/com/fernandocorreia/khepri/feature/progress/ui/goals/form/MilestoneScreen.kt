package com.fernandocorreia.khepri.feature.progress.ui.goals.form

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.ui.HoldSheet
import com.fernandocorreia.khepri.core.ui.FormSheet
import com.fernandocorreia.khepri.core.ui.R
import java.time.LocalDate

@Composable
fun MilestoneScreen(viewModel: MilestoneViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HoldSheet(state.saving)
    MilestoneContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun MilestoneContent(
    state: MilestoneUiState,
    onEvent: (MilestoneEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    FormSheet(
        stringResource(R.string.edit_milestone),
        state.save,
        onSave = { onEvent(MilestoneEvent.Save) },
        onCancel = { onEvent(MilestoneEvent.Cancel) },
        tag = "milestone-sheet",
        modifier = modifier,
    ) {
        Words(state.title, R.string.milestone, null, { onEvent(MilestoneEvent.Title(it)) }, "milestone-title")
        DaySection(
            stringResource(R.string.target_date),
            state.day,
            { onEvent(MilestoneEvent.Day(it)) },
            "milestone-day",
        )
    }
    DayDialog(state.day, { onEvent(MilestoneEvent.Day(it)) })
}

@Preview
@Composable
private fun MilestonePreview() {
    KhepriTheme {
        MilestoneContent(
            MilestoneUiState("Run 16 km", DayChoice(on = true, LocalDate.of(2026, 11, 1))),
            onEvent = {},
        )
    }
}
