package com.fernandocorreia.khepri.feature.progress.ui.horizon.lift

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.charts.DateRule
import com.fernandocorreia.khepri.core.charts.DatedRange
import com.fernandocorreia.khepri.core.charts.DatedValue
import com.fernandocorreia.khepri.core.charts.FanChart
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.abbreviatedDate
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.dayAndMonth
import com.fernandocorreia.khepri.core.ui.oneDecimal
import com.fernandocorreia.khepri.core.ui.upToOneDecimal
import com.fernandocorreia.khepri.feature.progress.domain.model.Clarity
import com.fernandocorreia.khepri.feature.progress.domain.model.Forecast
import com.fernandocorreia.khepri.feature.progress.domain.model.ForecastPoint
import com.fernandocorreia.khepri.feature.progress.domain.model.FormNote
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftForecast
import com.fernandocorreia.khepri.feature.progress.domain.model.PastForecast
import com.fernandocorreia.khepri.feature.progress.ui.R as ProgressR
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText
import com.fernandocorreia.khepri.feature.progress.ui.components.StatsSection
import com.fernandocorreia.khepri.feature.progress.ui.horizon.CardTitle
import com.fernandocorreia.khepri.feature.progress.ui.horizon.DAYS_A_WEEK
import com.fernandocorreia.khepri.feature.progress.ui.page.AnswerScreen
import com.fernandocorreia.khepri.feature.progress.ui.page.PageEvent
import com.fernandocorreia.khepri.feature.progress.ui.page.PageUiState
import com.fernandocorreia.khepri.feature.progress.ui.page.ReloadOnStart

/**
 * One lift behind its forecast: what was logged as a line up to today, the range ahead as a band that widens, how the
 * method has done on this lift before and what the last form check of it said. The load is forecast; how it is moved is
 * not, so the two sit on one page.
 */
@Composable
fun HorizonLiftScreen(viewModel: HorizonLiftViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ReloadOnStart { viewModel.onEvent(PageEvent.Reload) }
    HorizonLiftContent(viewModel.route, state, viewModel::onEvent, modifier)
}

@Composable
internal fun HorizonLiftContent(
    route: Route.HorizonLift,
    state: PageUiState<LiftAhead>,
    onEvent: (PageEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    AnswerScreen(route.name, state, onEvent, "horizon-lift", modifier) { ahead ->
        Outlook(ahead)
        if (route.linksToStats) {
            GroupedSection {
                NavigationRow(
                    stringResource(R.string.where_this_lift_has_been),
                    { onEvent(PageEvent.Open(Route.LiftStats(route.key, route.name, linksToHorizon = false))) },
                    Modifier.testTag("horizon-lift-stats"),
                    icon = painterResource(ProgressR.drawable.ic_stats),
                )
            }
        }
        ahead.lift.formNote?.let { LastFormCheck(it) }
        if (ahead.lift.past.isNotEmpty()) Landed(ahead.lift.past)
    }
}

@Composable
private fun Outlook(ahead: LiftAhead) {
    val forecast = ahead.lift.forecast
    StatsSection(title = null, modifier = Modifier.testTag("horizon-lift-outlook")) {
        forecast.note?.let { BodyText(it, quiet = true) }
        BodyText(summary(ahead.lift))
        if (!forecast.isReady) forecast.needs.forEach { QuietText(it) }
        Fan(ahead)
        forecast.trackRecord?.let { QuietText(it) }
    }
}

@Composable
private fun ColumnScope.Fan(ahead: LiftAhead) {
    val lift = ahead.lift
    val locale = appLocale()
    if (lift.history.isEmpty()) return
    QuietText(stringResource(R.string.est_1rm_2) + ", " + lift.forecast.unit)
    FanChart(
        logged = lift.recent(ahead.today).map { DatedValue(it.date, it.value) },
        ahead =
            lift.forecast.points.map {
                DatedRange(ahead.today.plusDays(it.offsetDays.toLong()), it.low, it.mid, it.high)
            },
        today = DateRule(ahead.today, stringResource(R.string.today)),
        description = spokenRanges(lift.forecast),
        dateLabel = { dayAndMonth(it, locale) },
        valueLabel = { upToOneDecimal(it, locale) },
        modifier = Modifier.fillMaxWidth().height(CHART_HEIGHT).testTag("horizon-lift-chart"),
    )
}

/** What was logged last, then the furthest range: never one number for the future. */
@Composable
private fun summary(lift: LiftForecast): String {
    val last = lift.history.lastOrNull() ?: return stringResource(R.string.nothing_logged_for_this_lift_yet)
    val unit = lift.forecast.unit
    val now = stringResource(R.string.x_x_on_x, oneDecimal(last.value), unit, dayAndMonth(last.date, appLocale()))
    val furthest = lift.forecast.points.lastOrNull()?.takeIf { lift.forecast.isReady && it.offsetDays >= DAYS_A_WEEK }
    return listOfNotNull(now, furthest?.let { rangeInWeeks(it, unit) }).joinToString(" ")
}

/** The chart for TalkBack: the range every four weeks, which the summary over it gives only for the last. */
@Composable
private fun spokenRanges(forecast: Forecast): String {
    val spoken = forecast.points.filter { it.offsetDays > 0 && it.offsetDays % SPOKEN_EVERY == 0 }
    val measure = stringResource(R.string.est_1rm_2)
    return (listOf("$measure.") + spoken.map { rangeInWeeks(it, forecast.unit) }).joinToString(" ")
}

@Composable
private fun rangeInWeeks(point: ForecastPoint, unit: String): String =
    stringResource(
        R.string.in_x_weeks_between_x_and_x_x,
        point.offsetDays / DAYS_A_WEEK,
        oneDecimal(point.low),
        oneDecimal(point.high),
        unit,
    )

@Composable
private fun LastFormCheck(note: FormNote) {
    StatsSection(title = null, modifier = Modifier.testTag("horizon-lift-form")) {
        Column(
            Modifier.semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
        ) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                CardTitle(stringResource(R.string.last_form_check))
                QuietText(abbreviatedDate(note.date, appLocale()))
            }
            BodyText(note.summary)
            note.cue?.let { BodyText(stringResource(R.string.work_on_x, it)) }
            QuietText(
                stringResource(
                    when (note.clarity) {
                        Clarity.High -> R.string.the_clip_showed_the_lift_clearly
                        Clarity.Medium -> R.string.the_clip_showed_most_of_the_lift
                        Clarity.Low -> R.string.the_clip_did_not_show_the_lift_clearly
                    }
                )
            )
        }
    }
}

@Composable
private fun Landed(past: List<PastForecast>) {
    val locale = appLocale()
    StatsSection(title = null, modifier = Modifier.testTag("horizon-lift-past")) {
        CardTitle(stringResource(R.string.how_earlier_forecasts_landed))
        past.forEach {
            FlowRow(
                Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                BodyText(dayAndMonth(it.madeOn, locale))
                BodyText(
                    stringResource(R.string.forecast_x_lifted_x, oneDecimal(it.predicted), oneDecimal(it.lifted)),
                    quiet = true,
                )
            }
        }
        QuietText(stringResource(R.string.each_is_the_forecast_made_that_day_for))
    }
}

private val CHART_HEIGHT = 220.dp
private const val SPOKEN_EVERY = 28
