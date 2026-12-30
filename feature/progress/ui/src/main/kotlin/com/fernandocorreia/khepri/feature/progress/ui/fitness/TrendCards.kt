package com.fernandocorreia.khepri.feature.progress.ui.fitness

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.charts.AreaTrendChart
import com.fernandocorreia.khepri.core.charts.TrendPoint
import com.fernandocorreia.khepri.core.common.FitnessReading
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.DailyAmount
import com.fernandocorreia.khepri.core.model.StepDay
import com.fernandocorreia.khepri.core.model.recentSteps
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.abbreviatedDate
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.dayAndMonth
import com.fernandocorreia.khepri.core.ui.fitness.compactNumber
import com.fernandocorreia.khepri.core.ui.fitness.signedNumber
import com.fernandocorreia.khepri.core.ui.isLargeText
import com.fernandocorreia.khepri.core.ui.oneDecimal
import com.fernandocorreia.khepri.core.ui.upToOneDecimal
import com.fernandocorreia.khepri.feature.progress.domain.model.FitnessBody
import com.fernandocorreia.khepri.feature.progress.domain.model.Vo2Rating
import com.fernandocorreia.khepri.feature.progress.domain.model.age
import com.fernandocorreia.khepri.feature.progress.domain.model.vo2Rating
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText
import java.time.LocalDate
import java.time.ZoneId

/** iOS `StepsCard`: the last day, the two weeks, and the last five days against the day before each. */
@Composable
internal fun StepsCard(reading: FitnessReading, modifier: Modifier = Modifier) {
    val steps = reading.snapshot.steps
    val latest = steps.lastOrNull() ?: return
    val locale = appLocale()
    SurfaceCard(modifier.testTag("fitness-steps")) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Eyebrow(stringResource(R.string.steps_2), Modifier.semantics { heading() })
            Headline(
                compactNumber(latest.value, locale),
                stringResource(R.string.steps),
                stringResource(R.string.x_day, compactNumber(reading.snapshot.averageSteps, locale)),
                dayAndMonth(latest.day, locale),
            )
            Trend(steps, reading.zone, KhepriTheme.colors.dayMove, fromZero = true) { compactNumber(it, locale) }
            Column {
                steps.recentSteps().forEachIndexed { index, day ->
                    if (index > 0) HorizontalDivider(color = KhepriTheme.colors.hairline)
                    StepRow(day)
                }
            }
        }
    }
}

@Composable
private fun StepRow(day: StepDay) {
    val locale = appLocale()
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 8.dp).semantics(mergeDescendants = true) {},
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Text(
                stringResource(R.string.x_steps, compactNumber(day.steps, locale)),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            QuietText(abbreviatedDate(day.day, locale))
        }
        day.change?.let {
            Text(
                signedNumber(it, locale),
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Medium,
                color =
                    when {
                        it > 0 -> KhepriTheme.colors.success
                        it < 0 -> KhepriTheme.colors.destructive
                        else -> KhepriTheme.colors.mutedForeground
                    },
            )
        }
    }
}

/** iOS `Vo2MaxCard`, rated by the age and sex the server knows, or without them by the middle. */
@Composable
internal fun Vo2MaxCard(reading: FitnessReading, body: FitnessBody?, today: LocalDate, modifier: Modifier = Modifier) {
    val series = reading.snapshot.vo2Max
    val latest = series.lastOrNull() ?: return
    val locale = appLocale()
    val rating = vo2Rating(latest.value, body?.age(today), body?.sex)
    SurfaceCard(modifier.testTag("fitness-vo2")) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Eyebrow(stringResource(R.string.vo2_max), Modifier.weight(1f).semantics { heading() })
                AboutVo2Max()
            }
            Headline(
                oneDecimal(latest.value),
                stringResource(R.string.ml_kg_min),
                rating.text(),
                dayAndMonth(latest.day, locale),
                rating.color(),
            )
            Trend(series, reading.zone, KhepriTheme.colors.train, fromZero = false) { upToOneDecimal(it, locale) }
        }
    }
}

@Composable
private fun AboutVo2Max() {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.testTag("fitness-vo2-about")) {
            Icon(
                painterResource(R.drawable.ic_info),
                stringResource(R.string.about_vo2_max),
                tint = KhepriTheme.colors.mutedForeground,
            )
        }
        DropdownMenu(open, { open = false }) {
            BodyText(
                stringResource(R.string.vo2_max_from_your_watch),
                Modifier.widthIn(max = 280.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun Vo2Rating.text(): String =
    stringResource(
        when (this) {
            Vo2Rating.Poor -> R.string.poor
            Vo2Rating.Fair -> R.string.fair
            Vo2Rating.Good -> R.string.good
            Vo2Rating.Excellent -> R.string.excellent
        }
    )

@Composable
private fun Vo2Rating.color(): Color =
    when (this) {
        Vo2Rating.Poor -> KhepriTheme.colors.destructive
        Vo2Rating.Fair -> KhepriTheme.colors.warning
        Vo2Rating.Good,
        Vo2Rating.Excellent -> KhepriTheme.colors.success
    }

/** The latest value with its unit, and at the end how to read it over the day it is from. */
@Composable
private fun Headline(
    value: String,
    unit: String,
    aside: String,
    day: String,
    asideColor: Color = KhepriTheme.colors.mutedForeground,
) {
    val latest =
        @Composable {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BigValue(value, Modifier.alignByBaseline())
                BodyText(unit, Modifier.alignByBaseline(), quiet = true)
            }
        }
    val context =
        @Composable { align: Alignment.Horizontal ->
            Column(horizontalAlignment = align) {
                Text(aside, style = MaterialTheme.typography.titleMedium, color = asideColor)
                QuietText(day)
            }
        }
    val whole = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}
    if (isLargeText()) {
        Column(whole, Arrangement.spacedBy(4.dp)) {
            latest()
            context(Alignment.Start)
        }
    } else {
        Row(whole, Arrangement.SpaceBetween) {
            latest()
            context(Alignment.End)
        }
    }
}

@Composable
private fun Trend(
    days: List<DailyAmount>,
    zone: ZoneId,
    color: Color,
    fromZero: Boolean,
    write: (Double) -> String,
) {
    val points = remember(days, zone) { days.map { TrendPoint(it.day.atStartOfDay(zone).toInstant(), it.value) } }
    val range = stringResource(R.string.range_x_to_y, write(days.minOf { it.value }), write(days.maxOf { it.value }))
    AreaTrendChart(points, range, Modifier.fillMaxWidth().height(if (fromZero) 120.dp else 100.dp), color, fromZero)
}
