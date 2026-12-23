package com.fernandocorreia.khepri.feature.nutrition.ui.ingredients

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.ui.HoldSheet
import com.fernandocorreia.khepri.core.ui.NumberField
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SheetHeader
import com.fernandocorreia.khepri.feature.nutrition.ui.components.ErrorLine
import com.fernandocorreia.khepri.feature.nutrition.ui.components.SheetSave

@Composable
fun NewIngredientScreen(viewModel: NewIngredientViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HoldSheet(state.saving)
    NewIngredientContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun NewIngredientContent(
    state: NewIngredientUiState,
    onEvent: (NewIngredientEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().imePadding().testTag("new-ingredient-sheet")) {
        SheetHeader(
            stringResource(R.string.new_ingredient),
            onCancel = { onEvent(NewIngredientEvent.Cancel) },
            canCancel = !state.saving,
            confirm = { SheetSave(state.saving, state.canSave, { onEvent(NewIngredientEvent.Save) }) },
        )
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(KhepriTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md),
        ) {
            KhepriTextField(
                value = state.name,
                onValueChange = { onEvent(NewIngredientEvent.Name(it)) },
                label = stringResource(R.string.name),
                enabled = !state.saving,
                keyboardOptions =
                    KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                modifier = Modifier.testTag("ingredient-name"),
            )
            Eyebrow(stringResource(R.string.per_100_g), Modifier.semantics { heading() })
            Amount(R.string.calories_kcal, state.calories, "ingredient-calories") {
                onEvent(NewIngredientEvent.Calories(it))
            }
            Amount(R.string.protein_g, state.proteinG, "ingredient-protein") {
                onEvent(NewIngredientEvent.Protein(it))
            }
            Amount(R.string.fat_g, state.fatG, "ingredient-fat") { onEvent(NewIngredientEvent.Fat(it)) }
            Amount(R.string.carbs_g, state.carbG, "ingredient-carbs") { onEvent(NewIngredientEvent.Carbs(it)) }
            state.error?.let { ErrorLine(it, "ingredient-error") }
        }
    }
}

@Composable
private fun Amount(@StringRes label: Int, value: Double?, tag: String, onChange: (Double?) -> Unit) {
    NumberField(value, onChange, onLeave = {}, stringResource(label), Modifier.testTag(tag))
}

@Preview
@Composable
private fun NewIngredientPreview() {
    KhepriTheme { NewIngredientContent(NewIngredientUiState("Rye bread", calories = 250.0), onEvent = {}) }
}
