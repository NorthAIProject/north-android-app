package com.fernandocorreia.khepri.feature.wellbeing.ui.care.sheets

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.ui.HoldSheet
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.Segment
import com.fernandocorreia.khepri.core.ui.Segments
import com.fernandocorreia.khepri.core.ui.StepperRow
import com.fernandocorreia.khepri.feature.wellbeing.ui.form.FormSheet

@Composable
fun SleepScreen(viewModel: SleepViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HoldSheet(state.saving)
    SleepContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun SleepContent(state: SleepUiState, onEvent: (SleepEvent) -> Unit, modifier: Modifier = Modifier) {
    FormSheet(
        stringResource(R.string.last_night),
        state.save,
        onSave = { onEvent(SleepEvent.Save) },
        onCancel = { onEvent(SleepEvent.Cancel) },
        tag = "sleep-sheet",
        modifier = modifier,
    ) {
        GroupedSection(header = stringResource(R.string.slept)) {
            StepperRow(
                stringResource(R.string.x_h_2, state.hours),
                state.hours,
                0..state.maxHours,
                { onEvent(SleepEvent.Hours(it)) },
                "sleep-hours",
                enabled = !state.saving,
            )
            StepperRow(
                stringResource(R.string.x_min, state.minutes),
                state.minutes,
                0..maxOf(SleepUiState.LAST_STEP, state.minutes),
                { onEvent(SleepEvent.Minutes(it)) },
                "sleep-minutes",
                step = SleepUiState.MINUTE_STEP,
                enabled = !state.saving,
            )
        }
        GroupedSection(header = stringResource(R.string.quality)) {
            ControlRow {
                Segments(
                    (1..SleepUiState.MAX_QUALITY).map { Segment<Int?>(it, "$it", "sleep-quality-$it") },
                    state.quality,
                    onSelect = { picked -> picked?.let { onEvent(SleepEvent.Quality(it)) } },
                )
            }
        }
    }
}

@Preview
@Composable
private fun SleepPreview() {
    KhepriTheme { SleepContent(SleepUiState(), onEvent = {}) }
}
