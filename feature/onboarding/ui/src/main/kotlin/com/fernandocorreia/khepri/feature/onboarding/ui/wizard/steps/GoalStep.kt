package com.fernandocorreia.khepri.feature.onboarding.ui.wizard.steps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.onboarding.domain.model.FocusArea
import com.fernandocorreia.khepri.feature.onboarding.ui.components.FieldError
import com.fernandocorreia.khepri.feature.onboarding.ui.components.example
import com.fernandocorreia.khepri.feature.onboarding.ui.wizard.WizardChrome

private const val GOAL_MAX_LINES = 3

/** iOS `FirstGoalStep`: one goal, typed or taken from the ideas for the chosen areas. Leaving it sends the answers. */
@Composable
internal fun GoalStep(
    goal: String,
    areas: List<FocusArea>,
    fieldError: String?,
    submitError: String?,
    canContinue: Boolean,
    working: Boolean,
    autoFocus: Boolean,
    onGoal: (String) -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focus = LocalFocusManager.current
    val field = remember { FocusRequester() }
    val submit = {
        // The keyboard goes first, or it follows onto the next step and covers its button.
        focus.clearFocus()
        onContinue()
    }
    WizardChrome(
        headline = stringResource(R.string.name_one_goal_to_start_with),
        subhead = stringResource(R.string.your_coach_opens_your_first_conversation),
        primary = stringResource(R.string.continue_text),
        primaryEnabled = canContinue,
        working = working,
        onPrimary = submit,
        modifier = modifier,
    ) {
        OutlinedTextField(
            value = goal,
            onValueChange = onGoal,
            // A label rather than iOS's placeholder: it stays as the field's name once text is typed.
            label = { Text(stringResource(R.string.a_goal_you_are_working_toward)) },
            maxLines = GOAL_MAX_LINES,
            // Red for a refused goal only; a failed send is not the field's fault.
            isError = fieldError != null,
            keyboardOptions =
                KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (canContinue) submit() else focus.clearFocus() }),
            shape = RoundedCornerShape(KhepriTheme.radii.control),
            modifier = Modifier.fillMaxWidth().focusRequester(field).testTag("goal-text"),
        )
        FieldError(fieldError ?: submitError)
        Column(
            Modifier.padding(top = KhepriTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            Eyebrow(stringResource(R.string.ideas))
            (areas.ifEmpty { FocusArea.entries }).forEach { area ->
                val idea = stringResource(area.example)
                TextButton(
                    onClick = { onGoal(idea) },
                    // Lined up with the eyebrow, as iOS's plain buttons are; the row keeps its 48 dp height.
                    contentPadding = PaddingValues(vertical = KhepriTheme.spacing.sm),
                    modifier = Modifier.testTag("goal-idea-${area.wire}"),
                ) {
                    Text(idea, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
    // As iOS: the keyboard opens for an empty goal only, so a resumed one shows its ideas first.
    LaunchedEffect(Unit) { if (goal.isEmpty() && autoFocus) field.requestFocus() }
}
