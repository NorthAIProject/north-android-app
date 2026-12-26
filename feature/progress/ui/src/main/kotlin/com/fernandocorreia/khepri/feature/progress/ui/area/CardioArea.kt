package com.fernandocorreia.khepri.feature.progress.ui.area

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.durationText
import com.fernandocorreia.khepri.core.ui.shortWeekdayAndDate
import com.fernandocorreia.khepri.feature.progress.domain.model.ActivityShare
import com.fernandocorreia.khepri.feature.progress.domain.model.ActivityYear
import com.fernandocorreia.khepri.feature.progress.domain.model.CardioPage
import com.fernandocorreia.khepri.feature.progress.domain.model.CardioSession
import com.fernandocorreia.khepri.feature.progress.domain.model.RunTotals
import com.fernandocorreia.khepri.feature.progress.ui.R as ProgressR
import com.fernandocorreia.khepri.feature.progress.ui.components.DatedBars
import com.fernandocorreia.khepri.feature.progress.ui.components.Figure
import com.fernandocorreia.khepri.feature.progress.ui.components.FigureGrid
import com.fernandocorreia.khepri.feature.progress.ui.components.LinkRow
import com.fernandocorreia.khepri.feature.progress.ui.components.Meter
import com.fernandocorreia.khepri.feature.progress.ui.components.NothingHere
import com.fernandocorreia.khepri.feature.progress.ui.components.ValueRow
import com.fernandocorreia.khepri.feature.progress.ui.components.clockText
import com.fernandocorreia.khepri.feature.progress.ui.components.kcalText
import com.fernandocorreia.khepri.feature.progress.ui.components.kmText
import com.fernandocorreia.khepri.feature.progress.ui.components.paceText
import com.fernandocorreia.khepri.feature.progress.ui.components.rateText
import java.time.ZoneId
import kotlin.math.roundToInt

@Composable
internal fun CardioArea(page: CardioPage, zone: ZoneId, open: (Route) -> Unit) {
    if (page.isEmpty) {
        NothingHere(
            ProgressR.drawable.ic_exercise,
            stringResource(R.string.no_cardio_in_this_window),
            stringResource(R.string.cardio_shows_up_here),
            Modifier.testTag("area-empty"),
        )
        return
    }
    GroupedSection { FigureGrid(totals(page)) }
    if (page.weekly.size > 1) Weeks(page)
    if (page.kinds.isNotEmpty()) Kinds(page.kinds) { open(Route.ActivityYear(it)) }
    page.runs?.let { Running(it) }
    HeartSection(page)
    if (page.recent.isNotEmpty()) Recent(page.recent, zone)
}

@Composable
private fun totals(page: CardioPage): List<Figure> {
    val figures =
        listOf(
            Figure(stringResource(R.string.sessions), page.sessions.toString()),
            Figure(stringResource(R.string.time), durationText(page.minutes)),
        )
    if (page.distanceKm <= 0 && page.kcal <= 0) return figures
    return figures +
        Figure(stringResource(R.string.distance), kmText(page.distanceKm)) +
        Figure(stringResource(R.string.burned), kcalText(page.kcal))
}

@Composable
private fun Weeks(page: CardioPage) {
    val title = stringResource(if (page.isByDistance) R.string.distance_per_week else R.string.time_per_week)
    GroupedSection(header = title) {
        DatedBars(title, page.weekly, KhepriTheme.colors.dayMove) {
            if (page.isByDistance) kmText(it) else durationText(it.roundToInt())
        }
    }
}

@Composable
private fun Kinds(kinds: List<ActivityShare>, onOpen: (String) -> Unit) {
    val most = kinds.maxOf { it.minutes }.coerceAtLeast(1).toDouble()
    GroupedSection(
        Modifier.testTag("area-kinds"),
        header = stringResource(R.string.by_activity),
        footer = stringResource(R.string.open_one_for_its_trend_bests_and_heart),
    ) {
        kinds.forEachIndexed { index, kind ->
            LinkRow({ onOpen(kind.name) }, Modifier.testTag("area-kind-$index")) {
                Meter(
                    stringResource(R.string.x_x_3, kind.name, kind.sessions),
                    summary(kind),
                    kind.minutes / most,
                    Modifier.weight(1f),
                    KhepriTheme.colors.dayMove,
                )
            }
        }
    }
}

/** Time, distance, and pace or speed for one activity. */
@Composable
private fun summary(kind: ActivityShare): String =
    listOfNotNull(
            durationText(kind.minutes),
            if (kind.distanceKm > 0) kmText(kind.distanceKm) else null,
            kind.rate?.let { rateText(it) },
        )
        .joinToString(" · ")

@Composable
private fun Running(runs: RunTotals) {
    GroupedSection(
        Modifier.testTag("area-running"),
        header = stringResource(R.string.running),
        footer = stringResource(R.string.paces_are_per_kilometre_over_runs_of_at),
    ) {
        ValueRow(stringResource(R.string.runs), runs.count.toString())
        runs.distanceKm?.let { ValueRow(stringResource(R.string.distance), kmText(it)) }
        runs.longestKm?.let { ValueRow(stringResource(R.string.longest), kmText(it)) }
        runs.avgPaceSeconds?.let { ValueRow(stringResource(R.string.average_pace), paceText(it)) }
        runs.bestPaceSeconds?.let { ValueRow(stringResource(R.string.best_pace), paceText(it)) }
        runs.best5kSeconds?.let { ValueRow(stringResource(R.string.best_5k), clockText(it)) }
    }
}

@Composable
private fun Recent(sessions: List<CardioSession>, zone: ZoneId) {
    val locale = appLocale()
    GroupedSection(Modifier.testTag("area-recent"), header = stringResource(R.string.recent)) {
        sessions.forEach { session ->
            val amount = session.distanceKm?.let { kmText(it) } ?: durationText(session.minutes)
            val pace = session.paceSeconds?.let { paceText(it) }
            ValueRow(
                session.name,
                listOfNotNull(amount, pace).joinToString(" · "),
                note = shortWeekdayAndDate(session.at.atZone(zone).toLocalDate(), locale),
            )
        }
    }
}
