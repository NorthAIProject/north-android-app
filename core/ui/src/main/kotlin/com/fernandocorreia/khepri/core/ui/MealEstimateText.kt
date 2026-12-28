package com.fernandocorreia.khepri.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.MealEstimate
import com.fernandocorreia.khepri.core.model.PlanMacros
import kotlin.math.roundToInt

/** A scanned plate's [name], calories and macros, read as one element (iOS `MealEstimateHeader`). */
@Composable
public fun MealEstimateHeader(name: String, totals: PlanMacros, modifier: Modifier = Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
        Text(
            stringResource(R.string.about_x_kcal, totals.calories.roundToInt()),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Light),
        )
        Text(
            stringResource(
                R.string.protein_x_g_carbs_x_g_fat_x_g,
                totals.proteinG.roundToInt(),
                totals.carbG.roundToInt(),
                totals.fatG.roundToInt(),
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = KhepriTheme.colors.mutedForeground,
        )
    }
}

/** Said under every plate: its numbers are read off a photo, and the person is about to count them. */
@Composable
public fun mealEstimateSource(confidence: MealEstimate.Confidence, notes: String?): String {
    val source =
        when (confidence) {
            MealEstimate.Confidence.Low -> stringResource(R.string.rough_estimate_from_a_photo)
            MealEstimate.Confidence.Medium ->
                stringResource(R.string.estimate_from_a_photo_x, stringResource(R.string.medium_confidence))
            MealEstimate.Confidence.High ->
                stringResource(R.string.estimate_from_a_photo_x, stringResource(R.string.high_confidence))
        }
    return listOfNotNull(source, notes).joinToString("\n")
}

@Preview
@Composable
private fun MealEstimateHeaderPreview() {
    KhepriTheme { MealEstimateHeader("Salmon bowl", PlanMacros(587.5, proteinG = 34.0, carbG = 51.0, fatG = 27.5)) }
}
