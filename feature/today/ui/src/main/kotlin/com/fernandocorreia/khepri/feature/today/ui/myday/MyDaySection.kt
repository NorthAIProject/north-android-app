package com.fernandocorreia.khepri.feature.today.ui.myday

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.description
import com.fernandocorreia.khepri.feature.today.domain.model.Day
import com.fernandocorreia.khepri.feature.today.domain.model.DayTrends
import com.fernandocorreia.khepri.feature.today.ui.today.TodayEvent
import java.time.ZoneId

/**
 * iOS `DayDashboard`, Phase 2 subset: the vitals strip, the eight cards two by two (one column from font scale
 * [ONE_COLUMN_SCALE]; side by side they share a row's height), the body card, the day's timeline and, once loaded with
 * anything in them, the trends. A card opens its sheet through [TodayEvent.OpenCard]; [sheet] draws the open one. While
 * the day loads a small placeholder shows; a day that failed says why, with Try Again. Trends that failed or have
 * nothing to show are left out, as iOS.
 */
@Composable
fun MyDaySection(
    day: Loadable<Day>,
    sheet: DaySheet,
    onEvent: (TodayEvent) -> Unit,
    modifier: Modifier = Modifier,
    trends: Loadable<DayTrends> = Loadable.Loading,
) {
    when (day) {
        Loadable.Loading ->
            Box(modifier.fillMaxWidth().padding(vertical = 24.dp).testTag("my-day-loading"), Alignment.Center) {
                CircularProgressIndicator(Modifier.size(24.dp), color = KhepriTheme.colors.signal, strokeWidth = 2.dp)
            }
        is Loadable.Failed ->
            Column(
                modifier.fillMaxWidth().testTag("my-day-failed"),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    day.error.description(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = KhepriTheme.colors.mutedForeground,
                )
                TextButton(onClick = { onEvent(TodayEvent.Refresh) }, modifier = Modifier.testTag("my-day-retry")) {
                    Text(stringResource(R.string.error_try_again), color = KhepriTheme.colors.signal)
                }
            }
        is Loadable.Content -> {
            MyDay(day.value, (trends as? Loadable.Content)?.value, sheet.zone, onEvent, modifier)
            DayCardDetailSheet(sheet.openCard, day.value, sheet, onEvent)
        }
    }
}

@Composable
private fun MyDay(
    day: Day,
    trends: DayTrends?,
    zone: ZoneId,
    onEvent: (TodayEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = KhepriTheme.spacing.md
    Column(modifier.testTag("my-day"), verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg)) {
        VitalsStrip(day)
        val columns = if (LocalDensity.current.fontScale >= ONE_COLUMN_SCALE) 1 else 2
        Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
            DayCardKind.entries.chunked(columns).forEach { row ->
                val equal = if (columns > 1) Modifier.height(IntrinsicSize.Max) else Modifier
                Row(equal, horizontalArrangement = Arrangement.spacedBy(spacing)) {
                    row.forEach { kind ->
                        DayCard(
                            kind,
                            meta = cardMeta(kind, day),
                            onClick = { onEvent(TodayEvent.OpenCard(kind)) },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        ) {
                            DayCardBody(kind, day)
                        }
                    }
                }
            }
        }
        BodyCard(
            day.body,
            onUpdate = { onEvent(TodayEvent.OpenBody) },
            onHorizon = { onEvent(TodayEvent.OpenLink(HORIZON)) },
        )
        DayTimeline(day, zone, onOpen = { onEvent(TodayEvent.OpenLink(it)) })
        if (trends != null && (trends.series.isNotEmpty() || trends.fasts.isNotEmpty())) TrendsSection(trends, zone)
    }
}

private const val ONE_COLUMN_SCALE = 1.5f

@Preview
@Composable
private fun MyDaySectionPreview() {
    KhepriTheme {
        MyDaySection(
            Loadable.Content(previewDay()),
            DaySheet(),
            onEvent = {},
            trends = Loadable.Content(previewTrends()),
        )
    }
}

private const val HORIZON = "/app/horizon"
