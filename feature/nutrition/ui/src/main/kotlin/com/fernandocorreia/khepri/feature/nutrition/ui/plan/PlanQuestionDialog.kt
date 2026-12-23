package com.fernandocorreia.khepri.feature.nutrition.ui.plan

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.DialogAnswer
import com.fernandocorreia.khepri.core.ui.QuestionDialog
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.carbTypeName
import com.fernandocorreia.khepri.core.ui.weekdayName
import com.fernandocorreia.khepri.feature.nutrition.domain.model.CarbTypes
import kotlinx.coroutines.cancel

@Composable
internal fun PlanQuestionDialog(question: PlanQuestion, onEvent: (MealPlanEvent) -> Unit) {
    when (question) {
        is PlanQuestion.NewMeal ->
            WordsDialog(question, R.string.new_meal, R.string.e_g_breakfast, null, question.text.isNotBlank(), onEvent)
        is PlanQuestion.NewOption ->
            WordsDialog(
                question,
                R.string.new_option,
                R.string.label_optional_e_g_peixe,
                stringResource(R.string.another_choice_for_this_meal_eaten),
                canAdd = true,
                onEvent,
            )
        is PlanQuestion.RemoveDay -> {
            val meals = question.day.meals.size
            RemoveDialog(
                weekdayName(question.day.weekday, appLocale()),
                if (meals == 1) stringResource(R.string.its_meal_goes_with_it)
                else stringResource(R.string.its_x_meals_go_with_it, meals),
                stringResource(R.string.remove_day),
                onEvent,
            )
        }
        is PlanQuestion.RemoveMeal -> {
            val others = question.meal.alternatives.size
            RemoveDialog(
                question.meal.name,
                if (others == 1) stringResource(R.string.its_other_option_goes_with_it)
                else stringResource(R.string.its_x_other_options_go_with_it, others),
                stringResource(R.string.remove_meal_all_options),
                onEvent,
            )
        }
        is PlanQuestion.SwitchToEasy -> SwitchToEasyDialog(question.carbType, onEvent)
    }
}

@Composable
private fun RemoveDialog(name: String, text: String, answer: String, onEvent: (MealPlanEvent) -> Unit) {
    QuestionDialog(
        title = stringResource(R.string.remove_x, name),
        text = text,
        onDismiss = { onEvent(MealPlanEvent.Dismiss) },
        confirm = {
            DialogAnswer(answer, "plan-question-yes", { onEvent(MealPlanEvent.Agree) }, destructive = true)
        },
        dismiss = { CancelAnswer(onEvent) },
    )
}

@Composable
private fun CancelAnswer(onEvent: (MealPlanEvent) -> Unit) {
    DialogAnswer(stringResource(R.string.cancel), "plan-question-cancel", { onEvent(MealPlanEvent.Dismiss) })
}

/** Asks for a name, with the keyboard up. */
@Composable
private fun WordsDialog(
    question: PlanQuestion.Words,
    @StringRes title: Int,
    @StringRes label: Int,
    text: String?,
    canAdd: Boolean,
    onEvent: (MealPlanEvent) -> Unit,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    PlanDialog(
        title = stringResource(title),
        onDismiss = { onEvent(MealPlanEvent.Dismiss) },
        confirm = {
            TextButton(
                onClick = { onEvent(MealPlanEvent.Agree) },
                enabled = canAdd,
                modifier = Modifier.testTag("plan-question-yes"),
            ) {
                Text(stringResource(R.string.add))
            }
        },
        dismiss = { CancelAnswer(onEvent) },
    ) {
        if (text != null) Text(text)
        KhepriTextField(
            value = question.text,
            onValueChange = { onEvent(MealPlanEvent.Type(it)) },
            label = stringResource(label),
            keyboardOptions =
                KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (canAdd) onEvent(MealPlanEvent.Agree) }),
            modifier = Modifier.focusRequester(focus).testTag("plan-question-text"),
        )
    }
}

/** Every day goes back to the plan's target, so it says so, and asks which carbs that is. */
@Composable
private fun SwitchToEasyDialog(carbType: String, onEvent: (MealPlanEvent) -> Unit) {
    PlanDialog(
        title = stringResource(R.string.switch_to_easy),
        onDismiss = { onEvent(MealPlanEvent.Dismiss) },
        confirm = { CancelAnswer(onEvent) },
    ) {
        Text(stringResource(R.string.every_day_goes_back_to_the_plans_default))
        Column {
            CarbTypes.PRESETS.forEach { preset ->
                val name = carbTypeName(preset)
                DialogAnswer(
                    if (preset == carbType) stringResource(R.string.keep_x, name) else name,
                    "switch-to-$preset",
                    { onEvent(MealPlanEvent.SwitchToEasy(preset)) },
                    Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** A question that takes more than yes or no. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun PlanDialog(
    title: String,
    onDismiss: () -> Unit,
    confirm: @Composable () -> Unit,
    dismiss: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = confirm,
        dismissButton = dismiss,
        // A dialog is its own window: the activity's resource-id switch does not reach it.
        modifier = Modifier.semantics { testTagsAsResourceId = true },
        title = { Text(title) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md),
                content = content,
            )
        },
        containerColor = KhepriTheme.colors.surface,
        titleContentColor = KhepriTheme.colors.foreground,
        textContentColor = KhepriTheme.colors.mutedForeground,
    )
}
