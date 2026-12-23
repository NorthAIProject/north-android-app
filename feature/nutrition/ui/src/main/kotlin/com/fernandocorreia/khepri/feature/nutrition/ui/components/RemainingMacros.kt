package com.fernandocorreia.khepri.feature.nutrition.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.PlanMacros
import com.fernandocorreia.khepri.core.ui.R
import kotlin.math.abs
import kotlin.math.roundToInt

/** What a day has left of each macro, or how far over it is: "P 40 g left". TalkBack hears the whole word. */
@Composable
internal fun RemainingMacros(left: PlanMacros, modifier: Modifier = Modifier) {
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs),
    ) {
        Remaining(R.string.p, R.string.protein_2, left.proteinG)
        Remaining(R.string.c, R.string.carbs_2, left.carbG)
        Remaining(R.string.f, R.string.fat_2, left.fatG)
    }
}

@Composable
private fun Remaining(@StringRes letter: Int, @StringRes word: Int, grams: Double) {
    val over = grams < -HALF_GRAM
    val amount = abs(if (over) grams else grams.coerceAtLeast(0.0)).roundToInt()
    val sentence = if (over) R.string.x_x_g_over else R.string.x_x_g_left
    val spoken = stringResource(sentence, stringResource(word), amount)
    Text(
        stringResource(sentence, stringResource(letter), amount),
        style = MaterialTheme.typography.bodyMedium,
        color = if (over) KhepriTheme.colors.destructive else KhepriTheme.colors.mutedForeground,
        modifier = Modifier.semantics { contentDescription = spoken },
    )
}

@Preview
@Composable
private fun RemainingMacrosPreview() {
    KhepriTheme { RemainingMacros(PlanMacros(calories = 300.0, proteinG = 40.0, carbG = -12.0, fatG = 8.0)) }
}

private const val HALF_GRAM = 0.5
