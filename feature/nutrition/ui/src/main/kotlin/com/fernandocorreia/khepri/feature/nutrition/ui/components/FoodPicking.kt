package com.fernandocorreia.khepri.feature.nutrition.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.StepperRow
import com.fernandocorreia.khepri.core.ui.Waiting
import com.fernandocorreia.khepri.feature.nutrition.domain.model.Ingredient
import kotlin.math.roundToInt

/** The food picked: its grams, what [content] says they come to, and the button that takes them. */
@Composable
internal fun PickedFood(
    food: Ingredient,
    grams: Int,
    action: String,
    saving: Boolean,
    onGrams: (Int) -> Unit,
    onTake: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
        GroupedSection(header = food.name) {
            StepperRow(
                gramsText(grams.toDouble()),
                grams,
                PortionGrams.RANGE,
                onChange = onGrams,
                tag = "$tag-grams",
                step = PortionGrams.STEP,
                enabled = !saving,
            )
            content()
        }
        ProminentButton(action, onClick = onTake, loading = saving, modifier = Modifier.testTag("$tag-it"))
    }
}

/** The foods a search found, to pick one of; under [header] when something else is offered beside them. */
@Composable
internal fun FoodChoices(
    search: IngredientResults,
    enabled: Boolean,
    onPick: (Ingredient) -> Unit,
    modifier: Modifier = Modifier,
    header: String? = null,
) {
    val found = search.found
    when {
        found == null -> if (search.error == null) Waiting("foods-loading", modifier)
        found.isEmpty() -> NothingFound(modifier)
        else ->
            GroupedSection(modifier, header = header) {
                found.forEach { food ->
                    GroupedRow(Modifier.testTag("pick-${food.id}"), onClick = { onPick(food) }, enabled = enabled) {
                        LabeledValue(
                            food.name,
                            stringResource(R.string.x_kcal_100_g, food.per100g.calories.roundToInt()),
                        )
                    }
                }
            }
    }
}

/** The scroll of a list to pick a food from: what was picked opens over it, so it goes back to the top. */
@Composable
internal fun rememberPickingScroll(pickedId: String?): ScrollState {
    val keyboard = LocalSoftwareKeyboardController.current
    val scroll = rememberScrollState()
    LaunchedEffect(pickedId) {
        if (pickedId == null) return@LaunchedEffect
        keyboard?.hide()
        scroll.scrollTo(0)
    }
    return scroll
}
