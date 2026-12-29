package com.fernandocorreia.khepri.core.ui.capture

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.CaptureItem
import com.fernandocorreia.khepri.core.model.CaptureOutcome
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.IconLine
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SwitchRow

/**
 * iOS `CaptureComposer`: say what happened, check what was read, then log it. [prompt] is the example in the empty
 * field. Nothing is saved until Log, because the reading is the model's guess.
 */
@Composable
public fun CaptureComposer(
    prompt: String,
    state: CaptureUiState,
    onEvent: (CaptureEvent) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val focus = LocalFocusManager.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
        KhepriTextField(
            value = state.text,
            onValueChange = { onEvent(CaptureEvent.Text(it)) },
            label = prompt,
            singleLine = false,
            minLines = 2,
            maxLines = 5,
            enabled = enabled && state.step == null,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.testTag("capture-text"),
        )
        ProminentButton(
            stringResource(if (state.reading == null) R.string.review else R.string.read_again),
            onClick = {
                // The keyboard would cover what was read.
                focus.clearFocus()
                onEvent(CaptureEvent.Review)
            },
            loading = state.step == CaptureStep.Reading,
            enabled = enabled && state.canReview,
            modifier = Modifier.testTag("capture-review"),
        )
        if (state.reading != null) Reading(state, enabled, onEvent)
        state.result?.let { Result(it) }
        state.error?.let { ErrorLine(it, "capture-error") }
    }
}

@Composable
private fun Reading(state: CaptureUiState, enabled: Boolean, onEvent: (CaptureEvent) -> Unit) {
    val unparsed = state.reading?.unparsed.orEmpty()
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
        if (state.items.isNotEmpty()) {
            GroupedSection {
                state.items.forEachIndexed { row, item ->
                    ItemRow(
                        item,
                        chosen = row in state.chosen,
                        enabled = enabled && state.canChoose(row),
                        onChoose = { onEvent(CaptureEvent.Choose(row, it)) },
                        modifier = Modifier.testTag("capture-item-$row"),
                    )
                }
            }
        }
        if (unparsed.isNotEmpty()) {
            Quiet(stringResource(R.string.not_understood_x, unparsed.joinToString(", ")), "capture-unparsed")
        }
        if (state.items.any { it.problem == null }) {
            ProminentButton(
                stringResource(R.string.log_x_2, state.chosen.size),
                onClick = { onEvent(CaptureEvent.Log) },
                loading = state.step == CaptureStep.Logging,
                enabled = enabled && state.canLog,
                modifier = Modifier.testTag("capture-log"),
            )
        } else {
            Quiet(stringResource(R.string.nothing_in_that_could_be_logged), "capture-nothing")
        }
    }
}

/** One thing the model read, with a switch to keep or drop it, or why it cannot be saved. */
@Composable
private fun ItemRow(
    item: CaptureItem,
    chosen: Boolean,
    enabled: Boolean,
    onChoose: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val kind = kindLabel(item.kind)
    SwitchRow(
        item.source,
        chosen,
        onChoose,
        modifier,
        detail = item.problem?.let { "$kind\n$it" } ?: kind,
        enabled = enabled,
        note =
            if (item.uncertain && item.problem == null) {
                {
                    IconLine(
                        stringResource(R.string.not_sure_check_this),
                        R.drawable.ic_warning,
                        KhepriTheme.colors.warning,
                    )
                }
            } else {
                null
            },
    )
}

/** What kind of entry was read. */
@Composable
private fun kindLabel(kind: String): String =
    when (kind) {
        "water" -> stringResource(R.string.water)
        "sleep" -> stringResource(R.string.sleep)
        "habit" -> stringResource(R.string.habit)
        "weight" -> stringResource(R.string.weight)
        "check_in" -> stringResource(R.string.check_in_2)
        "food" -> stringResource(R.string.food)
        else -> kind.replace('_', ' ').replaceFirstChar(Char::titlecase)
    }

@Composable
private fun Result(outcome: CaptureOutcome) {
    val text =
        if (outcome.failed == 0) stringResource(R.string.logged_x, outcome.written)
        else stringResource(R.string.logged_x_x_could_not_be_saved, outcome.written, outcome.failed)
    IconLine(
        text,
        if (outcome.failed == 0) R.drawable.ic_check_circle else R.drawable.ic_warning,
        KhepriTheme.colors.mutedForeground,
        Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("capture-result"),
    )
}

@Composable
private fun Quiet(text: String, tag: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = KhepriTheme.colors.mutedForeground,
        modifier =
            Modifier.padding(horizontal = KhepriTheme.spacing.lg)
                .semantics { liveRegion = LiveRegionMode.Polite }
                .testTag(tag),
    )
}

@Preview
@Composable
private fun CaptureComposerPreview() {
    KhepriTheme {
        CaptureComposer(
            stringResource(R.string.drank_500_ml_and_slept_7_hours),
            CaptureUiState("Two eggs", result = CaptureOutcome(written = 1, failed = 1)),
            onEvent = {},
        )
    }
}
