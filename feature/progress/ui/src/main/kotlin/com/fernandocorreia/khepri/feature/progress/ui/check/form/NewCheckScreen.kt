package com.fernandocorreia.khepri.feature.progress.ui.check.form

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.ui.HoldSheet
import com.fernandocorreia.khepri.core.ui.CollectEffects
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.DateDialog
import com.fernandocorreia.khepri.core.ui.DateRow
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.FormSheet
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.IconLine
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.hasCamera
import com.fernandocorreia.khepri.core.ui.rememberPhotoLaunchers
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckDraft
import com.fernandocorreia.khepri.feature.progress.domain.model.Measure
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.ui.R as ProgressR
import com.fernandocorreia.khepri.feature.progress.ui.check.confidence
import com.fernandocorreia.khepri.feature.progress.ui.check.label
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText
import java.text.DecimalFormatSymbols

/** A swipe or a tap outside does not close a form with something in it. Back leaves it, as Cancel does. */
@Composable
fun NewCheckScreen(viewModel: NewCheckViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val launchers =
        rememberPhotoLaunchers(
            onPick = { viewModel.onEvent(NewCheckEvent.PhotoPicked(it)) },
            onCameraClose = { viewModel.onEvent(NewCheckEvent.CameraClosed(it)) },
            onCameraMissing = { viewModel.onEvent(NewCheckEvent.CameraMissing) },
        )
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            NewCheckEffect.OpenPhotos -> launchers.pick()
            is NewCheckEffect.OpenCamera -> launchers.camera(effect.uri)
        }
    }
    HoldSheet(state.hasContent || state.save.running, onBack = { viewModel.onEvent(NewCheckEvent.Cancel) })
    val context = LocalContext.current
    val hasCamera = remember(context) { context.hasCamera() }
    NewCheckContent(state, viewModel::onEvent, hasCamera, modifier)
}

@Composable
internal fun NewCheckContent(
    state: NewCheckUiState,
    onEvent: (NewCheckEvent) -> Unit,
    hasCamera: Boolean,
    modifier: Modifier = Modifier,
) {
    FormSheet(
        stringResource(R.string.new_check),
        state.save,
        onSave = { onEvent(NewCheckEvent.Save) },
        onCancel = { onEvent(NewCheckEvent.Cancel) },
        tag = "progress-new-check",
        modifier = modifier,
    ) {
        PhotosSection(state, onEvent, hasCamera)
        state.reader?.let { EstimateSection(it, state, onEvent) }
        MeasurementsSection(state, onEvent)
    }
    if (state.overlay == FormOverlay.Calendar) {
        DateDialog(
            state.date,
            latest = state.today,
            onDismiss = { onEvent(NewCheckEvent.Show(null)) },
            onPick = { onEvent(NewCheckEvent.Date(it)) },
        )
    }
}

@Composable
private fun PhotosSection(state: NewCheckUiState, onEvent: (NewCheckEvent) -> Unit, hasCamera: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
        GroupedSection(
            header = stringResource(R.string.photos),
            footer = stringResource(R.string.front_and_side_photos_make_a_complete),
        ) {
            Pose.entries.forEach { PoseRow(it, state, onEvent, hasCamera) }
        }
        IconLine(
            stringResource(R.string.your_photos_are_private_only_you_can_see),
            ProgressR.drawable.ic_lock,
            KhepriTheme.colors.mutedForeground,
            Modifier.padding(horizontal = KhepriTheme.spacing.lg),
        )
    }
}

/** Names who gets the photos before any is sent. */
@Composable
private fun EstimateSection(reader: PhotoReader, state: NewCheckUiState, onEvent: (NewCheckEvent) -> Unit) {
    val sends =
        if (reader.own) R.string.sends_these_photos_to_x_on_your_own_key
        else R.string.sends_these_photos_to_x_to_estimate
    val mark = DecimalFormatSymbols.getInstance(appLocale()).decimalSeparator
    val isEstimating = state.work == FormWork.Estimating
    GroupedSection(footer = stringResource(sends, reader.provider)) {
        NavigationRow(
            stringResource(if (isEstimating) R.string.estimating else R.string.estimate_from_photos),
            onClick = { onEvent(NewCheckEvent.Estimate(mark)) },
            icon = painterResource(R.drawable.ic_sparkles),
            chevron = false,
            tint = KhepriTheme.colors.signal,
            enabled = state.canEstimate,
            modifier = Modifier.testTag("progress-estimate"),
        )
        state.estimateError?.let { ControlRow { ErrorLine(it, "progress-estimate-error") } }
        state.estimate?.let { EstimateNote(it) }
    }
}

/** What an estimate did, always called one: the person is about to save these numbers as theirs. */
@Composable
private fun EstimateNote(estimate: CheckDraft.Applied) {
    GroupedRow(Modifier.testTag("progress-estimate-note").semantics { liveRegion = LiveRegionMode.Polite }) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
            QuietText(
                stringResource(R.string.estimate_not_a_measurement_x, stringResource(estimate.clarity.confidence))
            )
            if (estimate.notes.isNotEmpty()) BodyText(estimate.notes)
            if (estimate.filled > 0) QuietText(stringResource(R.string.empty_fields_were_filled_in_check_them))
            if (estimate.filled == 0 && estimate.kept == 0) {
                QuietText(stringResource(R.string.nothing_could_be_estimated_from_these))
            }
            if (estimate.kept > 0) QuietText(stringResource(R.string.numbers_you_had_already_entered_were))
        }
    }
}

@Composable
private fun MeasurementsSection(state: NewCheckUiState, onEvent: (NewCheckEvent) -> Unit) {
    GroupedSection(
        header = stringResource(R.string.measurements),
        footer = stringResource(R.string.waist_at_the_navel_relaxed_tape_level),
    ) {
        DateRow(
            stringResource(R.string.date),
            state.date,
            onOpen = { onEvent(NewCheckEvent.Show(FormOverlay.Calendar)) },
            tag = "progress-date",
        )
        Measure.entries.forEach { measure ->
            val unit = stringResource(if (measure == Measure.Weight) R.string.unit_kg else R.string.unit_cm)
            val wrong = stringResource(R.string.enter_a_number_above_zero).takeIf { measure in state.draft.invalid }
            val label = "${stringResource(measure.label)} ($unit)"
            ControlRow {
                KhepriTextField(
                    value = state.draft.typed[measure].orEmpty(),
                    onValueChange = { onEvent(NewCheckEvent.Type(measure, it)) },
                    label = label,
                    error = wrong,
                    keyboardOptions =
                        KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = if (measure == Measure.entries.last()) ImeAction.Done else ImeAction.Next,
                        ),
                    modifier = Modifier.testTag("progress-${measure.name.lowercase()}"),
                )
            }
        }
    }
}

@Preview
@Composable
private fun NewCheckPreview() {
    KhepriTheme { NewCheckContent(previewNewCheck, onEvent = {}, hasCamera = true) }
}
