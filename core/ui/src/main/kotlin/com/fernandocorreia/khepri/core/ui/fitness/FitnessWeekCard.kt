package com.fernandocorreia.khepri.core.ui.fitness

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.FitnessDay
import com.fernandocorreia.khepri.core.model.FitnessWeek
import com.fernandocorreia.khepri.core.ui.InlineIcon
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.ShrinkingText
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.isLargeText
import com.fernandocorreia.khepri.core.ui.oneDecimal
import com.fernandocorreia.khepri.core.ui.wholeNumber
import java.time.LocalDate
import java.time.format.TextStyle

/**
 * iOS `FitnessWeekCard`: steps, time in workouts and distance of this week over a bar a day. A day with a workout is in
 * the training colour, today has a dot under it. With [onOpen] it is Today's smaller one, which opens Fitness.
 */
@Composable
public fun FitnessWeekCard(week: FitnessWeek, modifier: Modifier = Modifier, onOpen: (() -> Unit)? = null) {
    val compact = onOpen != null
    val opens =
        if (onOpen == null) Modifier
        else
            Modifier.clip(RoundedCornerShape(KhepriTheme.radii.large))
                .clickable(onClickLabel = stringResource(R.string.opens_fitness), role = Role.Button, onClick = onOpen)
    SurfaceCard(modifier.then(opens).testTag("fitness-week")) {
        Column(verticalArrangement = Arrangement.spacedBy(if (compact) 16.dp else 20.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Eyebrow(stringResource(R.string.this_week), Modifier.weight(1f))
                if (compact) InlineIcon(R.drawable.ic_chevron_right)
            }
            Figures(week, compact)
            WeekBars(week.days, height = if (compact) 56.dp else 96.dp)
        }
    }
}

@Composable
private fun Figures(week: FitnessWeek, compact: Boolean) {
    val locale = appLocale()
    val perDay =
        week.stepsPerDay
            .takeIf { it > 0 && !compact }
            ?.let { stringResource(R.string.x_day, compactNumber(it, locale)) }
    val steps = Figure(compactNumber(week.steps, locale), stringResource(R.string.steps), perDay)
    val active = Figure(wholeNumber(week.activeMinutes.toDouble()), stringResource(R.string.min_active))
    val distance = Figure(oneDecimal(week.distanceKm), stringResource(R.string.km))
    val all = listOf(steps, active, distance)
    if (isLargeText()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            all.forEach { FigureText(it, compact, Modifier.fillMaxWidth()) }
        }
        return
    }
    Row {
        all.forEachIndexed { index, figure ->
            if (index > 0) {
                VerticalDivider(
                    Modifier.padding(top = 8.dp).height(if (compact) 36.dp else 48.dp),
                    color = KhepriTheme.colors.hairline,
                )
            }
            FigureText(figure, compact, Modifier.weight(1f))
        }
    }
}

private class Figure(val value: String, val caption: String, val detail: String? = null)

@Composable
private fun FigureText(figure: Figure, compact: Boolean, modifier: Modifier = Modifier) {
    val type = MaterialTheme.typography
    val quiet = if (compact) type.bodySmall else type.bodyMedium
    // The small card is one button and reads its figures itself.
    val read = if (compact) modifier else modifier.semantics(mergeDescendants = true) {}
    Column(read, horizontalAlignment = Alignment.CenterHorizontally) {
        ShrinkingText(
            figure.value,
            (if (compact) type.titleLarge else type.headlineMedium).copy(fontFeatureSettings = "tnum"),
        )
        figure.detail?.let { Text(it, style = quiet, color = KhepriTheme.colors.mutedForeground) }
        Text(
            figure.caption,
            style = quiet,
            color = KhepriTheme.colors.mutedForeground,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun WeekBars(days: List<FitnessDay>, height: Dp) {
    val peak = days.maxOfOrNull { it.steps }?.coerceAtLeast(1.0) ?: 1.0
    val spoken = days.filterNot { it.isFuture }.map { spoken(it) }.joinToString("; ")
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken }) {
        days.forEach { day ->
            Column(Modifier.weight(1f), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
                Box(Modifier.height(height), contentAlignment = Alignment.BottomCenter) { Bar(day, peak) }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        twoLetters(day.date),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (day.isToday) FontWeight.SemiBold else null,
                        color = if (day.isToday) KhepriTheme.colors.foreground else KhepriTheme.colors.mutedForeground,
                        maxLines = 1,
                    )
                    val dot = if (day.isToday) KhepriTheme.colors.train else Color.Transparent
                    Box(Modifier.size(5.dp).background(dot, CircleShape))
                }
            }
        }
    }
}

/** A day with no steps, one still to come included, keeps a thin track in the row. */
@Composable
private fun Bar(day: FitnessDay, peak: Double) {
    val colors = KhepriTheme.colors
    val color =
        when {
            day.steps <= 0 -> colors.muted
            day.active -> colors.train
            else -> colors.mutedForeground.copy(alpha = QUIET_BAR)
        }
    val share = if (day.steps > 0) (day.steps / peak).toFloat().coerceAtLeast(TRACK) else TRACK
    Box(Modifier.fillMaxWidth(BAR_WIDTH).fillMaxHeight(share).background(color, RoundedCornerShape(4.dp)))
}

@Composable
private fun spoken(day: FitnessDay): String {
    val name = day.date.dayOfWeek.getDisplayName(TextStyle.FULL_STANDALONE, appLocale())
    val steps = wholeNumber(day.steps)
    return stringResource(if (day.active) R.string.x_x_steps_workout else R.string.x_x_steps, name, steps)
}

@Composable
private fun twoLetters(date: LocalDate): String {
    val locale = appLocale()
    return date.dayOfWeek.getDisplayName(TextStyle.SHORT_STANDALONE, locale).take(2).replaceFirstChar {
        it.titlecase(locale)
    }
}

private const val BAR_WIDTH = 0.72f
private const val TRACK = 0.04f
private const val QUIET_BAR = 0.45f

@Preview
@Composable
private fun FitnessWeekCardPreview() {
    val monday = LocalDate.of(2026, 11, 23)
    val days =
        List(7) {
            FitnessDay(
                monday.plusDays(it.toLong()),
                if (it < 5) 6_000.0 + it * 900 else 0.0,
                it % 2 == 1,
                it == 4,
                it > 4,
            )
        }
    KhepriTheme {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FitnessWeekCard(FitnessWeek(days, distanceKm = 28.9, activeMinutes = 97, workouts = 2))
            FitnessWeekCard(FitnessWeek(days, distanceKm = 28.9, activeMinutes = 97, workouts = 2), onOpen = {})
        }
    }
}
