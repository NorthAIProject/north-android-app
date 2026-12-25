package com.fernandocorreia.khepri.feature.progress.ui.goals.form

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.ui.HoldSheet
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.FormSheet
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SwitchRow
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import kotlin.math.roundToInt

@Composable
fun GoalNoteScreen(viewModel: GoalNoteViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HoldSheet(state.saving)
    GoalNoteContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun GoalNoteContent(
    state: GoalNoteUiState,
    onEvent: (GoalNoteEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    FormSheet(
        stringResource(R.string.add_a_note),
        state.save,
        onSave = { onEvent(GoalNoteEvent.Save) },
        onCancel = { onEvent(GoalNoteEvent.Cancel) },
        tag = "goal-note-sheet",
        modifier = modifier,
    ) {
        Words(
            state.text,
            R.string.what_happened_2,
            null,
            { onEvent(GoalNoteEvent.Text(it)) },
            "goal-note",
            minLines = MIN_LINES,
        )
        GroupedSection {
            SwitchRow(
                stringResource(R.string.say_how_far_along),
                state.saysProgress,
                { onEvent(GoalNoteEvent.SayProgress(it)) },
                Modifier.testTag("goal-note-says-progress"),
            )
            if (state.saysProgress) ProgressRow(state.progress, onEvent)
        }
    }
}

@Composable
private fun ProgressRow(progress: Int, onEvent: (GoalNoteEvent) -> Unit) {
    val label = stringResource(R.string.progress)
    val value = stringResource(R.string.x_x_10, progress)
    val slider = remember {
        SliderState(
            steps = GoalNoteUiState.DONE / GoalNoteUiState.STEP - 1,
            trackRange = 0f..GoalNoteUiState.DONE.toFloat(),
        )
    }
    slider.value = progress.toFloat()
    ControlRow {
        Column {
            // The slider says both.
            Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, Arrangement.SpaceBetween) {
                BodyText(label)
                BodyText(value, quiet = true)
            }
            Slider(
                state = slider,
                onValueChange = { onEvent(GoalNoteEvent.Progress(it.roundToInt())) },
                modifier =
                    Modifier.testTag("goal-note-progress").semantics {
                        contentDescription = label
                        stateDescription = value
                    },
                colors =
                    SliderDefaults.colors(
                        thumbColor = KhepriTheme.colors.signal,
                        activeTrackColor = KhepriTheme.colors.signal,
                        inactiveTrackColor = KhepriTheme.colors.muted,
                        activeTickColor = Color.Transparent,
                        inactiveTickColor = Color.Transparent,
                    ),
            )
        }
    }
}

private const val MIN_LINES = 3

@Preview
@Composable
private fun GoalNotePreview() {
    KhepriTheme { GoalNoteContent(GoalNoteUiState("Ran 12 km, felt easy.", saysProgress = true, 40), onEvent = {}) }
}
