package com.fernandocorreia.khepri.feature.settings.ui.diets

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.settings.domain.model.Diet
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
import com.fernandocorreia.khepri.feature.settings.ui.edit.EditablePage
import com.fernandocorreia.khepri.feature.settings.ui.edit.SwitchRow

@Composable
internal fun DietsPage(onBack: () -> Unit, modifier: Modifier = Modifier, viewModel: DietsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    DietsContent(state, viewModel::onEvent, onBack, modifier)
}

/** A switch per diet with its description, and the footer (iOS `DietSettings`). */
@Composable
internal fun DietsContent(
    state: Editable<List<Diet>>,
    onEvent: (DietsEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    EditablePage(
        title = stringResource(R.string.diets),
        editable = state,
        onBack = onBack,
        onRetry = { onEvent(DietsEvent.Retry) },
        tag = "diets-page",
        modifier = modifier,
    ) { diets ->
        GroupedSection(footer = stringResource(R.string.meal_suggestions_and_the_coachs_advice)) {
            diets.forEach { diet ->
                SwitchRow(
                    label = diet.name,
                    detail = diet.description,
                    checked = diet.selected,
                    onCheckedChange = { onEvent(DietsEvent.Toggle(diet.id, it)) },
                    modifier = Modifier.testTag("diet-${diet.id}"),
                )
            }
        }
    }
}

internal val previewDiets =
    listOf(
        Diet("vegetarian", "Vegetarian", "No meat or fish.", selected = true),
        Diet("gluten_free", "Gluten-free", "No wheat, barley or rye.", selected = false),
        Diet("halal", "Halal", "", selected = false),
    )

@Preview
@Composable
private fun DietsPreview() {
    KhepriTheme { DietsContent(Editable(previewDiets, previewDiets), onEvent = {}, onBack = {}) }
}
