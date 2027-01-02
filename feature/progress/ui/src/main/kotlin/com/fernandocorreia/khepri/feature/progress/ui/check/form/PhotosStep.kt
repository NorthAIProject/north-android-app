package com.fernandocorreia.khepri.feature.progress.ui.check.form

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.IconLine
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.Segment
import com.fernandocorreia.khepri.core.ui.Segments
import com.fernandocorreia.khepri.core.ui.SwitchRow
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.model.PoseState
import com.fernandocorreia.khepri.feature.progress.domain.model.ReadingAnswer
import com.fernandocorreia.khepri.feature.progress.ui.R as ProgressR
import com.fernandocorreia.khepri.feature.progress.ui.check.LockedPhotosRow
import com.fernandocorreia.khepri.feature.progress.ui.check.label
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText

/**
 * The photos, which nobody has to take. Where something can read them, an estimate is asked for with a button that
 * names who gets them; where nothing can, they are kept to compare later and the page says only that.
 */
@Composable
internal fun PhotosStep(
    state: NewCheckUiState,
    onEvent: (NewCheckEvent) -> Unit,
    hasCamera: Boolean,
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg)) {
        ReaderNote(state, onEvent)
        StandingSection(state, onEvent)
        GroupedSection(header = stringResource(R.string.photos)) {
            if (state.last?.isNotEmpty() == true) LockedPhotosRow(state.gate, onUnlock)
            Pose.entries.forEach { PoseRow(it, state, onEvent, hasCamera) }
        }
        ChoicesSection(state, onEvent)
        (state.problem as? FormProblem.Refused)?.let { RefusedSection(it.answer, state, onEvent) }
        ProblemLine(state.problem)
        if (state.work == FormWork.Reading) WorkingLine()
        Buttons(state, onEvent)
    }
}

/** What there is to know before choosing photos: whether they can be read, and how to take them. */
@Composable
private fun ReaderNote(state: NewCheckUiState, onEvent: (NewCheckEvent) -> Unit) {
    val reader = state.reader
    when {
        reader is Outcome.Err ->
            ErrorLine(reader.error, "progress-reader-error", onRetry = { onEvent(NewCheckEvent.AskReader) })
        state.needsSharing ->
            GroupedSection(Modifier.testTag("progress-sharing-off")) {
                GroupedRow {
                    IconLine(
                        stringResource(R.string.progress_read_consent_needed),
                        R.drawable.ic_info,
                        KhepriTheme.colors.mutedForeground,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                NavigationRow(
                    stringResource(R.string.progress_read_consent_needed_link),
                    onClick = { onEvent(NewCheckEvent.OpenSharing) },
                    modifier = Modifier.testTag("progress-sharing-link"),
                )
            }
        else -> Unit
    }
    AgeGateSection(state.person?.ageGate, onOpen = { onEvent(NewCheckEvent.OpenBodyAndGoal) })
    GroupedSection {
        GroupedRow {
            Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
                TIPS.forEach { BodyText(stringResource(it)) }
            }
        }
    }
}

@Composable
private fun StandingSection(state: NewCheckUiState, onEvent: (NewCheckEvent) -> Unit) {
    GroupedSection(
        header = stringResource(R.string.progress_posestate),
        footer = stringResource(R.string.progress_posestate_help),
    ) {
        ControlRow {
            Segments(
                PoseState.entries.map { Segment(it, stringResource(it.label), "standing-${it.name.lowercase()}") },
                state.choices.pose,
                onSelect = { onEvent(NewCheckEvent.Choose(state.choices.copy(pose = it))) },
            )
        }
    }
}

/** Hiding the face is on until it is switched off. Keeping is asked only where the photos have another use. */
@Composable
private fun ChoicesSection(state: NewCheckUiState, onEvent: (NewCheckEvent) -> Unit) {
    val choices = state.choices
    val enabled = state.work == null
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
        GroupedSection {
            SwitchRow(
                stringResource(R.string.progress_face_hide),
                choices.hideFace,
                { onEvent(NewCheckEvent.Choose(choices.copy(hideFace = it))) },
                Modifier.testTag("progress-hide-face"),
                detail = stringResource(R.string.progress_face_help),
                enabled = enabled,
            )
            if (state.reading != null) {
                SwitchRow(
                    stringResource(R.string.progress_keep),
                    choices.keep,
                    { onEvent(NewCheckEvent.Choose(choices.copy(keep = it))) },
                    Modifier.testTag("progress-keep"),
                    detail =
                        stringResource(if (choices.keep) R.string.progress_keep_on else R.string.progress_keep_off),
                    enabled = enabled,
                )
            }
        }
        if (state.reading == null && state.isKeeping) {
            IconLine(
                stringResource(R.string.progress_photos_kept),
                ProgressR.drawable.ic_lock,
                KhepriTheme.colors.mutedForeground,
                Modifier.padding(horizontal = KhepriTheme.spacing.lg).testTag("progress-kept-note"),
            )
        }
    }
}

