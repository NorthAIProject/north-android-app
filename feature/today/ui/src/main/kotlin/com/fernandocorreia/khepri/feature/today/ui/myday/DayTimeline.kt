package com.fernandocorreia.khepri.feature.today.ui.myday

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.clockTime
import com.fernandocorreia.khepri.feature.today.domain.model.Day
import java.time.Duration
import java.time.ZoneId

/**
 * iOS `DayTimeline`: the day latest first, with the day rules as dashed markers (dimmed once passed), a now line on
 * today, and the night's sleep and a fast as dashed stripes down the rows they cover. Each row is one accessibility
 * element; a logged moment whose link leads off the Today tab opens it through [onOpen], the others do nothing. Times
 * follow the app's language and the device's 24 h setting, in [zone], in a side column, or above each row from font
 * scale [STACKED_SCALE].
 */
@Composable
internal fun DayTimeline(day: Day, zone: ZoneId, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    val rows = remember(day) { timelineRows(day, day.now) }
    val formatter = clockTime(appLocale(), DateFormat.is24HourFormat(LocalContext.current))
    val times = rows.map { formatter.format(it.at.atZone(zone)) }
    val timeWidth = columnWidth(times, timelineTimeStyle())
    val stacked = LocalDensity.current.fontScale >= STACKED_SCALE
    SurfaceCard(modifier.testTag("day-timeline"), contentPadding = KhepriTheme.spacing.lg) {
        Eyebrow(stringResource(R.string.timeline), Modifier.padding(bottom = 8.dp).semantics { heading() })
        if (rows.isEmpty()) Quiet(stringResource(R.string.nothing_logged_on_this_day_yet))
        rows.forEachIndexed { i, row ->
            val link = (row.kind as? TimelineRowKind.Entry)?.link
            val action =
                if (link != null) {
                    Modifier.clip(RoundedCornerShape(KhepriTheme.radii.control)).clickable(role = Role.Button) {
                        onOpen(link)
                    }
                } else {
                    Modifier.semantics(mergeDescendants = true) {}
                }
            TimelineRowLayout(
                time = times[i],
                timeColor = if (row.kind == TimelineRowKind.Now) KhepriTheme.colors.dayNowText else muted(),
                timeWidth = timeWidth,
                stacked = stacked,
                bands = row.bands,
                modifier = action.testTag("timeline-row-${row.id}"),
            ) {
                RowContent(row, day)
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
                Modifier.padding(vertical = 6.dp).alpha(if (kind.passed) PASSED_ALPHA else 1f),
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
                color = bandTextColor(kind.band.kind),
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
private const val STACKED_SCALE = 1.5f

@Preview
@Composable
private fun DayTimelinePreview() {
    KhepriTheme { Column { DayTimeline(previewDay(), ZoneId.of("UTC"), onOpen = {}) } }
}
