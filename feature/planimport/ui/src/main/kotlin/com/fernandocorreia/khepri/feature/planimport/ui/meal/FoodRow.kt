package com.fernandocorreia.khepri.feature.planimport.ui.meal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.feature.planimport.domain.model.IngredientChoice
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealDraft
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealEdit
import com.fernandocorreia.khepri.feature.planimport.domain.model.choice
import com.fernandocorreia.khepri.feature.planimport.ui.components.Choice
import com.fernandocorreia.khepri.feature.planimport.ui.components.ChoiceField
import com.fernandocorreia.khepri.feature.planimport.ui.components.ChosenText
import com.fernandocorreia.khepri.feature.planimport.ui.components.Detail
import com.fernandocorreia.khepri.feature.planimport.ui.components.Flags
import com.fernandocorreia.khepri.feature.planimport.ui.components.IconLine
import com.fernandocorreia.khepri.feature.planimport.ui.components.NumberField
import com.fernandocorreia.khepri.feature.planimport.ui.components.RemoveButton
import com.fernandocorreia.khepri.feature.planimport.ui.components.numberText

/** One imported food: what the file said, the ingredient it maps to, and its weight. */
@Composable
internal fun FoodRow(food: MealDraft.Food, actions: MealReviewActions) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(food.food, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            RemoveButton(food.food, { actions.onEdit(MealEdit.RemoveFood(food.id)) }, "import-remove-food")
        }
        food.sourceText
            ?.takeIf { it.isNotEmpty() && it != food.food }
            ?.let { line -> Spoken("\u201C$line\u201D", stringResource(R.string.your_plan_said_x, line)) }
        Detail(food.source())
        IngredientField(food, actions.onEdit)
        NumberField(
            value = food.grams,
            onChange = { actions.onEdit(MealEdit.Grams(food.id, it)) },
            onLeave = actions.onNumberLeft,
            label = stringResource(R.string.grams),
            modifier = Modifier.testTag("import-grams"),
        )
        if (food.estimated == true) {
            Spoken(stringResource(R.string.estimated), stringResource(R.string.estimated_weight))
        }
        if (food.optional == true) Detail(stringResource(R.string.optional_not_counted))
        food.macros?.let { Detail(it.summary()) }
        Flags(food.flags)
        food.checks?.forEach { IconLine(it, R.drawable.ic_error, KhepriTheme.colors.destructive) }
    }
}

/** Small print TalkBack reads in its own words. */
@Composable
private fun Spoken(text: String, spoken: String) {
    Detail(text, Modifier.semantics { contentDescription = spoken })
}

@Composable
private fun IngredientField(food: MealDraft.Food, onEdit: (MealEdit) -> Unit) {
    val candidates = food.candidates.orEmpty()
    val matched =
        food.ingredientId
            ?.takeIf { id -> candidates.none { it.id == id } }
            ?.let { MealDraft.Candidate(it, food.matchedName) }
    val mine = stringResource(R.string.my_own_food_files_macros)
    val choices =
        (candidates + listOfNotNull(matched)).mapIndexed { index, one ->
            Choice<IngredientChoice>(IngredientChoice.Catalog(one.id), one.name, "$index")
        } + listOfNotNull(Choice<IngredientChoice>(IngredientChoice.Mine, mine, "mine").takeIf { food.hasStatedMacros })
    val shown = choices.firstOrNull { it.value == food.choice }?.label
    ChoiceField(
        shown = ChosenText(stringResource(R.string.ingredient), shown ?: stringResource(R.string.choose)),
        choices = choices,
        onChoose = { onEdit(MealEdit.Ingredient(food.id, it)) },
        tag = "import-ingredient",
    )
}

/** "150 g · file says 46 P · 0 C · 5 F", or that it came from the file when it states neither. */
@Composable
private fun MealDraft.Food.source(): String {
    val amount = quantity?.let { "${numberText(it, appLocale())} $unit".trim() }
    val protein = statedProteinG
    val carbs = statedCarbG
    val fat = statedFatG
    val stated =
        if (protein != null && carbs != null && fat != null) {
            stringResource(R.string.file_says_x_p_x_c_x_f, protein.toInt(), carbs.toInt(), fat.toInt())
        } else {
            null
        }
    return listOfNotNull(amount, stated).joinToString(" · ").ifEmpty { stringResource(R.string.from_your_file) }
}
