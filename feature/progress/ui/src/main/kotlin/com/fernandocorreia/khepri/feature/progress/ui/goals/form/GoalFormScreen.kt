package com.fernandocorreia.khepri.feature.progress.ui.goals.form

import androidx.annotation.StringRes
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.ui.HoldSheet
import com.fernandocorreia.khepri.core.ui.FormSheet
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.MenuRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.progress.ui.goals.categoryName
import java.time.LocalDate

@Composable
fun GoalFormScreen(viewModel: GoalFormViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HoldSheet(state.saving)
    GoalFormContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun GoalFormContent(
    state: GoalFormUiState,
    onEvent: (GoalFormEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    FormSheet(
        stringResource(if (state.isNew) R.string.new_goal else R.string.edit_goal),
        state.save,
        onSave = { onEvent(GoalFormEvent.Save) },
        onCancel = { onEvent(GoalFormEvent.Cancel) },
        tag = "goal-form",
        modifier = modifier,
    ) {
        Words(
            state.title,
            R.string.what_do_you_want_to_achieve,
            null,
            { onEvent(GoalFormEvent.Title(it)) },
            "goal-title",
        )
        GroupedSection {
            MenuRow(
                stringResource(R.string.area),
                categoryName(state.category),
                state.categories.map { it to categoryName(it) },
                state.category,
                state.choosingArea,
                onOpen = { onEvent(GoalFormEvent.AreaMenu(open = true)) },
                onDismiss = { onEvent(GoalFormEvent.AreaMenu(open = false)) },
                onPick = { onEvent(GoalFormEvent.Area(it)) },
                tag = "goal-area",
            )
        }
        Words(
            state.motivation,
            R.string.why_it_matters,
            R.string.a_sentence_your_coach_can_remind_you_of,
            { onEvent(GoalFormEvent.Motivation(it)) },
            "goal-motivation",
        )
        Words(
            state.success,
            R.string.how_youll_know_its_done,
            R.string.e_g_finish_under_2_10,
            { onEvent(GoalFormEvent.Success(it)) },
            "goal-success",
        )
        DaySection(
            stringResource(R.string.deadline),
            state.deadline,
            { onEvent(GoalFormEvent.Deadline(it)) },
            "goal-deadline",
        )
    }
    DayDialog(state.deadline, { onEvent(GoalFormEvent.Deadline(it)) }, state.earliest)
}

/** A field that grows with what is written. */
@Composable
internal fun Words(
    text: String,
    @StringRes label: Int,
    @StringRes example: Int?,
    onChange: (String) -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    minLines: Int = 1,
) {
    KhepriTextField(
        value = text,
        onValueChange = onChange,
        label = stringResource(label),
        placeholder = example?.let { stringResource(it) },
        singleLine = false,
        minLines = minLines,
        maxLines = MAX_LINES,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = modifier.testTag(tag),
    )
}

private const val MAX_LINES = 8

@Preview
@Composable
private fun GoalFormPreview() {
    KhepriTheme { GoalFormContent(previewGoalForm, onEvent = {}) }
}

internal val previewGoalForm =
    GoalFormUiState(
        "Run a half marathon",
        "Prove I can keep a plan for three months.",
        category = "fitness",
        deadline = DayChoice(on = true, LocalDate.of(2026, 12, 6)),
        earliest = LocalDate.of(2026, 10, 14),
    )
