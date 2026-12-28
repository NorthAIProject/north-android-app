package com.fernandocorreia.khepri.feature.coach.ui.thread

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.MealEstimate
import com.fernandocorreia.khepri.core.model.PlanMacros
import com.fernandocorreia.khepri.core.ui.MealEstimateHeader
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.isLargeText
import com.fernandocorreia.khepri.core.ui.mealEstimateSource
import com.fernandocorreia.khepri.feature.coach.domain.model.ApprovalCall
import com.fernandocorreia.khepri.feature.coach.domain.model.ToolApproval
import com.fernandocorreia.khepri.feature.coach.ui.R as CoachR
import kotlin.math.roundToInt

private const val EDGE_ALPHA = 0.3f

/** The coach wants to change something and waits for a yes. While the answer is on its way, both buttons wait. */
@Composable
internal fun ApprovalCard(
    approval: ToolApproval,
    busy: Boolean,
    onDecide: (approve: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val agent = KhepriTheme.colors.agent
    Surface(
        modifier = modifier.fillMaxWidth().testTag("approval-card"),
        shape = RoundedCornerShape(KhepriTheme.radii.large),
        color = KhepriTheme.colors.card,
        contentColor = KhepriTheme.colors.cardForeground,
        border = BorderStroke(1.dp, agent.copy(alpha = EDGE_ALPHA)),
    ) {
        Column(Modifier.padding(KhepriTheme.spacing.xl), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // A plate is an answer to their photo, so it is not put as a request.
            if (!approval.isMeal) Title(agent)
            approval.calls.forEach { call ->
                val meal = call.meal
                if (meal == null) Text(call.summary, style = MaterialTheme.typography.bodyMedium) else Plate(meal)
            }
            if (approval.isMeal) Quiet(stringResource(R.string.something_off_say_so_like_the_rice_was))
            Answers(if (approval.isMeal) meals(busy) else asks(busy), busy, onDecide)
        }
    }
}

/** Side by side, or one under the other when the text is so large that a word would break. */
@Composable
private fun Answers(yes: Int, busy: Boolean, onDecide: (approve: Boolean) -> Unit) {
    if (isLargeText()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Yes(yes, busy, onDecide, Modifier.fillMaxWidth())
            NotNow(busy, onDecide, Modifier.fillMaxWidth())
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            NotNow(busy, onDecide, Modifier.weight(1f))
            Yes(yes, busy, onDecide, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Yes(text: Int, busy: Boolean, onDecide: (approve: Boolean) -> Unit, modifier: Modifier = Modifier) {
    ProminentButton(
        text = stringResource(text),
        onClick = { onDecide(true) },
        loading = busy,
        modifier = modifier.testTag("approval-allow"),
    )
}

@Composable
private fun NotNow(busy: Boolean, onDecide: (approve: Boolean) -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = { onDecide(false) },
        enabled = !busy,
        shape = RoundedCornerShape(KhepriTheme.radii.control),
        modifier = modifier.heightIn(min = 50.dp).testTag("approval-not-now"),
    ) {
        Text(stringResource(R.string.not_now), textAlign = TextAlign.Center)
    }
}

private fun asks(busy: Boolean): Int = if (busy) R.string.allowing else R.string.allow

private fun meals(busy: Boolean): Int = if (busy) R.string.adding else R.string.add_to_today

@Composable
private fun Title(tint: Color) {
    Row(
        modifier = Modifier.semantics(mergeDescendants = true) { heading() },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(CoachR.drawable.ic_hand), null, tint = tint, modifier = Modifier.size(18.dp))
        Text(
            stringResource(R.string.your_coach_wants_to),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = tint,
        )
    }
}

@Composable
private fun Plate(meal: MealEstimate) {
    Column(Modifier.testTag("approval-meal"), verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
        MealEstimateHeader(meal.name, meal.totals)
        meal.foods.forEach { food ->
            Row(
                Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    listOf(food.name, stringResource(R.string.x_g_2, food.grams.roundToInt())).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    stringResource(R.string.x_kcal, food.macros.calories.roundToInt()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = KhepriTheme.colors.mutedForeground,
                )
            }
        }
        Quiet(mealEstimateSource(meal.confidence, meal.notes))
    }
}

@Composable
private fun Quiet(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = KhepriTheme.colors.mutedForeground)
}

@Preview
@Composable
private fun ApprovalCardPreview() {
    KhepriTheme {
        ApprovalCard(
            ToolApproval("m1", listOf(ApprovalCall("update_plan", "Move Thursday's run to Friday"))),
            busy = false,
            onDecide = {},
        )
    }
}

@Preview
@Composable
private fun MealCardPreview() {
    KhepriTheme {
        ApprovalCard(
            ToolApproval("m1", listOf(ApprovalCall("log_meal_estimate", "Add Salmon bowl to today", previewMeal))),
            busy = false,
            onDecide = {},
        )
    }
}

internal val previewMeal =
    MealEstimate(
        name = "Salmon bowl",
        foods =
            listOf(
                MealEstimate.Food("Salmon", 140.0, PlanMacros(287.0, proteinG = 29.0, carbG = 0.0, fatG = 19.0)),
                MealEstimate.Food("Rice, cooked", 180.0, PlanMacros(228.5, proteinG = 5.0, carbG = 51.0, fatG = 0.5)),
                MealEstimate.Food("Oil, added", 8.0, PlanMacros(72.0, proteinG = 0.0, carbG = 0.0, fatG = 8.0)),
            ),
        totals = PlanMacros(587.5, proteinG = 34.0, carbG = 51.0, fatG = 27.5),
        confidence = MealEstimate.Confidence.Medium,
        notes = "The amount of oil is a guess.",
    )
