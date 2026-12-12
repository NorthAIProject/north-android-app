package com.fernandocorreia.khepri.feature.onboarding.ui.wizard.steps

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.onboarding.domain.model.CoachingStyle
import com.fernandocorreia.khepri.feature.onboarding.ui.R as OnboardingR
import com.fernandocorreia.khepri.feature.onboarding.ui.components.FieldError
import com.fernandocorreia.khepri.feature.onboarding.ui.components.detail
import com.fernandocorreia.khepri.feature.onboarding.ui.components.title
import com.fernandocorreia.khepri.feature.onboarding.ui.wizard.WizardChrome

private const val CUSTOM_MIN_LINES = 3
private const val CUSTOM_MAX_LINES = 6

/** iOS `CoachingStyleStep`: one of the server's presets, or the person's own words under Custom. */
@Composable
internal fun StyleStep(
    chosen: CoachingStyle?,
    customStyle: String,
    error: String?,
    canContinue: Boolean,
    onChoose: (CoachingStyle) -> Unit,
    onCustomStyle: (String) -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focus = LocalFocusManager.current
    val customField = remember { FocusRequester() }
    // Set by a tap on Custom only, as iOS does: a resumed draft or a step back does not open the keyboard.
    var focusCustom by remember { mutableStateOf(false) }
    WizardChrome(
        headline = stringResource(R.string.how_should_your_coach_talk_to_you),
        primary = stringResource(R.string.continue_text),
        primaryEnabled = canContinue,
        onPrimary = {
            // The keyboard goes first, or it follows onto the next step and covers its button.
            focus.clearFocus()
            onContinue()
        },
        modifier = modifier,
    ) {
        Column(
            Modifier.fillMaxWidth()
                .background(KhepriTheme.colors.surface, RoundedCornerShape(KhepriTheme.radii.medium))
                .selectableGroup()
        ) {
            CoachingStyle.entries.forEachIndexed { index, style ->
                if (index > 0)
                    HorizontalDivider(
                        Modifier.padding(start = KhepriTheme.spacing.lg),
                        color = KhepriTheme.colors.hairline,
                    )
                val selected = chosen == style
                Row(
                    modifier =
                        Modifier.fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(selected = selected, role = Role.RadioButton) {
                                onChoose(style)
                                focusCustom = style == CoachingStyle.Custom
                            }
                            .padding(horizontal = KhepriTheme.spacing.lg, vertical = KhepriTheme.spacing.md)
                            .testTag("style-${style.wire}"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
                        Text(stringResource(style.title), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            stringResource(style.detail),
                            style = MaterialTheme.typography.bodyMedium,
                            color = KhepriTheme.colors.mutedForeground,
                        )
                    }
                    if (selected) {
                        Icon(
                            painterResource(OnboardingR.drawable.ic_check),
                            contentDescription = null,
                            tint = KhepriTheme.colors.signal,
                        )
                    }
                }
            }
        }
        if (chosen == CoachingStyle.Custom) {
            val hint = stringResource(R.string.for_example_blunt_but_ask_before_you)
            OutlinedTextField(
                value = customStyle,
                onValueChange = onCustomStyle,
                placeholder = { Text(hint) },
                minLines = CUSTOM_MIN_LINES,
                maxLines = CUSTOM_MAX_LINES,
                isError = error != null,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = RoundedCornerShape(KhepriTheme.radii.control),
                modifier =
                    Modifier.fillMaxWidth()
                        .focusRequester(customField)
                        .semantics { contentDescription = hint }
                        .testTag("style-custom-text"),
            )
            LaunchedEffect(focusCustom) {
                if (focusCustom) {
                    customField.requestFocus()
                    focusCustom = false
                }
            }
        }
        FieldError(error)
    }
}
