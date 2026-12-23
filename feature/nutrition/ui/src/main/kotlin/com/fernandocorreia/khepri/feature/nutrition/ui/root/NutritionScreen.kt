package com.fernandocorreia.khepri.feature.nutrition.ui.root

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.AppTab.Today
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionTopBar
import com.fernandocorreia.khepri.core.ui.Segment
import com.fernandocorreia.khepri.core.ui.Segments
import com.fernandocorreia.khepri.feature.nutrition.ui.ingredients.IngredientsPart
import com.fernandocorreia.khepri.feature.nutrition.ui.plans.MealPlansPart
import com.fernandocorreia.khepri.feature.nutrition.ui.today.FoodLogContent
import com.fernandocorreia.khepri.feature.nutrition.ui.today.FoodLogPart
import com.fernandocorreia.khepri.feature.nutrition.ui.today.FoodLogUiState
import com.fernandocorreia.khepri.feature.nutrition.ui.today.previewLog

/** iOS `NutritionScreen`: what was eaten today, the meal plans and the ingredients, one at a time. */
@Composable
fun NutritionScreen(viewModel: NutritionViewModel, modifier: Modifier = Modifier) {
    val part by viewModel.part.collectAsStateWithLifecycle()
    NutritionFrame(part, viewModel::onEvent, modifier) {
        when (part) {
            NutritionPart.Today -> FoodLogPart(hiltViewModel())
            NutritionPart.Plans -> MealPlansPart(hiltViewModel())
            NutritionPart.Ingredients -> IngredientsPart(hiltViewModel())
        }
    }
}

@Composable
internal fun NutritionFrame(
    part: NutritionPart,
    onEvent: (NutritionEvent) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Scaffold(
        modifier = modifier.testTag("nutrition-root"),
        containerColor = KhepriTheme.colors.background,
        contentColor = KhepriTheme.colors.foreground,
        topBar = {
            SectionTopBar(
                stringResource(R.string.nutrition),
                onBack = { onEvent(NutritionEvent.Back) },
                actions = { if (part == NutritionPart.Ingredients) AddIngredient(onEvent) },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize()) {
            Segments(
                listOf(
                    Segment(NutritionPart.Today, stringResource(R.string.today), "nutrition-today"),
                    Segment(NutritionPart.Plans, stringResource(R.string.plans), "nutrition-plans"),
                    Segment(NutritionPart.Ingredients, stringResource(R.string.ingredients), "nutrition-ingredients"),
                ),
                part,
                onSelect = { onEvent(NutritionEvent.Show(it)) },
                modifier = Modifier.padding(horizontal = KhepriTheme.spacing.lg, vertical = KhepriTheme.spacing.sm),
            )
            content()
        }
    }
}

@Composable
private fun AddIngredient(onEvent: (NutritionEvent) -> Unit) {
    IconButton(onClick = { onEvent(NutritionEvent.AddIngredient) }, modifier = Modifier.testTag("add-ingredient")) {
        Icon(painterResource(R.drawable.ic_add), stringResource(R.string.add_ingredient))
    }
}

@Preview
@Composable
private fun NutritionPreview() {
    KhepriTheme {
        NutritionFrame(NutritionPart.Today, onEvent = {}) {
            FoodLogContent(FoodLogUiState(PageState(Loadable.Content(previewLog))), onEvent = {})
        }
    }
}
