package com.fernandocorreia.khepri.feature.planimport.ui.sheet

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme

@Composable
private fun Preview(state: PlanImportUiState) {
    KhepriTheme { PlanImportContent(state, onEvent = {}, onChoose = {}) }
}

@Preview @Composable private fun StartPreview() = Preview(PlanImportUiState())

@Preview @Composable private fun ReadingPreview() = Preview(PlanImportUiState(busy = ImportBusy.Reading))

@Preview @Composable private fun FailedPreview() = Preview(PlanImportUiState(problem = ImportProblem.TooLarge))

@Preview(heightDp = 1800)
@Composable
private fun WorkoutPreview() = Preview(PlanImportUiState(ImportPage.Workout(previewWorkout)))

@Preview(heightDp = 2600)
@Composable
private fun MealPreview() =
    Preview(PlanImportUiState(ImportPage.Meal(previewMeal), notes = listOf(ImportNote.TwoPlans), isLast = false))
