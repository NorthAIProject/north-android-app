package com.fernandocorreia.khepri.feature.today.ui.myday

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
import com.fernandocorreia.khepri.feature.today.domain.model.SoreArea
import com.fernandocorreia.khepri.feature.today.ui.body.soreText

/**
 * iOS `BodyCard` without its figure: the weight (and what is left to the goal), the BMI with its category, the blood
 * pressure and what is sore, with the way to change them.
 */
@Composable
internal fun BodyCard(body: Body, onUpdate: () -> Unit, onHorizon: () -> Unit, modifier: Modifier = Modifier) {
    SurfaceCard(modifier.testTag("day-body"), contentPadding = KhepriTheme.spacing.lg) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Measurements(body, onUpdate)
            if (body.soreness.isNotEmpty()) Soreness(body.soreness)
            OutlinedButton(onClick = onUpdate, modifier = Modifier.fillMaxWidth().testTag("body-update")) {
                Text(stringResource(R.string.update_body))
            }
            TextButton(onClick = onHorizon, modifier = Modifier.fillMaxWidth().testTag("body-horizon")) {
                Text(stringResource(R.string.see_where_this_is_heading), color = KhepriTheme.colors.mutedForeground)
            }
        }
    }
}

@Composable
private fun Measurements(body: Body, onUpdate: () -> Unit) {
    val large = MaterialTheme.typography.titleLarge
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = if (body.weightKg == null) Alignment.CenterVertically else Alignment.Top,
    ) {
        val weight = body.weightKg
        if (weight != null) {
            Chip {
                ShrinkingText(withUnit(oneDecimal(weight), stringResource(R.string.kg)), large)
                body.toGoalKg?.let { Quiet(stringResource(R.string.x_kg_to_goal, oneDecimal(it)), small = true) }
            }
        }
        val bmi = body.bmi
        if (bmi != null) {
            Chip {
                ShrinkingText(withLabel(stringResource(R.string.bmi), oneDecimal(bmi)), large)
                body.bmiCategory?.let { BmiName(it) }
            }
        } else if (weight != null && body.heightCm == null) {
            // Says what would make a BMI rather than guess one.
            Chip(Modifier.clickable(role = Role.Button, onClick = onUpdate).testTag("body-add-height")) {
                ShrinkingText(withLabel(stringResource(R.string.bmi), stringResource(R.string.add_height)), large)
            }
        }
        body.bloodPressure?.let {
            Chip { ShrinkingText(withUnit("${it.systolic}/${it.diastolic}", stringResource(R.string.mmhg)), large) }
        }
        if (weight == null) Quiet(stringResource(R.string.no_weight_recorded_yet))
    }
}

@Composable
private fun BmiName(category: BmiCategory) {
    bmiName(category)?.let { name ->
        Text(
            stringResource(name),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = bmiColor(category),
        )
    }
}

@Composable
private fun Soreness(soreness: List<SoreArea>) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        soreness.forEach { area ->
            Text(
                soreText(area),
                Modifier.background(KhepriTheme.colors.background, CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
private fun Chip(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(KhepriTheme.radii.medium)
    Column(
        Modifier.clip(shape)
            .background(KhepriTheme.colors.background)
            .semantics(mergeDescendants = true) {}
            .then(modifier)
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.Center,
        content = content,
    )
}

@Composable
private fun bmiColor(category: BmiCategory) =
    when (category) {
        BmiCategory.Underweight -> KhepriTheme.colors.dayWaterText
        BmiCategory.Healthy -> KhepriTheme.colors.success
        BmiCategory.Overweight -> KhepriTheme.colors.warning
        BmiCategory.Obese -> KhepriTheme.colors.dayMoveText
        BmiCategory.Unknown -> KhepriTheme.colors.mutedForeground
    }

@Preview
@Composable
private fun BodyCardPreview() {
    KhepriTheme { BodyCard(Body(72.4, 178.0, 22.9, BmiCategory.Healthy, 70.0, 2.4), onUpdate = {}, onHorizon = {}) }
}
