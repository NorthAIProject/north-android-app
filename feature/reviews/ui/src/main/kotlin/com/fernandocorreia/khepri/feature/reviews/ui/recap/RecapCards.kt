package com.fernandocorreia.khepri.feature.reviews.ui.recap

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fernandocorreia.khepri.core.charts.AreaBars
import com.fernandocorreia.khepri.core.charts.AreaLegend
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.isLargeText
import com.fernandocorreia.khepri.core.ui.shortWeekdayAndDate
import com.fernandocorreia.khepri.core.ui.weekdayInitial
import com.fernandocorreia.khepri.core.ui.wholeNumber
import com.fernandocorreia.khepri.feature.reviews.domain.model.Recap
import com.fernandocorreia.khepri.feature.reviews.domain.model.RecapHighlight
import com.fernandocorreia.khepri.feature.reviews.ui.R as ReviewsR
import java.time.LocalDate
import java.time.ZoneId

/** A recap's number, and the period before's when they compare. */
private data class Figure(@param:StringRes val label: Int, val value: Int, val before: Int?)

/** Six numbers, five of them beside the period before. */
@Composable
internal fun RecapTiles(recap: Recap, modifier: Modifier = Modifier) {
    val now = recap.totals
    val before = recap.before
    val figures =
        listOf(
            Figure(R.string.active_days, now.activeDays, before.activeDays),
            Figure(R.string.workouts, now.workouts, before.workouts),
            Figure(R.string.sets, now.sets, before.sets),
            Figure(R.string.foods_logged, now.foodLogs, before.foodLogs),
            Figure(R.string.check_ins, now.checkIns, before.checkIns),
            Figure(R.string.check_in_streak, recap.checkInStreak, null),
        )
    SurfaceCard(modifier.testTag("recap-totals"), contentPadding = KhepriTheme.spacing.lg) {
        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            figures.chunked(if (isLargeText()) 1 else 2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
                    row.forEach { Tile(it, Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun Tile(figure: Figure, modifier: Modifier = Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                wholeNumber(figure.value.toDouble()),
                Modifier.alignByBaseline(),
                style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
            )
            val change = figure.value - (figure.before ?: figure.value)
            if (change != 0) Change(change, Modifier.alignByBaseline())
        }
        Text(
            stringResource(figure.label),
            style = MaterialTheme.typography.bodyMedium,
            color = KhepriTheme.colors.mutedForeground,
        )
    }
}

/** More than before is worth a colour; less is only said. */
@Composable
private fun Change(change: Int, modifier: Modifier = Modifier) {
    val color = if (change > 0) KhepriTheme.colors.signal else KhepriTheme.colors.mutedForeground
    val signed = String.format(appLocale(), "%+d", change)
    val spoken = stringResource(R.string.x_on_the_period_before, signed)
    Row(
        modifier.clearAndSetSemantics { contentDescription = spoken },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(
                if (change > 0) ReviewsR.drawable.ic_more_than_before else ReviewsR.drawable.ic_less_than_before
            ),
            contentDescription = null,
            modifier = Modifier.size(with(LocalDensity.current) { ARROW.toDp() }),
            tint = color,
        )
        Text(
            signed,
            color = color,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
        )
    }
}

@Composable
internal fun DailyActivity(recap: Recap, modifier: Modifier = Modifier) {
    val locale = appLocale()
    SurfaceCard(modifier.testTag("recap-days"), contentPadding = KhepriTheme.spacing.lg) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Eyebrow(stringResource(R.string.daily_activity))
            AreaBars(
                recap.days,
                recap.activeInWords(),
                height = 140.dp,
                modifier = Modifier.fillMaxWidth(),
                label =
                    { date: LocalDate -> weekdayInitial(date.dayOfWeek, locale) }.takeIf {
                        recap.days.size <= LABELLED_DAYS
                    },
            )
            AreaLegend(
                stringResource(R.string.training),
                stringResource(R.string.food),
                stringResource(R.string.check_in_3),
            )
        }
    }
}

@Composable
internal fun Highlights(highlights: List<RecapHighlight>, zone: ZoneId, modifier: Modifier = Modifier) {
    val locale = appLocale()
    SurfaceCard(modifier.testTag("recap-highlights"), contentPadding = KhepriTheme.spacing.lg) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Eyebrow(stringResource(R.string.highlights))
            highlights.forEachIndexed { index, highlight ->
                if (index > 0) HorizontalDivider(color = KhepriTheme.colors.hairline)
                Column(
                    Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(highlight.title, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        shortWeekdayAndDate(highlight.at.atZone(zone).toLocalDate(), locale),
                        style = MaterialTheme.typography.bodySmall,
                        color = KhepriTheme.colors.mutedForeground,
                    )
                }
            }
        }
    }
}

private val ARROW = 14.sp

/** A month of letters would run into each other. */
internal const val LABELLED_DAYS = 7
