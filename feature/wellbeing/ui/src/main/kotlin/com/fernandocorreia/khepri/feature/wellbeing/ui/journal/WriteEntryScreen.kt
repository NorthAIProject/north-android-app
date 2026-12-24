package com.fernandocorreia.khepri.feature.wellbeing.ui.journal

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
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
import com.fernandocorreia.khepri.core.ui.SwitchRow
import com.fernandocorreia.khepri.feature.wellbeing.ui.form.FormSheet
import com.fernandocorreia.khepri.feature.wellbeing.ui.form.LongTextField

@Composable
fun WriteEntryScreen(viewModel: WriteEntryViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HoldSheet(state.saving)
    WriteEntryContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun WriteEntryContent(
    state: WriteEntryUiState,
    onEvent: (WriteEntryEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    FormSheet(
        stringResource(R.string.new_entry),
        state.save,
        onSave = { onEvent(WriteEntryEvent.Save) },
        onCancel = { onEvent(WriteEntryEvent.Cancel) },
        tag = "entry-sheet",
        modifier = modifier,
    ) {
        LongTextField(
            state.content,
            stringResource(R.string.whats_on_your_mind),
            { onEvent(WriteEntryEvent.Content(it)) },
            "entry-content",
            enabled = !state.saving,
        )
        GroupedSection {
            SwitchRow(
                stringResource(R.string.add_how_you_feel),
                state.withMood,
                { onEvent(WriteEntryEvent.WithMood(it)) },
                Modifier.testTag("entry-with-mood"),
                enabled = !state.saving,
            )
        }
        if (state.withMood) {
            GroupedSection(header = stringResource(R.string.mood)) {
                ControlRow {
                    Segments(
                        (1..WriteEntryUiState.MAX_MOOD).map { Segment(it, "$it", "entry-mood-$it") },
                        state.mood,
                        onSelect = { onEvent(WriteEntryEvent.Mood(it)) },
                    )
                }
            }
        }
    }
}

@Preview
@Composable
private fun WriteEntryPreview() {
    KhepriTheme { WriteEntryContent(WriteEntryUiState("Rest day.", withMood = true), onEvent = {}) }
}
