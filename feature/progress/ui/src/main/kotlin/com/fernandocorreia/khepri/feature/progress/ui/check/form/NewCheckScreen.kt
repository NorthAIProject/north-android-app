package com.fernandocorreia.khepri.feature.progress.ui.check.form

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
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.ui.HoldSheet
import com.fernandocorreia.khepri.core.ui.CollectEffects
import com.fernandocorreia.khepri.core.ui.DateDialog
import com.fernandocorreia.khepri.core.ui.DialogAnswer
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.IconLine
import com.fernandocorreia.khepri.core.ui.QuestionDialog
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SheetHeader
import com.fernandocorreia.khepri.core.ui.hasCamera
import com.fernandocorreia.khepri.core.ui.rememberPhotoLaunchers
import com.fernandocorreia.khepri.feature.progress.ui.check.HiddenFromRecents
import com.fernandocorreia.khepri.feature.progress.ui.check.UnlockFor
import com.fernandocorreia.khepri.feature.progress.ui.check.rememberPhotoUnlock

/** A swipe or a tap outside does not close a form with something in it. Back goes a step back, then leaves it. */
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
    HoldSheet(state.isHeld, onBack = { viewModel.onEvent(NewCheckEvent.Back) })
    HiddenFromRecents()
    val unlock = rememberPhotoUnlock { _, isProved -> viewModel.onEvent(NewCheckEvent.Unlocked(isProved)) }
    val context = LocalContext.current
    val hasCamera = remember(context) { context.hasCamera() }
    NewCheckContent(state, viewModel::onEvent, hasCamera, onUnlock = { unlock(UnlockFor.Showing) }, modifier)
}

@Composable
internal fun NewCheckContent(
    state: NewCheckUiState,
    onEvent: (NewCheckEvent) -> Unit,
    hasCamera: Boolean,
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().imePadding().testTag("progress-new-check")) {
        SheetHeader(
            stringResource(R.string.progress_new_check),
            onCancel = { onEvent(NewCheckEvent.Cancel) },
            canCancel = state.work != FormWork.Saving,
        )
        key(state.step) {
            Column(
                Modifier.testTag("progress-form").verticalScroll(rememberScrollState()).padding(KhepriTheme.spacing.lg),
                verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
            ) {
                StepTitle(state.step)
                when (state.step) {
                    FormStep.Numbers -> NumbersStep(state, onEvent)
                    FormStep.Photos -> PhotosStep(state, onEvent, hasCamera, onUnlock)
                }
            }
        }
    }
    if (state.overlay == FormOverlay.Calendar) {
        DateDialog(
            state.date,
            latest = state.today,
            onDismiss = { onEvent(NewCheckEvent.Show(null)) },
            onPick = { onEvent(NewCheckEvent.Date(it)) },
        )
    }
    if (state.overlay == FormOverlay.Discard) DiscardQuestion(onEvent)
}

@Composable
private fun DiscardQuestion(onEvent: (NewCheckEvent) -> Unit) {
    val stay = { onEvent(NewCheckEvent.Show(null)) }
    QuestionDialog(
        title = stringResource(R.string.progress_discard_title),
        text = stringResource(R.string.progress_discard_text),
        onDismiss = stay,
        confirm = {
            DialogAnswer(
                stringResource(R.string.discard),
                "progress-discard",
                onClick = { onEvent(NewCheckEvent.Discard) },
                destructive = true,
            )
        },
        dismiss = { DialogAnswer(stringResource(R.string.progress_discard_keep), "progress-discard-keep", stay) },
    )
}

@Composable
private fun StepTitle(step: FormStep) {
    val name = if (step == FormStep.Numbers) R.string.progress_step_numbers else R.string.progress_step_photos
    Column(
        Modifier.padding(horizontal = KhepriTheme.spacing.lg).semantics(mergeDescendants = true) {
            heading()
            liveRegion = LiveRegionMode.Polite
        }
    ) {
        Eyebrow(stringResource(R.string.progress_step, step.ordinal + 1, FormStep.entries.size))
        Text(stringResource(name), style = MaterialTheme.typography.titleLarge)
    }
}

/** Why the last thing asked for did not happen. A refusal of the photos has more to say: [RefusedSection]. */
@Composable
internal fun ProblemLine(problem: FormProblem?, modifier: Modifier = Modifier) {
    val text =
        when (problem) {
            is FormProblem.Failed -> return ErrorLine(problem.error, "progress-form-error", modifier)
            FormProblem.ReadFailed -> R.string.progress_read_failed
            FormProblem.ReadToday -> R.string.progress_read_today
            is FormProblem.Refused,
            null -> return
        }
    IconLine(
        stringResource(text),
        R.drawable.ic_error,
        KhepriTheme.colors.destructive,
        modifier.testTag("progress-form-error").semantics { liveRegion = LiveRegionMode.Polite },
        MaterialTheme.typography.bodyMedium,
    )
}

@Preview
@Composable
private fun NewCheckPreview() {
    KhepriTheme { NewCheckContent(previewNewCheck, onEvent = {}, hasCamera = true, onUnlock = {}) }
}
