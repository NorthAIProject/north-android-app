package com.fernandocorreia.khepri.feature.settings.ui.coaching

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.settings.domain.model.CoachingPreset
import com.fernandocorreia.khepri.feature.settings.domain.model.CoachingTone
import com.fernandocorreia.khepri.feature.settings.ui.account.previewProfile
import com.fernandocorreia.khepri.feature.settings.ui.edit.ChoiceRow
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
import com.fernandocorreia.khepri.feature.settings.ui.edit.EditablePage

@Composable
internal fun CoachingStylePage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CoachingStyleViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CoachingStyleContent(state, viewModel::onEvent, onBack, modifier)
}

/** The three presets, the person's own words (2 to 6 lines) and the four tones (iOS `CoachingSettings`). */
@Composable
internal fun CoachingStyleContent(
    state: CoachingStyleUiState,
    onEvent: (CoachingStyleEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    EditablePage(
        title = stringResource(R.string.coaching_style),
        editable = state.profile,
        onBack = onBack,
        onRetry = { onEvent(CoachingStyleEvent.Retry) },
        tag = "coaching-style-page",
        modifier = modifier,
        onSave = { onEvent(CoachingStyleEvent.Save) },
        canSave = state.canSave,
    ) { profile ->
        GroupedSection(Modifier.selectableGroup(), header = stringResource(R.string.style)) {
            CoachingPreset.entries.forEach { preset ->
                ChoiceRow(
                    label = stringResource(preset.title),
                    detail = stringResource(preset.detail),
                    selected = state.preset == preset,
                    onClick = { onEvent(CoachingStyleEvent.PickPreset(preset)) },
                    modifier = Modifier.testTag("coaching-preset-${preset.name.lowercase()}"),
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
            KhepriTextField(
                value = state.ownWords,
                onValueChange = { onEvent(CoachingStyleEvent.StyleChanged(it)) },
                label = stringResource(R.string.or_describe_it_in_your_own_words),
                singleLine = false,
                minLines = 2,
                maxLines = 6,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.testTag("coaching-own-words"),
            )
            Text(
                stringResource(R.string.your_coach_follows_this_on_the_web_in),
                style = MaterialTheme.typography.bodySmall,
                color = KhepriTheme.colors.mutedForeground,
                modifier = Modifier.padding(horizontal = KhepriTheme.spacing.lg),
            )
        }
        GroupedSection(
            Modifier.selectableGroup(),
            header = stringResource(R.string.tone),
            footer = if (state.needsTone) stringResource(R.string.choose_a_tone_to_save) else null,
        ) {
            TONES.forEach { (tone, label) ->
                ChoiceRow(
                    label = stringResource(label),
                    selected = profile.coachingTone == tone,
                    onClick = { onEvent(CoachingStyleEvent.PickTone(tone)) },
                    modifier = Modifier.testTag("coaching-tone-${tone.name.lowercase()}"),
                )
            }
        }
    }
}

private val TONES =
    listOf(
        CoachingTone.Direct to R.string.direct,
        CoachingTone.Warm to R.string.warm,
        CoachingTone.Analytical to R.string.analytical,
        CoachingTone.ToughLove to R.string.tough_love,
    )

private val CoachingPreset.title: Int
    get() =
        when (this) {
            CoachingPreset.Direct -> R.string.direct
            CoachingPreset.Supportive -> R.string.supportive
            CoachingPreset.Socratic -> R.string.socratic
        }

/** iOS `displayDetail`: the preset's wording in the app's language, never the stored English. */
private val CoachingPreset.detail: Int
    get() =
        when (this) {
            CoachingPreset.Direct -> R.string.be_direct_skip_pep_talks_challenge_me
            CoachingPreset.Supportive -> R.string.be_warm_and_encouraging_celebrate
            CoachingPreset.Socratic -> R.string.ask_questions_help_me_think_it_through
        }

@Preview
@Composable
private fun CoachingStylePreview() {
    KhepriTheme {
        CoachingStyleContent(
            CoachingStyleUiState(Editable(previewProfile, previewProfile)),
            onEvent = {},
            onBack = {},
        )
    }
}
