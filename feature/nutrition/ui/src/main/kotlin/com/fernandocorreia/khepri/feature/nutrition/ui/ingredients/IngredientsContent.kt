package com.fernandocorreia.khepri.feature.nutrition.ui.ingredients

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SearchField
import com.fernandocorreia.khepri.feature.nutrition.domain.model.Ingredient
import com.fernandocorreia.khepri.feature.nutrition.ui.components.ActionRow
import com.fernandocorreia.khepri.feature.nutrition.ui.components.ErrorLine
import com.fernandocorreia.khepri.feature.nutrition.ui.components.IngredientResults
import com.fernandocorreia.khepri.feature.nutrition.ui.components.NothingFound
import com.fernandocorreia.khepri.feature.nutrition.ui.components.RowAction
import com.fernandocorreia.khepri.feature.nutrition.ui.components.Waiting
import com.fernandocorreia.khepri.feature.nutrition.ui.log.previewFoods
import kotlin.math.roundToInt

@Composable
fun IngredientsPart(viewModel: IngredientsViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    IngredientsContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun IngredientsContent(
    state: IngredientsUiState,
    onEvent: (IngredientsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val found = state.search.found
    Column(modifier.fillMaxSize().imePadding()) {
        SearchField(
            state.search.query,
            stringResource(R.string.search_ingredients),
            { onEvent(IngredientsEvent.Search(it)) },
            "ingredient-search",
        )
        Column(
            Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(KhepriTheme.spacing.lg)
                .testTag("ingredients"),
            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
        ) {
            state.error?.let { ErrorLine(it, "ingredients-delete-error") }
            state.search.error?.let {
                ErrorLine(it, "ingredients-error", onRetry = { onEvent(IngredientsEvent.Retry) })
            }
            when {
                found == null -> if (state.search.error == null) Waiting()
                found.isEmpty() -> NothingFound()
                else ->
                    GroupedSection {
                        found.forEach { food ->
                            key(food.id) {
                                IngredientRow(food, food.id !in state.deleting) {
                                    onEvent(IngredientsEvent.Delete(food.id))
                                }
                            }
                        }
                    }
            }
        }
    }
}

@Composable
private fun IngredientRow(food: Ingredient, enabled: Boolean, onDelete: () -> Unit) {
    val delete =
        RowAction(
            stringResource(R.string.delete),
            R.drawable.ic_delete,
            "delete-ingredient",
            destructive = true,
            onPick = onDelete,
        )
    val macros = food.per100g
    val spoken =
        stringResource(
            R.string.ingredient_macros_spoken,
            macros.calories.roundToInt(),
            macros.proteinG.roundToInt(),
            macros.fatG.roundToInt(),
            macros.carbG.roundToInt(),
        )
    ActionRow(food.name, if (food.own) listOf(delete) else emptyList(), "ingredient-${food.id}", enabled = enabled) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
                Text(food.name, style = MaterialTheme.typography.bodyLarge)
                if (food.own) {
                    Eyebrow(
                        stringResource(R.string.yours_2),
                        Modifier.align(Alignment.CenterVertically),
                        KhepriTheme.colors.signal,
                    )
                }
            }
            Text(
                stringResource(
                    R.string.x_kcal_p_x_f_x_c_x_per_100_g,
                    macros.calories.roundToInt(),
                    macros.proteinG.roundToInt(),
                    macros.fatG.roundToInt(),
                    macros.carbG.roundToInt(),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = KhepriTheme.colors.mutedForeground,
                modifier = Modifier.semantics { contentDescription = spoken },
            )
        }
    }
}

@Preview
@Composable
private fun IngredientsPreview() {
    KhepriTheme { IngredientsContent(IngredientsUiState(IngredientResults(found = previewFoods)), onEvent = {}) }
}
