package com.fernandocorreia.khepri.feature.today.ui.myday

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.today.domain.model.Day
import com.fernandocorreia.khepri.feature.today.domain.model.DaySleep
import com.fernandocorreia.khepri.feature.today.domain.model.Ring as DayRing

/** The sheets with nothing to do: iOS `DayCardDetail` for food, water, activity, sleep, workouts and nutrients. */
@Composable
internal fun ReadOnlyDetail(kind: DayCardKind, day: Day) {
    when (kind) {
        DayCardKind.Food -> FoodDetail(day)
        DayCardKind.Water -> WaterDetail(day)
        DayCardKind.Activity -> ActivityDetail(day)
        DayCardKind.Sleep -> SleepDetail(day)
        DayCardKind.Workouts -> WorkoutsDetail(day)
        DayCardKind.Nutrients -> NutrientsDetail(day)
        DayCardKind.Fast,
        DayCardKind.Streak -> Unit
    }
}

@Composable
private fun FoodDetail(day: Day) {
    DetailColumn {
        val food = day.food
        val goal = food.goal
        val kcal = stringResource(R.string.kcal)
        val grams = stringResource(R.string.g)
        val colors = KhepriTheme.colors
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DetailRow(
                stringResource(R.string.energy),
                amount(food.calories, kcal),
                goal?.let { amount(it.calories, kcal) },
            )
            DetailRow(
                stringResource(R.string.protein_2),
                amount(food.proteinG, grams),
                goal?.let { amount(it.proteinG, grams) },
                colors.dayProtein,
            )
            DetailRow(
                stringResource(R.string.carbs_2),
                amount(food.carbG, grams),
                goal?.let { amount(it.carbG, grams) },
                colors.dayCarb,
            )
            DetailRow(
                stringResource(R.string.fat_2),
                amount(food.fatG, grams),
                goal?.let { amount(it.fatG, grams) },
                colors.dayFat,
            )
        }
        if (goal == null) Quiet(stringResource(R.string.set_a_calorie_goal_in_body_and_goal_to))
    }
}

@Composable
private fun WaterDetail(day: Day) {
    DetailColumn {
        ShrinkingText(
            withUnit(oneDecimal(day.water.totalMl / ML_PER_LITRE), stringResource(R.string.l)),
            MaterialTheme.typography.displaySmall,
        )
        Quiet(stringResource(R.string.of_x_ml, day.water.targetMl))
    }
}

@Composable
private fun ActivityDetail(day: Day) {
    val activity = day.activity
    val colors = KhepriTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RingRow(stringResource(R.string.move), activity.move, stringResource(R.string.kcal), colors.dayMove)
        RingRow(
            stringResource(R.string.exercise),
            activity.exercise,
            stringResource(R.string.min_2),
            colors.dayExercise,
        )
        RingRow(stringResource(R.string.stand), activity.stand, stringResource(R.string.h), colors.dayStand)
    }
}

@Composable
private fun RingRow(label: String, ring: DayRing, unit: String, color: Color) {
    DetailRow(
        label,
        "${wholeNumber(ring.value)} / ${amount(ring.goal, unit)}",
        "${ring.percent}%",
        trailingColor = color,
    )
}

/** Phase 2 shows the night's summary; the hypnogram and stages need a live call and come later. */
@Composable
private fun SleepDetail(day: Day) {
    val sleep = day.sleep
    if (sleep == null) {
        Quiet(stringResource(R.string.no_sleep_recorded_for_last_night))
    } else {
        SleepSummary(sleep)
    }
}

@Composable
private fun SleepSummary(sleep: DaySleep) {
    DetailColumn {
        ShrinkingText(durationText(sleep.totalMinutes), MaterialTheme.typography.displaySmall)
        val start = sleep.start
        val end = sleep.end
        if (start != null && end != null) {
            Quiet(stringResource(R.string.x_x, timeOfDay(start), timeOfDay(end)))
        }
        sleep.quality?.let { quality ->
            Row(Modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.sleep_quality), color = KhepriTheme.colors.mutedForeground)
                Text(outOfFive(quality))
            }
        }
    }
}

@Composable
private fun WorkoutsDetail(day: Day) {
    val labels = day.workouts.labels
    if (labels.isEmpty()) {
        Quiet(stringResource(R.string.no_workouts_on_this_day))
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { labels.forEach { Text(it) } }
    }
}

@Composable
private fun NutrientsDetail(day: Day) {
    DetailColumn {
        val nutrients = day.nutrients
        Text(stringResource(R.string.x_of_x_tracked_nutrients_covered_today, nutrients.covered.size, nutrients.total))
        if (nutrients.missing.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Eyebrow(stringResource(R.string.still_missing))
                val names = nutrients.missing.map { key -> nutrientName(key)?.let { stringResource(it) } ?: key }
                Quiet(names.joinToString(" · "))
            }
        }
    }
}

/** A label, a value and a quiet goal or percentage at the end, read as one line. */
@Composable
private fun DetailRow(
    label: String,
    value: String,
    goal: String?,
    valueColor: Color = Color.Unspecified,
    trailingColor: Color = KhepriTheme.colors.mutedForeground,
) {
    Row(Modifier.semantics(mergeDescendants = true) {}) {
        Text(label, color = KhepriTheme.colors.mutedForeground, modifier = Modifier.weight(1f))
        Text(value, color = valueColor, modifier = Modifier.weight(VALUE_WEIGHT))
        Text(goal.orEmpty(), color = trailingColor, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
    }
}

@Composable private fun amount(value: Double, unit: String): String = "${wholeNumber(value)} $unit"

private const val ML_PER_LITRE = 1000.0
private const val VALUE_WEIGHT = 1.4f
