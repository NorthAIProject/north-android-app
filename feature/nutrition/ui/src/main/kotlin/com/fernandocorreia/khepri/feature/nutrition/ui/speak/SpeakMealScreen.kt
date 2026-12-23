package com.fernandocorreia.khepri.feature.nutrition.ui.speak

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.ui.HoldSheet
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.MenuRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SheetHeader
import com.fernandocorreia.khepri.core.ui.StepperRow
import com.fernandocorreia.khepri.core.ui.SwitchRow
import com.fernandocorreia.khepri.feature.nutrition.domain.model.ReadFood
import com.fernandocorreia.khepri.feature.nutrition.domain.model.ReadMeal
import com.fernandocorreia.khepri.feature.nutrition.ui.components.ErrorLine
import com.fernandocorreia.khepri.feature.nutrition.ui.components.detail
import com.fernandocorreia.khepri.feature.nutrition.ui.components.gramsText
import com.fernandocorreia.khepri.feature.nutrition.ui.components.words
import com.fernandocorreia.khepri.feature.nutrition.ui.plan.OverageQuestion
import kotlin.math.roundToInt

@Composable
fun SpeakMealScreen(viewModel: SpeakMealViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val focus = LocalFocusManager.current
    HoldSheet(state.busy)
    LaunchedEffect(state.reading) { if (state.reading) focus.clearFocus() }
    SpeakMealContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun SpeakMealContent(
    state: SpeakMealUiState,
    onEvent: (SpeakMealEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().imePadding().testTag("speak-meal-sheet")) {
        SheetHeader(
            stringResource(R.string.say_a_meal),
            onCancel = { onEvent(SpeakMealEvent.Cancel) },
            canCancel = !state.busy,
            confirm = {
                TextButton(
                    onClick = { onEvent(SpeakMealEvent.Add) },
                    enabled = state.canAdd,
                    modifier = Modifier.testTag("speak-meal-add"),
                ) {
                    val count = state.kept.size
                    Text(
                        if (count == 0) stringResource(R.string.add) else stringResource(R.string.add_x, "$count"),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            },
        )
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(KhepriTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
        ) {
            Sentence(state, onEvent)
            (state.error ?: state.edit.error)?.let { ErrorLine(it, "speak-meal-error") }
            state.foods?.let { foods ->
                if (foods.isEmpty() && state.error == null) {
                    Quiet(stringResource(R.string.no_food_found_in_that_name_each_food_and), "speak-meal-nothing")
                }
                foods.forEachIndexed { index, food ->
                    Food(food, index, enabled = !state.busy, open = state.choosing == index, onEvent)
                }
            }
            if (state.unparsed.isNotEmpty()) {
                GroupedSection(header = stringResource(R.string.not_added)) {
                    state.unparsed.forEach { words ->
                        GroupedRow {
                            Text(
                                stringResource(R.string.x_3, words),
                                style = MaterialTheme.typography.bodyMedium,
                                color = KhepriTheme.colors.mutedForeground,
                            )
                        }
                    }
                }
            }
        }
    }
    OverageQuestion(
        state.edit,
        onSaveAnyway = { onEvent(SpeakMealEvent.SaveAnyway) },
        onLeaveOut = { onEvent(SpeakMealEvent.LeaveOut) },
    )
}

@Composable
private fun Sentence(state: SpeakMealUiState, onEvent: (SpeakMealEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
        KhepriTextField(
            value = state.text,
            onValueChange = { onEvent(SpeakMealEvent.Text(it)) },
            label = stringResource(R.string.text_200_g_chicken_breast_100_g_rice_and_two),
            singleLine = false,
            minLines = 2,
            maxLines = 5,
            enabled = !state.busy,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.testTag("speak-meal-text"),
        )
        ProminentButton(
            stringResource(R.string.find_ingredients),
            onClick = { onEvent(SpeakMealEvent.Find) },
            loading = state.reading,
            enabled = state.canFind,
            modifier = Modifier.testTag("speak-meal-find"),
        )
        Quiet(stringResource(R.string.say_each_food_and_how_much_you_check), "speak-meal-hint")
    }
}

@Composable
private fun Food(food: SpokenFood, index: Int, enabled: Boolean, open: Boolean, onEvent: (SpeakMealEvent) -> Unit) {
    val heard = food.heard
    if (heard.candidates.isEmpty()) {
        GroupedSection(Modifier.testTag("spoken-$index")) {
            GroupedRow {
                Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
                    Text(
                        stringResource(R.string.x_g_x, food.grams.roundToInt(), heard.query),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    heard.problem?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = KhepriTheme.colors.destructive)
                    }
                }
            }
        }
        return
    }
    GroupedSection(Modifier.testTag("spoken-$index")) {
        SwitchRow(
            stringResource(R.string.x_3, heard.source),
            checked = food.included,
            onCheckedChange = { onEvent(SpeakMealEvent.Include(index, it)) },
            detail = if (heard.uncertain) stringResource(R.string.amount_estimated) else null,
            enabled = enabled && food.ingredientId != null,
            modifier = Modifier.testTag("spoken-include-$index"),
        )
        MenuRow(
            stringResource(R.string.ingredient),
            value =
                heard.candidates.firstOrNull { it.id == food.ingredientId }?.name
                    ?: stringResource(R.string.choose_which_x, heard.query),
            options = heard.candidates.map { it.id to it.name },
            chosen = food.ingredientId,
            open = open,
            onOpen = { onEvent(SpeakMealEvent.OpenChoices(index)) },
            onDismiss = { onEvent(SpeakMealEvent.CloseChoices) },
            onPick = { onEvent(SpeakMealEvent.Choose(index, it)) },
            tag = "spoken-ingredient-$index",
        )
        StepperRow(
            gramsText(food.grams),
            food.grams.roundToInt(),
            SpokenFood.GRAMS,
            onChange = { onEvent(SpeakMealEvent.Grams(index, it)) },
            tag = "spoken-grams-$index",
            step = SpokenFood.STEP,
            enabled = enabled,
        )
    }
}

@Composable
private fun Quiet(text: String, tag: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = KhepriTheme.colors.mutedForeground,
        modifier = Modifier.padding(horizontal = KhepriTheme.spacing.lg).testTag(tag),
    )
}

@Preview
@Composable
private fun SpeakMealPreview() {
    KhepriTheme { SpeakMealContent(previewSpokenMeal, onEvent = {}) }
}

internal val previewReadMeal =
    ReadMeal(
        listOf(
            ReadFood(
                "200 g chicken breast",
                "chicken breast",
                grams = 200.0,
                candidates = listOf(ReadFood.Candidate("chicken", "Chicken breast, raw")),
                ingredientId = "chicken",
            ),
            ReadFood(
                "a cup of rice",
                "rice",
                grams = 157.5,
                candidates =
                    listOf(
                        ReadFood.Candidate("white-rice", "White rice, cooked"),
                        ReadFood.Candidate("brown-rice", "Brown rice, cooked"),
                    ),
                uncertain = true,
            ),
            ReadFood(
                "50 g dragon stew",
                "dragon stew",
                grams = 50.0,
                candidates = emptyList(),
                problem = "Nothing in the catalog matches this.",
            ),
        ),
        unparsed = listOf("and a good chat"),
    )

internal val previewSpokenMeal =
    SpeakMealUiState(
        text = "200 g chicken breast, a cup of rice, 50 g dragon stew and a good chat",
        foods = previewReadMeal.foods.map(::SpokenFood),
        unparsed = previewReadMeal.unparsed,
    )
