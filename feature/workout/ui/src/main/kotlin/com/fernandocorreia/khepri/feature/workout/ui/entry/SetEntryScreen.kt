package com.fernandocorreia.khepri.feature.workout.ui.entry

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.Segment
import com.fernandocorreia.khepri.core.ui.Segments
import com.fernandocorreia.khepri.core.ui.SheetHeader
import com.fernandocorreia.khepri.core.ui.StepperRow
import com.fernandocorreia.khepri.core.ui.SwitchRow
import com.fernandocorreia.khepri.feature.workout.domain.model.PastSet
import com.fernandocorreia.khepri.feature.workout.domain.model.SetKind
import com.fernandocorreia.khepri.feature.workout.ui.components.setText

@Composable
fun SetEntryScreen(viewModel: SetEntryViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SetEntryContent(state, viewModel::onEvent, modifier)
}

/** The form scrolls; Log Set stays under the thumb, over the keyboard too. */
@Composable
internal fun SetEntryContent(state: SetEntryUiState, onEvent: (SetEntryEvent) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().imePadding().testTag("set-entry-sheet")) {
        SheetHeader(title(state), onCancel = { onEvent(SetEntryEvent.Cancel) })
        Column(
            Modifier.weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = KhepriTheme.spacing.lg, vertical = KhepriTheme.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
        ) {
            Kind(state, onEvent)
            Weight(state, onEvent)
            GroupedSection {
                StepperRow(
                    pluralStringResource(R.plurals.x_reps_2, state.reps, state.reps),
                    state.reps,
                    SetEntryUiState.REPS,
                    onChange = { onEvent(SetEntryEvent.Reps(it)) },
                    tag = "set-reps",
                    enabled = state.isLoaded,
                )
            }
            Reserve(state.rir, { onEvent(SetEntryEvent.Reserve(it)) })
        }
        ProminentButton(
            stringResource(R.string.log_set),
            onClick = { onEvent(SetEntryEvent.Log) },
            modifier = Modifier.padding(KhepriTheme.spacing.lg).testTag("log-set"),
            enabled = state.entry != null,
        )
    }
}

@Composable
private fun title(state: SetEntryUiState): String =
    when {
        !state.isLoaded -> ""
        state.kind == SetKind.WarmUp -> stringResource(R.string.x_warm_up, state.exerciseName)
        else -> stringResource(R.string.x_set_x, state.exerciseName, state.setNumber)
    }

@Composable
private fun Kind(state: SetEntryUiState, onEvent: (SetEntryEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
        Segments(
            listOf(
                Segment(SetKind.Work, stringResource(R.string.work), "set-kind-work"),
                Segment(SetKind.WarmUp, stringResource(R.string.warm_up), "set-kind-warm-up"),
                Segment(SetKind.Drop, stringResource(R.string.drop_set), "set-kind-drop"),
            ),
            state.kind,
            { onEvent(SetEntryEvent.Kind(it)) },
        )
        if (state.kind == SetKind.WarmUp) {
            Footnote(stringResource(R.string.left_out_of_volume_and_records_set_x_is, state.setNumber))
        }
    }
}

@Composable
private fun Weight(state: SetEntryUiState, onEvent: (SetEntryEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
        GroupedSection(header = stringResource(R.string.weight)) {
            if (!state.isBodyweight) WeightRow(state, onEvent)
            SwitchRow(
                stringResource(R.string.bodyweight),
                state.isBodyweight,
                { onEvent(SetEntryEvent.Bodyweight(it)) },
                Modifier.testTag("set-bodyweight"),
                enabled = state.isLoaded,
            )
        }
        if (state.suggestion != null && state.kind != SetKind.WarmUp) {
            Footnote(stringResource(R.string.suggested_x, state.suggestion), Modifier.testTag("set-suggestion"))
        }
        if (state.lastTime.isNotEmpty()) Footnote(lastTimeText(state.lastTime, state.imperial))
    }
}

@Composable
private fun lastTimeText(sets: List<PastSet>, imperial: Boolean): String {
    val done = sets.map {
        val set = setText(it.weightKg, it.reps, imperial, withUnit = false)
        if (it.kind == SetKind.WarmUp) stringResource(R.string.warm_up_x, set) else set
    }
    return stringResource(R.string.last_time_x, done.joinToString("; "))
}

@Composable
private fun Reserve(rir: Int?, onChoose: (Int?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
        Eyebrow(stringResource(R.string.reps_in_reserve), Modifier.semantics { heading() })
        ReserveChoices(rir, onChoose)
        Footnote(stringResource(R.string.how_many_more_you_could_have_done_0_is))
    }
}

@Composable
private fun Footnote(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = KhepriTheme.colors.mutedForeground,
        modifier = modifier,
    )
}

@Preview
@Composable
private fun SetEntryPreview() {
    KhepriTheme {
        SetEntryContent(
            SetEntryUiState("Goblet squat", 2, stepped = 22.5, reps = 8, rir = 2, isLoaded = true),
            onEvent = {},
        )
    }
}
