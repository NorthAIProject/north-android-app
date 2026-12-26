package com.fernandocorreia.khepri.feature.progress.ui.activity

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.charts.ChartSeries
import com.fernandocorreia.khepri.core.charts.SeriesLines
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.durationText
import com.fernandocorreia.khepri.core.ui.monthAndShortYear
import com.fernandocorreia.khepri.core.ui.upToOneDecimal
import com.fernandocorreia.khepri.core.ui.wholeNumber
import com.fernandocorreia.khepri.feature.progress.domain.model.ActivityYear
import com.fernandocorreia.khepri.feature.progress.domain.model.DatedAmount
import com.fernandocorreia.khepri.feature.progress.domain.model.Rate
import com.fernandocorreia.khepri.feature.progress.ui.R as ProgressR
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.ChartRow
import com.fernandocorreia.khepri.feature.progress.ui.components.Figure
import com.fernandocorreia.khepri.feature.progress.ui.components.FigureGrid
import com.fernandocorreia.khepri.feature.progress.ui.components.NO_VALUE
import com.fernandocorreia.khepri.feature.progress.ui.components.NothingHere
import com.fernandocorreia.khepri.feature.progress.ui.components.clockText
import com.fernandocorreia.khepri.feature.progress.ui.components.kmText
import com.fernandocorreia.khepri.feature.progress.ui.components.rateText
import com.fernandocorreia.khepri.feature.progress.ui.components.spokenSeries
import com.fernandocorreia.khepri.feature.progress.ui.page.AnswerScreen
import com.fernandocorreia.khepri.feature.progress.ui.page.PageEvent
import com.fernandocorreia.khepri.feature.progress.ui.page.PageUiState
import com.fernandocorreia.khepri.feature.progress.ui.page.ReloadOnStart
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor

@Composable
fun ActivityYearScreen(name: String, viewModel: ActivityYearViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ReloadOnStart { viewModel.onEvent(PageEvent.Reload) }
    ActivityYearContent(name, state, viewModel::onEvent, modifier)
}

@Composable
internal fun ActivityYearContent(
    name: String,
    state: PageUiState<ActivityYear>,
    onEvent: (PageEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    AnswerScreen(name, state, onEvent, "activity", modifier) { year ->
        if (year.sessions == 0) {
            NothingHere(
                ProgressR.drawable.ic_exercise,
                stringResource(R.string.nothing_this_year),
                stringResource(R.string.no_x_in_the_last_twelve_months, name.lowercase(appLocale())),
            )
        } else {
            Year(year)
        }
    }
}

@Composable
private fun Year(year: ActivityYear) {
    GroupedSection(footer = stringResource(R.string.the_last_twelve_months)) { FigureGrid(totals(year)) }
    if (year.monthly.size > 1) RateByMonth(year)
    if (year.efficiency.size > 1) Efficiency(year.efficiency)
    if (year.bests.isNotEmpty()) Bests(year.bests)
    year.habit?.let { habit ->
        GroupedSection(header = stringResource(R.string.habit)) {
            GroupedRow(Modifier.testTag("activity-habit")) { BodyText(habitText(habit)) }
        }
    }
}

/**
 * Indoors and outdoors only for a mix: indoor runs and rides are activities of their own, so most are all one or the
 * other.
 */
@Composable
private fun totals(year: ActivityYear): List<Figure> {
    val figures =
        mutableListOf(
            Figure(stringResource(R.string.sessions), year.sessions.toString()),
            Figure(stringResource(R.string.time), durationText(year.minutes)),
        )
    if (year.distanceKm > 0) {
        val rate = stringResource(if (year.isBySpeed) R.string.avg_speed else R.string.avg_pace)
        figures += Figure(stringResource(R.string.distance), kmText(year.distanceKm))
        figures += Figure(rate, year.rate?.let { rateText(it) } ?: NO_VALUE)
    }
    val heart = year.avgHeartRate
    val climbed = year.climbedMetres
    if (heart != null || climbed != null) {
        figures +=
            Figure(
                stringResource(R.string.avg_heart_rate),
                heart?.let { stringResource(R.string.value_bpm, wholeNumber(it)) } ?: NO_VALUE,
            )
        figures +=
            Figure(
                stringResource(R.string.climbed),
                climbed?.let { stringResource(R.string.value_metres, wholeNumber(it)) } ?: NO_VALUE,
            )
    }
    if (year.indoor > 0 && year.outdoor > 0) {
        figures += Figure(stringResource(R.string.outdoors), year.outdoor.toString())
        figures += Figure(stringResource(R.string.indoors), year.indoor.toString())
    }
    return figures
}

/** Pace hangs from the top so that up is faster on both, and a line going up always reads as getting quicker. */
@Composable
private fun RateByMonth(year: ActivityYear) {
    val title = stringResource(if (year.isBySpeed) R.string.speed_by_month else R.string.pace_by_month)
    GroupedSection(
        Modifier.testTag("activity-rate"),
        header = title,
        footer =
            stringResource(if (year.isBySpeed) R.string.higher_is_faster else R.string.higher_on_the_chart_is_faster),
    ) {
        val locale = appLocale()
        MonthLine(
            title,
            year.monthly,
            KhepriTheme.colors.dayMove,
            axis = { if (year.isBySpeed) upToOneDecimal(it, locale) else clockText(it) },
            reversed = !year.isBySpeed,
        ) {
            rateText(if (year.isBySpeed) Rate.Speed(it) else Rate.Pace(it))
        }
    }
}

@Composable
private fun Efficiency(months: List<DatedAmount>) {
    val title = stringResource(R.string.distance_per_heartbeat)
    val unit = stringResource(R.string.m_per_beat)
    val locale = appLocale()
    GroupedSection(
        Modifier.testTag("activity-efficiency"),
        header = title,
        footer = stringResource(R.string.metres_covered_for_each_beat_of_your),
    ) {
        MonthLine(
            title,
            months,
            KhepriTheme.colors.signal,
            axis = { twoDecimals(it, locale) },
            scale = twentieths(months),
        ) {
            "${twoDecimals(it, locale)} $unit"
        }
    }
}

@Composable
private fun MonthLine(
    title: String,
    months: List<DatedAmount>,
    color: Color,
    axis: (Double) -> String,
    reversed: Boolean = false,
    scale: ClosedFloatingPointRange<Double>? = null,
    text: @Composable (Double) -> String,
) {
    val locale = appLocale()
    val labels = months.map { monthAndShortYear(it.date, locale) }
    val spoken = spokenSeries(title, labels, months.map { text(it.value) })
    ChartRow { size ->
        SeriesLines(
            labels,
            listOf(ChartSeries(title, months.map { it.value }, color)),
            description = spoken,
            valueLabel = axis,
            modifier = size,
            scale = scale,
            dots = true,
            reversed = reversed,
        )
    }
}

/** The axis around metres a beat, which differ by hundredths, out to whole twentieths. */
private fun twentieths(months: List<DatedAmount>): ClosedFloatingPointRange<Double> {
    val low = floor(months.minOf { it.value } * TWENTIETHS - 1) / TWENTIETHS
    val high = ceil(months.maxOf { it.value } * TWENTIETHS + 1) / TWENTIETHS
    return low.coerceAtLeast(0.0)..high
}

private const val TWENTIETHS = 20.0

/** Metres a beat differ in the hundredths. */
private fun twoDecimals(value: Double, locale: Locale): String =
    NumberFormat.getNumberInstance(locale)
        .apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        .format(value)
