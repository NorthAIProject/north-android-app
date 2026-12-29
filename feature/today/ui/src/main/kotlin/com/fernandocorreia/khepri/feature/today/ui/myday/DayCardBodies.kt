package com.fernandocorreia.khepri.feature.today.ui.myday

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.ShrinkingText
import com.fernandocorreia.khepri.core.ui.durationText
import com.fernandocorreia.khepri.core.ui.wholeNumber
import com.fernandocorreia.khepri.feature.today.domain.model.Day
import com.fernandocorreia.khepri.feature.today.ui.R as TodayR

/** What a card shows under its title. */
@Composable
internal fun DayCardBody(kind: DayCardKind, day: Day) {
    when (kind) {
        DayCardKind.Fast -> FastBody(day)
        DayCardKind.Food -> FoodBody(day)
        DayCardKind.Water -> WaterBody(day)
        DayCardKind.Activity -> ActivityBody(day)
        DayCardKind.Sleep -> SleepBody(day)
        DayCardKind.Workouts -> WorkoutsBody(day)
        DayCardKind.Nutrients -> NutrientsBody(day)
        DayCardKind.Streak -> StreakBody(day)
    }
}

@Composable
private fun FastBody(day: Day) {
    val fast = day.fast
    if (fast == null) {
        Quiet(stringResource(R.string.not_fasting))
        return
    }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Ring(fast.fraction, KhepriTheme.colors.dayFood, lineWidth = 7.dp, modifier = Modifier.size(84.dp)) {
            ShrinkingText(
                clock(fast.elapsedMinutes),
                MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
    }
}

@Composable
private fun FoodBody(day: Day) {
    val colors = KhepriTheme.colors
    val rings = macroRings(day.food).zip(listOf(colors.dayProtein, colors.dayCarb, colors.dayFat))
    Row(verticalAlignment = Alignment.CenterVertically) {
        MultiRing(rings, lineWidth = 6.dp, modifier = Modifier.size(64.dp))
        Spacer(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            MacroLine(stringResource(R.string.p), day.food.proteinG, colors.dayProtein)
            MacroLine(stringResource(R.string.c), day.food.carbG, colors.dayCarb)
            MacroLine(stringResource(R.string.f), day.food.fatG, colors.dayFat)
        }
    }
}

@Composable
private fun MacroLine(letter: String, grams: Double, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        RingKey(color)
        Spacer(Modifier.width(5.dp))
        Text(letter, style = MaterialTheme.typography.labelSmall, color = KhepriTheme.colors.mutedForeground)
        Spacer(Modifier.width(5.dp))
        ShrinkingText(wholeNumber(grams), MaterialTheme.typography.titleSmall)
    }
}

/** Ties a number to its ring. The number itself stays in the plain ink, which reads at any size. */
@Composable
internal fun RingKey(color: Color, modifier: Modifier = Modifier) {
    Box(modifier.size(7.dp).background(color, CircleShape))
}

@Composable
private fun WaterBody(day: Day) {
    Row(verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f)) {
            ShrinkingText(wholeNumber(day.water.totalMl.toDouble()), MaterialTheme.typography.headlineMedium)
            Quiet(stringResource(R.string.ml_today), small = true)
        }
        Spacer(Modifier.width(8.dp))
        WaterGlass(
            fraction(day.water.totalMl.toDouble(), day.water.targetMl.toDouble()),
            KhepriTheme.colors.dayWater,
            Modifier.size(width = 34.dp, height = 48.dp),
        )
    }
}

@Composable
private fun ActivityBody(day: Day) {
    val colors = KhepriTheme.colors
    val ringColors = listOf(colors.dayMove, colors.dayExercise, colors.dayStand)
    val activity = day.activity
    Row(verticalAlignment = Alignment.CenterVertically) {
        MultiRing(activityRings(activity).zip(ringColors), lineWidth = 7.dp, modifier = Modifier.size(64.dp))
        Spacer(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            listOf(activity.move, activity.exercise, activity.stand).zip(ringColors).forEach { (ring, color) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RingKey(color)
                    Spacer(Modifier.width(5.dp))
                    ShrinkingText(wholeNumber(ring.value), MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}

@Composable
private fun SleepBody(day: Day) {
    val sleep = day.sleep
    if (sleep == null) {
        Quiet(stringResource(R.string.not_logged_2))
    } else {
        ShrinkingText(durationText(sleep.totalMinutes), MaterialTheme.typography.headlineMedium)
        if (sleep.blocks.isNotEmpty()) {
            Hypnogram(hypnogram(sleep), Modifier.fillMaxWidth().height(32.dp).padding(top = 2.dp))
        }
    }
}

@Composable
private fun WorkoutsBody(day: Day) {
    ShrinkingText(withUnit(wholeNumber(day.workouts.minutes.toDouble()), stringResource(R.string.min)), BIG)
    if (day.workouts.labels.isNotEmpty()) {
        Quiet(day.workouts.labels.joinToString(" · "), small = true, lines = 1)
    }
}

@Composable
private fun NutrientsBody(day: Day) {
    val nutrients = day.nutrients
    ShrinkingText(withUnit(nutrients.covered.size.toString(), "/${nutrients.total}"), BIG)
    if (nutrients.missing.isNotEmpty()) {
        val names =
            nutrients.missing.take(MISSING_ON_CARD).map { key -> nutrientName(key)?.let { stringResource(it) } ?: key }
        Text(
            names.joinToString(", "),
            style = MaterialTheme.typography.bodySmall,
            color = KhepriTheme.colors.warning,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StreakBody(day: Day) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            painterResource(TodayR.drawable.ic_streak),
            contentDescription = null,
            tint = KhepriTheme.colors.ember,
            modifier = Modifier.size(32.dp),
        )
        Spacer(Modifier.width(6.dp))
        ShrinkingText(
            wholeNumber(day.streak.toDouble()),
            MaterialTheme.typography.displaySmall,
            color = KhepriTheme.colors.ember,
        )
    }
}

private val BIG
    @Composable get() = MaterialTheme.typography.headlineMedium
