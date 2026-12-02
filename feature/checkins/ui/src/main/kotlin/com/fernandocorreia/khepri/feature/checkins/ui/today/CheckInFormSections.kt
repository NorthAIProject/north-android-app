package com.fernandocorreia.khepri.feature.checkins.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.ActionState
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.description
import com.fernandocorreia.khepri.feature.checkins.ui.components.GoalLink
import com.fernandocorreia.khepri.feature.checkins.ui.components.OptionalScale
import com.fernandocorreia.khepri.feature.checkins.ui.components.ScalePicker

/**
 * iOS `CheckInForm`, in its order: mood and energy under "Today", the optional stress and sleep quality, the words, the
 * tags and the goal, then Check In (Save Changes for today's existing one) with the save's error under it.
 */
@Composable
internal fun CheckInFormSections(
    state: CheckInUiState,
    onEvent: (CheckInEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xl)) {
        Sections(state, onEvent)
        SaveButton(state, onEvent)
    }
}

@Composable
private fun Sections(state: CheckInUiState, onEvent: (CheckInEvent) -> Unit) {
    val draft = state.draft
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xl)) {
        FormSection(
            header = stringResource(R.string.today),
            footer = stringResource(R.string.text_1_is_rough_5_is_great),
        ) {
            ScalePicker(
                stringResource(R.string.mood),
                draft.mood,
                { onEvent(CheckInEvent.MoodChanged(it)) },
                "check-in-mood",
            )
            ScalePicker(
                stringResource(R.string.energy),
                draft.energy,
                { onEvent(CheckInEvent.EnergyChanged(it)) },
                "check-in-energy",
            )
        }
        FormSection(footer = stringResource(R.string.optional_stress_1_is_calm_5_is)) {
            OptionalScale(
                stringResource(R.string.stress),
                draft.stress,
                { onEvent(CheckInEvent.StressChanged(it)) },
                "check-in-stress",
            )
            OptionalScale(
                stringResource(R.string.sleep_quality),
                draft.sleepQuality,
                { onEvent(CheckInEvent.SleepQualityChanged(it)) },
                "check-in-sleep-quality",
            )
        }
        FormSection {
            WordsFields(draft, onEvent)
            if (state.goalOptions.isNotEmpty()) {
                GoalLink(state.goalOptions, draft.goalId, onPick = { onEvent(CheckInEvent.GoalChanged(it)) })
            }
        }
    }
}

@Composable
private fun SaveButton(state: CheckInUiState, onEvent: (CheckInEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
        ProminentButton(
            text = stringResource(if (state.today == null) R.string.check_in_2 else R.string.save_changes),
            onClick = { onEvent(CheckInEvent.Save) },
            loading = state.save == ActionState.Running,
            modifier = Modifier.testTag("check-in-save"),
        )
        (state.save as? ActionState.Failed)?.let { SaveError(it.error) }
    }
}

@Composable
private fun WordsFields(draft: CheckInDraft, onEvent: (CheckInEvent) -> Unit) {
    val sentences = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
        KhepriTextField(
            value = draft.wins,
            onValueChange = { onEvent(CheckInEvent.WinsChanged(it)) },
            label = stringResource(R.string.a_win_however_small),
            singleLine = false,
            keyboardOptions = sentences,
            modifier = Modifier.testTag("check-in-wins"),
        )
        KhepriTextField(
            value = draft.challenges,
            onValueChange = { onEvent(CheckInEvent.ChallengesChanged(it)) },
            label = stringResource(R.string.what_got_in_the_way),
            singleLine = false,
            keyboardOptions = sentences,
            modifier = Modifier.testTag("check-in-challenges"),
        )
        KhepriTextField(
            value = draft.notes,
            onValueChange = { onEvent(CheckInEvent.NotesChanged(it)) },
            label = stringResource(R.string.anything_else),
            singleLine = false,
            keyboardOptions = sentences,
            modifier = Modifier.testTag("check-in-notes"),
        )
        TagsField(draft.tags, onChange = { onEvent(CheckInEvent.TagsChanged(it)) })
    }
}

/**
 * iOS's tags field: the hint is a placeholder, as there, because as a floating label it wraps at large text sizes.
 * TalkBack reads it whether or not the field is filled.
 */
@Composable
private fun TagsField(tags: String, onChange: (String) -> Unit) {
    val hint = stringResource(R.string.tags_separated_by_commas)
    OutlinedTextField(
        value = tags,
        onValueChange = onChange,
        placeholder = { Text(hint) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false),
        shape = RoundedCornerShape(KhepriTheme.radii.control),
        modifier = Modifier.fillMaxWidth().testTag("check-in-tags").semantics { contentDescription = hint },
    )
}

@Composable
private fun SaveError(error: AppError) {
    Text(
        error.description(),
        style = MaterialTheme.typography.bodyMedium,
        color = KhepriTheme.colors.destructive,
        modifier =
            Modifier.padding(horizontal = KhepriTheme.spacing.xs).testTag("check-in-save-error").semantics {
                liveRegion = LiveRegionMode.Polite
            },
    )
}

/** An iOS grouped-list section: an optional eyebrow, a card, an optional footnote. */
@Composable
internal fun FormSection(
    modifier: Modifier = Modifier,
    header: String? = null,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
        header?.let { Eyebrow(it, Modifier.padding(horizontal = KhepriTheme.spacing.xs)) }
        SurfaceCard(contentPadding = KhepriTheme.spacing.lg) {
            Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg), content = content)
        }
        footer?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = KhepriTheme.colors.mutedForeground,
                modifier = Modifier.padding(horizontal = KhepriTheme.spacing.xs),
            )
        }
    }
}
