package com.fernandocorreia.khepri.feature.today.ui.myday

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.today.domain.model.Day
import com.fernandocorreia.khepri.feature.today.ui.components.clockTime
import java.time.Duration
import java.time.ZoneId

/**
 * iOS `DayTimeline`: the day latest first, with the day rules as dashed markers, a now line on today, and the night's
 * sleep and a fast as dashed stripes down the rows they cover. Each row is one accessibility element; a logged moment
 * with a link opens it through [onOpen], the others do nothing. Times follow the app's language and the device's 24 h
 * setting, in [zone].
 */
@Composable
internal fun DayTimeline(day: Day, zone: ZoneId, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    val rows = remember(day) { timelineRows(day, day.now) }
    val formatter = clockTime(dayLocale(), DateFormat.is24HourFormat(LocalContext.current))
    val times = rows.map { formatter.format(it.at.atZone(zone)) }
    val timeStyle = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum")
    val timeWidth = columnWidth(times, timeStyle)
    SurfaceCard(modifier.testTag("day-timeline"), contentPadding = KhepriTheme.spacing.lg) {
        Eyebrow(stringResource(R.string.timeline), Modifier.padding(bottom = 8.dp).semantics { heading() })
        if (rows.isEmpty()) Quiet(stringResource(R.string.nothing_logged_on_this_day_yet))
        rows.forEachIndexed { i, row ->
            val href = (row.kind as? TimelineRowKind.Entry)?.entry?.href?.takeIf { it.isNotBlank() }
            val action =
                if (href != null) {
                    Modifier.clip(RoundedCornerShape(KhepriTheme.radii.control)).clickable(role = Role.Button) {
                        onOpen(href)
                    }
                } else {
                    Modifier.semantics(mergeDescendants = true) {}
                }
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Min).then(action).testTag("timeline-row-${row.id}"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    times[i],
                    style = timeStyle,
                    color = if (row.kind == TimelineRowKind.Now) KhepriTheme.colors.dayNow else muted(),
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    modifier = Modifier.width(timeWidth),
                )
                BandGutter(row.bands, Modifier.fillMaxHeight())
                Box(Modifier.weight(1f)) { RowContent(row, day) }
            }
        }
    }
}

@Composable
private fun RowContent(row: TimelineRow, day: Day) {
    when (val kind = row.kind) {
        is TimelineRowKind.Entry -> EntryPill(kind.entry)
        is TimelineRowKind.Marker ->
            Row(
                Modifier.padding(vertical = 6.dp).alpha(if (kind.marker.passed) PASSED_ALPHA else 1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DashedLine(Modifier.weight(1f))
                Text(
                    kind.marker.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = muted(),
                )
            }
        TimelineRowKind.Now -> NowLine()
        is TimelineRowKind.BandEdge ->
            Text(
                bandLabel(kind.band, kind.starts, day),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = bandColor(kind.band.kind),
                modifier = Modifier.padding(vertical = 5.dp),
            )
    }
}

@Composable
private fun NowLine() {
    val now = KhepriTheme.colors.dayNow
    val label = stringResource(R.string.now)
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp).semantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(7.dp)) { drawCircle(now) }
        Canvas(Modifier.weight(1f).height(1.dp)) {
            drawLine(now, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), strokeWidth = size.height)
        }
    }
}

@Composable
private fun DashedLine(modifier: Modifier = Modifier) {
    val color = muted()
    Canvas(modifier.height(1.dp)) {
        val dash = 3.dp.toPx()
        drawLine(
            color,
            Offset(0f, size.height / 2),
            Offset(size.width, size.height / 2),
            strokeWidth = size.height,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)),
        )
    }
}

/** The bands running at a row's time: a dashed stripe each, so a fast or the night reads as one line down the rows. */
@Composable
private fun BandGutter(bands: List<Band>, modifier: Modifier = Modifier) {
    val colors = bands.map { bandColor(it.kind) }
    Row(modifier.width(8.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        colors.forEach { color ->
            Canvas(Modifier.width(2.dp).fillMaxHeight()) {
                drawLine(
                    color,
                    Offset(size.width / 2, 0f),
                    Offset(size.width / 2, size.height),
                    strokeWidth = size.width,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
                )
            }
        }
    }
}

@Composable
private fun bandLabel(band: Band, starts: Boolean, day: Day): String =
    when {
        band.kind == BandKind.Sleep && starts -> stringResource(R.string.fell_asleep)
        band.kind == BandKind.Sleep -> stringResource(R.string.woke_up)
        starts && band.open ->
            stringResource(
                R.string.fast_started_x_so_far,
                clock(Duration.between(band.start, day.now).toMinutes().toInt()),
            )
        starts -> stringResource(R.string.fast_started)
        else -> stringResource(R.string.fast_ended)
    }

@Composable private fun muted() = KhepriTheme.colors.mutedForeground

private const val PASSED_ALPHA = 0.5f

@Preview
@Composable
private fun DayTimelinePreview() {
    KhepriTheme { Column { DayTimeline(previewDay(), ZoneId.of("UTC"), onOpen = {}) } }
}
