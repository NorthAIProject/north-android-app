package com.fernandocorreia.khepri.feature.today.ui.myday

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.ShrinkingText
import com.fernandocorreia.khepri.core.ui.oneDecimal
import com.fernandocorreia.khepri.feature.today.domain.model.BmiCategory
import com.fernandocorreia.khepri.feature.today.domain.model.Body

/**
 * iOS `BodyCard`, Phase 2 subset: the weight (and what is left to the goal) and the BMI with its category. The figure,
 * soreness and the body sheet come in later phases.
 */
@Composable
internal fun BodyCard(body: Body, onHorizon: () -> Unit, modifier: Modifier = Modifier) {
    SurfaceCard(modifier.testTag("day-body"), contentPadding = KhepriTheme.spacing.lg) {
        val weight = body.weightKg
        if (weight == null) Quiet(stringResource(R.string.no_weight_recorded_yet)) else Measurements(body, weight)
        TextButton(onClick = onHorizon, modifier = Modifier.fillMaxWidth().testTag("body-horizon")) {
            Text(stringResource(R.string.see_where_this_is_heading), color = KhepriTheme.colors.mutedForeground)
        }
    }
}

@Composable
private fun Measurements(body: Body, weight: Double) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Chip {
            ShrinkingText(
                withUnit(oneDecimal(weight), stringResource(R.string.kg)),
                MaterialTheme.typography.titleLarge,
            )
            body.toGoalKg?.let { Quiet(stringResource(R.string.x_kg_to_goal, oneDecimal(it)), small = true) }
        }
        body.bmi?.let { bmi ->
            Chip {
                ShrinkingText(
                    withLabel(stringResource(R.string.bmi), oneDecimal(bmi)),
                    MaterialTheme.typography.titleLarge,
                )
                body.bmiCategory?.let { category ->
                    bmiName(category)?.let { name ->
                        Text(
                            stringResource(name),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = bmiColor(category),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Chip(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.background(KhepriTheme.colors.background, RoundedCornerShape(KhepriTheme.radii.medium))
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 12.dp, vertical = 8.dp),
        content = content,
    )
}

@Composable
private fun bmiColor(category: BmiCategory) =
    when (category) {
        BmiCategory.Underweight -> KhepriTheme.colors.dayWater
        BmiCategory.Healthy -> KhepriTheme.colors.dayFood
        BmiCategory.Overweight -> KhepriTheme.colors.dayFat
        BmiCategory.Obese -> KhepriTheme.colors.dayMove
        BmiCategory.Unknown -> KhepriTheme.colors.mutedForeground
    }

@Preview
@Composable
private fun BodyCardPreview() {
    KhepriTheme { BodyCard(Body(72.4, 178.0, 22.9, BmiCategory.Healthy, 70.0, 2.4), onHorizon = {}) }
}
