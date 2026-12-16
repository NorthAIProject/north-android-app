package com.fernandocorreia.khepri.feature.coach.ui.decisions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.ShrinkingText
import com.fernandocorreia.khepri.core.ui.description
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionDraft
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionHeld

/**
 * iOS `DecisionForm`'s fields: the decision, the options, why, how it turned out and, for one already made, whether it
 * held. The server's reason shows under the field it names, or below them all.
 */
@Composable
internal fun DecisionFields(
    form: DecisionForm,
    asksHeld: Boolean,
    onChange: (DecisionDraft) -> Unit,
    modifier: Modifier = Modifier,
) {
    val draft = form.draft
    val fields = (form.error as? AppError.FieldValidation)?.fields.orEmpty()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        KhepriTextField(
            value = draft.title,
            onValueChange = { onChange(draft.copy(title = it)) },
            label = stringResource(R.string.what_are_you_deciding),
            modifier = Modifier.testTag("decision-title"),
            error = fields["title"],
            singleLine = false,
            enabled = !form.saving,
        )
        Header(R.string.the_options)
        KhepriTextField(
            value = draft.options,
            onValueChange = { onChange(draft.copy(options = it)) },
            label = stringResource(R.string.what_youre_choosing_between),
            modifier = Modifier.testTag("decision-options"),
            error = fields["options"],
            singleLine = false,
            enabled = !form.saving,
        )
        Header(R.string.why)
        KhepriTextField(
            value = draft.rationale,
            onValueChange = { onChange(draft.copy(rationale = it)) },
            label = stringResource(R.string.what_tipped_it),
            modifier = Modifier.testTag("decision-rationale"),
            error = fields["rationale"],
            singleLine = false,
            enabled = !form.saving,
        )
        Header(R.string.how_it_turned_out)
        KhepriTextField(
            value = draft.outcome,
            onValueChange = { onChange(draft.copy(outcome = it)) },
            label = stringResource(R.string.come_back_and_fill_this_in),
            modifier = Modifier.testTag("decision-outcome"),
            error = fields["outcome"],
            singleLine = false,
            enabled = !form.saving,
        )
        if (asksHeld) {
            Header(R.string.did_it_hold)
            HeldPicker(draft.held, enabled = !form.saving, onPick = { onChange(draft.copy(held = it)) })
        }
        form.error
            ?.takeIf { it != AppError.SignedOut }
            ?.let { error ->
                // What no field above shows: the whole error, or the messages for fields this form has none for.
                val unshown = fields.filterKeys { it !in SHOWN }.values
                val said = if (fields.isEmpty()) error.description() else unshown.joinToString("\n").ifEmpty { null }
                said?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = KhepriTheme.colors.destructive,
                        modifier =
                            Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("decision-problem"),
                    )
                }
            }
    }
}

@Composable
private fun Header(text: Int) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.titleSmall,
        color = KhepriTheme.colors.mutedForeground,
        modifier = Modifier.padding(top = 4.dp).semantics { heading() },
    )
}

/** Not yet, Yes, Partly, No: iOS's segmented picker. */
@Composable
private fun HeldPicker(held: DecisionHeld?, enabled: Boolean, onPick: (DecisionHeld?) -> Unit) {
    val choices = listOf(null to R.string.not_yet) + DecisionHeld.entries.map { it to it.label() }
    val colors = KhepriTheme.colors
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        choices.forEachIndexed { index, (value, label) ->
            SegmentedButton(
                selected = value == held,
                onClick = { onPick(value) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = choices.size),
                enabled = enabled,
                modifier =
                    Modifier.heightIn(min = 48.dp).testTag("decision-held-" + (value?.name?.lowercase() ?: "not-yet")),
                colors =
                    SegmentedButtonDefaults.colors(
                        activeContainerColor = colors.signal,
                        activeContentColor = colors.primaryForeground,
                        activeBorderColor = colors.signal,
                        inactiveContainerColor = colors.card,
                        inactiveContentColor = colors.cardForeground,
                        inactiveBorderColor = colors.border,
                    ),
                icon = {},
            ) {
                ShrinkingText(stringResource(label), style = MaterialTheme.typography.labelLarge, fontWeight = null)
            }
        }
    }
}

private val SHOWN = setOf("title", "options", "rationale", "outcome")

private fun DecisionHeld.label(): Int =
    when (this) {
        DecisionHeld.Yes -> R.string.yes
        DecisionHeld.Partly -> R.string.partly
        DecisionHeld.No -> R.string.no
    }
