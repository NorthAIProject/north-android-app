package com.fernandocorreia.khepri.feature.nutrition.ui.plan

import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealOption
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlanEdit
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanMeal
import com.fernandocorreia.khepri.feature.nutrition.domain.model.portion
import com.fernandocorreia.khepri.feature.nutrition.ui.components.ActionRow
import com.fernandocorreia.khepri.feature.nutrition.ui.components.LabeledValue
import com.fernandocorreia.khepri.feature.nutrition.ui.components.detail
import com.fernandocorreia.khepri.feature.nutrition.ui.components.gramsText
import com.fernandocorreia.khepri.feature.nutrition.ui.components.kcalText
import com.fernandocorreia.khepri.feature.nutrition.ui.components.title

/** A meal of a day: its first option, which the day counts unless the meal is optional, and the others under it. */
@Composable
internal fun MealCard(
    meal: PlanMeal,
    canAdd: Boolean,
    enabled: Boolean,
    onEvent: (MealPlanEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    GroupedSection(modifier) {
        MealHeader(meal, enabled, onEvent)
        Portions(meal.options.first(), enabled, onEvent)
        if (canAdd) {
            Additions(meal.id, enabled, onEvent) {
                AddButton(R.string.add_option, "add-option-${meal.id}", enabled) {
                    onEvent(MealPlanEvent.Ask(PlanQuestion.NewOption(meal.id)))
                }
            }
        }
        if (meal.alternatives.isNotEmpty()) {
            OtherOptions(meal.alternatives.size, open, "options-${meal.id}") { open = !open }
            if (open) {
                meal.alternatives.forEach { option ->
                    OptionHeader(option, enabled, onEvent)
                    Portions(option, enabled, onEvent)
                    if (canAdd) Additions(option.id, enabled, onEvent)
                }
            }
        }
    }
}

@Composable
private fun MealHeader(meal: PlanMeal, enabled: Boolean, onEvent: (MealPlanEvent) -> Unit) {
    val note =
        when {
            meal.optional -> stringResource(R.string.optional_meal_not_counted)
            meal.alternatives.isNotEmpty() -> stringResource(R.string.x_counted, meal.options.first().title())
            else -> null
        }
    ActionRow(
        meal.name,
        listOf(
            optionalAction(meal.optional, R.string.count_meal_2, "meal-optional") {
                onEvent(MealPlanEvent.Change(MealPlanEdit.MealOptional(meal.id, !meal.optional)))
            },
            removeAction(R.string.remove, "remove-meal") { onEvent(MealPlanEvent.RemoveMeal(meal)) },
        ),
        tag = "plan-meal-${meal.id}",
        enabled = enabled,
    ) {
        LabeledValue(
            meal.name,
            kcalText(meal.options.first().calories),
            detail = note,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
private fun OptionHeader(option: MealOption, enabled: Boolean, onEvent: (MealPlanEvent) -> Unit) {
    ActionRow(
        option.title(),
        listOf(
            removeAction(R.string.remove_option, "remove-option") {
                onEvent(MealPlanEvent.Change(MealPlanEdit.RemoveMeal(option.id)))
            }
        ),
        tag = "plan-option-${option.id}",
        enabled = enabled,
    ) {
        LabeledValue(option.title(), kcalText(option.calories), style = MaterialTheme.typography.titleSmall)
    }
}

/** What each food of an option weighs, and what an imported plan said for it. */
@Composable
private fun Portions(option: MealOption, enabled: Boolean, onEvent: (MealPlanEvent) -> Unit) {
    option.portions.forEach { portion ->
        key(portion.id) {
            ActionRow(
                portion.name,
                listOf(
                    optionalAction(portion.optional, R.string.count_it_2, "portion-optional") {
                        onEvent(MealPlanEvent.Change(MealPlanEdit.PortionOptional(portion.id, !portion.optional)))
                    },
                    removeAction(R.string.remove, "remove-portion") {
                        onEvent(MealPlanEvent.Change(MealPlanEdit.RemovePortion(portion.id)))
                    },
                ),
                tag = "portion-${portion.id}",
                enabled = enabled,
            ) {
                LabeledValue(
                    stringResource(R.string.x_x_2, portion.name, gramsText(portion.grams)),
                    kcalText(portion.calories),
                    style = MaterialTheme.typography.bodyMedium,
                ) {
                    portion.source?.let { Note(it) }
                    if (portion.estimated) {
                        val spoken = stringResource(R.string.estimated_weight)
                        Note(
                            stringResource(R.string.estimated),
                            Modifier.clearAndSetSemantics { contentDescription = spoken },
                        )
                    }
                    if (portion.optional) Note(stringResource(R.string.optional_not_counted))
                }
            }
        }
    }
}

@Composable
private fun Note(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = KhepriTheme.colors.mutedForeground,
        modifier = modifier,
    )
}

/** The ways to add to one option of a meal; [more] for what only the meal's first takes. */
@Composable
private fun Additions(
    mealId: String,
    enabled: Boolean,
    onEvent: (MealPlanEvent) -> Unit,
    more: @Composable () -> Unit = {},
) {
    FlowRow(
        Modifier.fillMaxWidth()
            .background(KhepriTheme.colors.surface)
            .padding(horizontal = KhepriTheme.spacing.xs, vertical = KhepriTheme.spacing.xs)
    ) {
        AddButton(R.string.add_ingredient, "add-ingredient-$mealId", enabled) {
            onEvent(MealPlanEvent.AddIngredient(mealId))
        }
        AddButton(R.string.say_ingredients, "say-ingredients-$mealId", enabled) {
            onEvent(MealPlanEvent.SayIngredients(mealId))
        }
        more()
    }
}

@Composable
private fun AddButton(@StringRes label: Int, tag: String, enabled: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp).testTag(tag)) {
        Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(18.dp))
        Text(stringResource(label), modifier = Modifier.padding(start = KhepriTheme.spacing.sm))
    }
}

/** Opens and closes what can be eaten instead of the first option. */
@Composable
private fun OtherOptions(count: Int, open: Boolean, tag: String, onToggle: () -> Unit) {
    val turn by animateFloatAsState(if (open) HALF_TURN else 0f)
    val hint = stringResource(R.string.eaten_instead_of_the_first_option_not)
    GroupedRow(
        Modifier.testTag(tag).semantics {
            if (open) collapse { onToggle().let { true } } else expand { onToggle().let { true } }
        },
        onClick = onToggle,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                if (count == 1) stringResource(R.string.text_1_other_option)
                else stringResource(R.string.x_other_options, count),
                style = MaterialTheme.typography.bodyLarge,
            )
            if (open) Note(hint)
        }
        Icon(
            painterResource(R.drawable.ic_expand_more),
            contentDescription = null,
            tint = KhepriTheme.colors.mutedForeground,
            modifier = Modifier.rotate(turn),
        )
    }
}

private const val HALF_TURN = 180f

@Preview
@Composable
private fun MealCardPreview() {
    KhepriTheme { MealCard(previewPlan.days.first().meals.first(), canAdd = true, enabled = true, onEvent = {}) }
}
