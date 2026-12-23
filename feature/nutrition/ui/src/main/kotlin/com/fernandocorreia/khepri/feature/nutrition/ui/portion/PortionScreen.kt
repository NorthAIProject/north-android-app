package com.fernandocorreia.khepri.feature.nutrition.ui.portion

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.PlanMacros
import com.fernandocorreia.khepri.core.navigation.ui.HoldSheet
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SearchField
import com.fernandocorreia.khepri.core.ui.SheetHeader
import com.fernandocorreia.khepri.feature.nutrition.ui.components.ErrorLine
import com.fernandocorreia.khepri.feature.nutrition.ui.components.FoodChoices
import com.fernandocorreia.khepri.feature.nutrition.ui.components.IngredientResults
import com.fernandocorreia.khepri.feature.nutrition.ui.components.PickedFood
import com.fernandocorreia.khepri.feature.nutrition.ui.components.RemainingMacros
import com.fernandocorreia.khepri.feature.nutrition.ui.components.rememberPickingScroll
import com.fernandocorreia.khepri.feature.nutrition.ui.log.previewFoods
import com.fernandocorreia.khepri.feature.nutrition.ui.plan.OverageQuestion

@Composable
fun PortionScreen(viewModel: PortionViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HoldSheet(state.edit.saving)
    PortionContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun PortionContent(state: PortionUiState, onEvent: (PortionEvent) -> Unit, modifier: Modifier = Modifier) {
    val scroll = rememberPickingScroll(state.picked?.id)
    Column(modifier.fillMaxSize().imePadding().testTag("meal-portion-sheet")) {
        SheetHeader(
            stringResource(R.string.add_ingredient),
            onCancel = { onEvent(PortionEvent.Cancel) },
            canCancel = !state.edit.saving,
        )
        SearchField(
            state.search.query,
            stringResource(R.string.search_ingredients),
            { onEvent(PortionEvent.Search(it)) },
            "portion-search",
        )
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(KhepriTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
        ) {
            state.edit.error?.let { ErrorLine(it, "portion-error") }
            state.search.error?.let {
                ErrorLine(it, "portion-search-error", onRetry = { onEvent(PortionEvent.Retry) })
            }
            DayLeft(state)
            state.picked?.let { food ->
                PickedFood(
                    food,
                    state.grams,
                    action = stringResource(R.string.add),
                    saving = state.edit.saving,
                    onGrams = { onEvent(PortionEvent.Grams(it)) },
                    onTake = { onEvent(PortionEvent.Add) },
                    tag = "portion",
                ) {
                    state.after?.let { after ->
                        GroupedRow(Modifier.testTag("portion-after")) {
                            Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
                                Text(stringResource(R.string.after_this), style = MaterialTheme.typography.bodyLarge)
                                RemainingMacros(after)
                            }
                        }
                    }
                }
            }
            FoodChoices(state.search, enabled = !state.edit.saving, onPick = { onEvent(PortionEvent.Pick(it)) })
        }
    }
    OverageQuestion(
        state.edit,
        onSaveAnyway = { onEvent(PortionEvent.SaveAnyway) },
        onLeaveOut = { onEvent(PortionEvent.LeaveOut) },
    )
}

/** What the day has left, or why there is nothing to say of it. */
@Composable
private fun DayLeft(state: PortionUiState) {
    val left = state.left
    when {
        left != null ->
            GroupedSection(header = stringResource(R.string.nutrition_day_has_left)) {
                GroupedRow(Modifier.testTag("portion-left")) { RemainingMacros(left) }
            }
        state.isAlternative ->
            Text(
                stringResource(R.string.this_option_is_eaten_instead_of_the),
                style = MaterialTheme.typography.bodyMedium,
                color = KhepriTheme.colors.mutedForeground,
                modifier = Modifier.padding(horizontal = KhepriTheme.spacing.lg).testTag("portion-alternative"),
            )
    }
}

@Preview
@Composable
private fun PortionPreview() {
    KhepriTheme { PortionContent(previewPortion, onEvent = {}) }
}

internal val previewPortion =
    PortionUiState(
        search = IngredientResults(found = previewFoods),
        left = PlanMacros(calories = 960.0, proteinG = 46.0, carbG = 20.0, fatG = 39.0),
        picked = previewFoods.first(),
        grams = 80,
        after = PlanMacros(calories = 657.0, proteinG = 35.4, carbG = -34.2, fatG = 33.8),
    )
