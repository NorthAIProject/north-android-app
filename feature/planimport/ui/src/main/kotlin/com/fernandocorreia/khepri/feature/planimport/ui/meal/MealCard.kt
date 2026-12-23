package com.fernandocorreia.khepri.feature.planimport.ui.meal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealDraft
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealEdit

/** One meal: its name, whether it counts, and its foods, option by option. */
@Composable
internal fun MealCard(meal: MealDraft.Meal, actions: MealReviewActions) {
    SurfaceCard(contentPadding = KhepriTheme.spacing.lg) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            KhepriTextField(
                value = meal.name,
                onValueChange = { actions.onEdit(MealEdit.MealName(meal.id, it)) },
                label = stringResource(R.string.meal_name),
                modifier = Modifier.testTag("import-meal-name"),
            )
            OptionalSwitch(meal.isOptional) { actions.onEdit(MealEdit.MealOptional(meal.id, it)) }
            val alternatives = meal.alternatives.orEmpty()
            if (alternatives.isNotEmpty() && !meal.isOptional) {
                OptionTitle(stringResource(R.string.x_counted, optionTitle(meal.optionLabel, place = 1)))
            }
            Foods(meal.foods, actions)
            alternatives.forEachIndexed { index, option ->
                key(option.id) {
                    OptionTitle(optionTitle(option.label, place = index + 2))
                    Foods(option.foods, actions)
                }
            }
        }
    }
}

@Composable
private fun OptionalSwitch(on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = on, role = Role.Switch, onValueChange = onChange)
            .testTag("import-meal-optional"),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.optional_meal_not_counted),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = on, onCheckedChange = null)
    }
}

/** "Opção 1" as the file said it, or "Option 1" by its place, as saving names it. */
@Composable
private fun optionTitle(label: String?, place: Int): String =
    label?.trim()?.ifEmpty { null } ?: stringResource(R.string.option_x, place)

@Composable
private fun OptionTitle(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        color = KhepriTheme.colors.mutedForeground,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun Foods(foods: List<MealDraft.Food>, actions: MealReviewActions) {
    foods.forEachIndexed { index, food ->
        key(food.id) {
            if (index > 0) HorizontalDivider(color = KhepriTheme.colors.hairline)
            FoodRow(food, actions)
        }
    }
}