/** Nothing was guessed: why not, what to do for the next photos, and the two ways on. */
@Composable
private fun RefusedSection(
    answer: ReadingAnswer.Refused,
    state: NewCheckUiState,
    onEvent: (NewCheckEvent) -> Unit,
) {
    GroupedSection(
        Modifier.testTag("progress-refused").semantics { liveRegion = LiveRegionMode.Polite },
        header = stringResource(R.string.progress_rejected_title),
        footer = stringResource(R.string.progress_rejected_body),
    ) {
        answer.reasons.sorted().forEach { reason ->
            GroupedRow {
                IconLine(
                    stringResource(reason.label),
                    R.drawable.ic_warning,
                    KhepriTheme.colors.foreground,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        if (answer.tips.isNotEmpty()) {
            GroupedRow {
                Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
                    BodyText(stringResource(R.string.progress_rejected_tips))
                    answer.tips.forEach { BodyText(it, quiet = true) }
                }
            }
        }
        ControlRow {
            Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
                ProminentButton(
                    stringResource(R.string.progress_rejected_retake),
                    onClick = { onEvent(NewCheckEvent.Retake) },
                    modifier = Modifier.testTag("progress-retake"),
                )
                OutlinedButton(
                    onClick = { onEvent(NewCheckEvent.Save(Finish.NumbersOnly)) },
                    enabled = state.can(Finish.NumbersOnly),
                    modifier = Modifier.fillMaxWidth().testTag("progress-use-tape"),
                ) {
                    Text(stringResource(R.string.progress_rejected_tape))
                }
            }
        }
    }
}

@Composable
private fun WorkingLine() {
    Column(
        Modifier.fillMaxWidth().testTag("progress-reading").semantics(mergeDescendants = true) {
            liveRegion = LiveRegionMode.Polite
        },
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator()
        BodyText(stringResource(R.string.progress_read_working))
    }
}

/**
 * Who gets the photos is said right over the button that sends them. Refused ones are not sent again as they are, and
 * [RefusedSection] has the way on without them.
 */
@Composable
private fun Buttons(state: NewCheckUiState, onEvent: (NewCheckEvent) -> Unit) {
    val reader = state.reading
    val save = { finish: Finish -> onEvent(NewCheckEvent.Save(finish)) }
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
        if (reader == null) {
            val finish = if (state.isKeeping) Finish.WithPhotos else Finish.NumbersOnly
            ProminentButton(
                stringResource(if (state.isKeeping) R.string.progress_save else R.string.progress_save_numbers),
                onClick = { save(finish) },
                modifier = Modifier.testTag("progress-save"),
                enabled = state.can(finish),
                loading = state.work == FormWork.Saving,
            )
        } else {
            val isRefused = state.problem is FormProblem.Refused
            if (!isRefused) {
                BodyText(
                    stringResource(reader.consent, reader.provider),
                    Modifier.testTag("progress-consent"),
                    quiet = true,
                )
                ProminentButton(
                    stringResource(R.string.progress_read),
                    onClick = { save(Finish.WithEstimate) },
                    modifier = Modifier.testTag("progress-estimate"),
                    enabled = state.can(Finish.WithEstimate),
                    loading = state.work != null,
                )
            }
            val keeps = state.choices.keep && state.chosen.files.isNotEmpty()
            val other = if (keeps) Finish.WithPhotos else Finish.NumbersOnly
            if (keeps || !isRefused) {
                OutlinedButton(
                    onClick = { save(other) },
                    enabled = state.can(other),
                    modifier = Modifier.fillMaxWidth().testTag("progress-save"),
                ) {
                    Text(stringResource(if (keeps) R.string.progress_save_unread else R.string.progress_save_numbers))
                }
            }
        }
        TextButton(
            onClick = { onEvent(NewCheckEvent.Go(FormStep.Numbers)) },
            enabled = state.work == null,
            modifier = Modifier.fillMaxWidth().testTag("progress-back"),
        ) {
            Text(stringResource(R.string.progress_step_back))
        }
    }
}

private val PhotoReader.consent: Int
    get() = if (own) R.string.progress_read_consent_own else R.string.progress_read_consent

private val TIPS =
    listOf(
        R.string.progress_tip_light,
        R.string.progress_tip_distance,
        R.string.progress_tip_clothes,
        R.string.progress_tip_same,
    )
