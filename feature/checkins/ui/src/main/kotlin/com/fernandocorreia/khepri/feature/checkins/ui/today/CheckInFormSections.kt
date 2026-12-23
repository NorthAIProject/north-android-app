package com.fernandocorreia.khepri.feature.checkins.ui.today

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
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
import com.fernandocorreia.khepri.feature.checkins.domain.model.GoalOption
import com.fernandocorreia.khepri.feature.checkins.ui.components.GoalLink
import com.fernandocorreia.khepri.feature.checkins.ui.components.OptionalScale
import com.fernandocorreia.khepri.feature.checkins.ui.components.ScalePicker
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val IME_SETTLE_MS = 1_000L

/** What the form draws: the check-in of [title]'s day as typed, new or [filed] before. */
internal data class CheckInFormState(
    val title: String,
    val filed: Boolean,
    val draft: CheckInDraft,
    val goals: List<GoalOption>,
    val goalMenuOpen: Boolean,
    val save: ActionState,
)

/**
 * iOS `CheckInForm`, in its order: mood and energy under the day, the optional stress and sleep quality, the words, the
 * tags and the goal, then Check In (Save Changes for a filed one) with the save's error under it. Once the keyboard has
 * risen for the tags, the last field, Check In scrolls up above it too.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun CheckInFormSections(
    state: CheckInFormState,
    onEvent: (CheckInEvent.Form) -> Unit,
    modifier: Modifier = Modifier,
) {
    val save = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val ime = WindowInsets.ime
    val imeTarget = WindowInsets.imeAnimationTarget
    val showSave = {
        scope.launch {
            withTimeoutOrNull(IME_SETTLE_MS) {
                snapshotFlow { ime.getBottom(density) to imeTarget.getBottom(density) }
                    .first { (now, target) -> target > 0 && now == target }
            } ?: return@launch
            save.bringIntoView()
        }
        Unit
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xl)) {
        Sections(state, onEvent, onTagsFocus = showSave)
        SaveButton(state, onEvent, Modifier.bringIntoViewRequester(save))
    }
}

@Composable
private fun Sections(state: CheckInFormState, onEvent: (CheckInEvent.Form) -> Unit, onTagsFocus: () -> Unit) {
    val draft = state.draft
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xl)) {
        FormSection(
            header = state.title,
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
            WordsFields(draft, onEvent, onTagsFocus)
            if (state.goals.isNotEmpty()) {
                GoalLink(
                    state.goals,
                    draft.goalId,
                    expanded = state.goalMenuOpen,
                    onExpandedChange = { onEvent(CheckInEvent.GoalMenu(it)) },
                    onPick = { onEvent(CheckInEvent.GoalChanged(it)) },
                )
            }
        }
    }
}

@Composable
private fun SaveButton(state: CheckInFormState, onEvent: (CheckInEvent.Form) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
        ProminentButton(
            text = stringResource(if (state.filed) R.string.save_changes else R.string.check_in_2),
            onClick = { onEvent(CheckInEvent.Save) },
            loading = state.save == ActionState.Running,
            modifier = Modifier.testTag("check-in-save"),
        )
        (state.save as? ActionState.Failed)?.let { SaveError(it.error) }
    }
}

@Composable
private fun WordsFields(draft: CheckInDraft, onEvent: (CheckInEvent.Form) -> Unit, onTagsFocus: () -> Unit) {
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
        TagsField(draft.tags, onChange = { onEvent(CheckInEvent.TagsChanged(it)) }, onFocus = onTagsFocus)
    }
}

/** It appears under the button at the end of the form, so it scrolls itself into view. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SaveError(error: AppError) {
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(error) { requester.bringIntoView() }
    Text(
        error.description(),
        style = MaterialTheme.typography.bodyMedium,
        color = KhepriTheme.colors.destructive,
        modifier =
            Modifier.bringIntoViewRequester(requester)
                .padding(horizontal = KhepriTheme.spacing.xs)
                .testTag("check-in-save-error")
                .semantics { liveRegion = LiveRegionMode.Polite },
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
