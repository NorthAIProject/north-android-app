package com.fernandocorreia.khepri.feature.today.ui.myday

import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.DeepLinkParser
import com.fernandocorreia.khepri.feature.today.domain.model.Day
import com.fernandocorreia.khepri.feature.today.domain.model.DayMarker
import com.fernandocorreia.khepri.feature.today.domain.model.TimelineEntry
import java.time.Instant

/** iOS `DayMath.Band`: the night's sleep, or a fast running to now when it has not ended. */
internal data class Band(val kind: BandKind, val start: Instant, val end: Instant, val open: Boolean) {
    fun covers(at: Instant): Boolean = !at.isBefore(start) && !at.isAfter(end)
}

internal enum class BandKind {
    Sleep,
    Fast,
}

/** iOS `DayMath.TimelineRow`, with the bands running at its time drawn in its gutter. */
internal data class TimelineRow(val id: String, val at: Instant, val kind: TimelineRowKind, val bands: List<Band>)

internal sealed interface TimelineRowKind {
    /**
     * [link] is the entry's href when this build maps it somewhere other than the Today tab this timeline is on (the
     * server sends `/app` for caffeine, supplements and fasts).
     */
    data class Entry(val entry: TimelineEntry, val link: String?) : TimelineRowKind

    /** [passed] as the server sent it, or, on today, once now has reached it. */
    data class Marker(val marker: DayMarker, val passed: Boolean) : TimelineRowKind

    data object Now : TimelineRowKind

    /** Where a band starts or ends. */
    data class BandEdge(val band: Band, val starts: Boolean) : TimelineRowKind
}

/** iOS `DayMath.bands`; an open fast runs to [now]. */
internal fun bands(day: Day, now: Instant): List<Band> = buildList {
    day.sleep?.let { sleep ->
        val start = sleep.start
        val end = sleep.end
        if (start != null && end != null && end.isAfter(start)) add(Band(BandKind.Sleep, start, end, open = false))
    }
    day.fast?.let { fast ->
        val end = fast.endedAt ?: now
        if (end.isAfter(fast.startedAt)) add(Band(BandKind.Fast, fast.startedAt, end, open = fast.endedAt == null))
    }
}

/**
 * iOS `DayMath.timeline`: entries, markers, the now line (today only) and the bands' edges in one list, latest first.
 * Rows at the same moment keep that order. The ids are iOS's (`e0`, `m0`, `now`, `b0s`, `b0e`). Pass the now the now
 * line is drawn at, so a rule dims as that line passes it.
 */
internal fun timelineRows(day: Day, now: Instant): List<TimelineRow> {
    val spans = bands(day, now)
    val rows = buildList {
        day.timeline.forEachIndexed { i, e -> add(Triple("e$i", e.at, TimelineRowKind.Entry(e, link(e)))) }
        day.markers.forEachIndexed { i, m ->
            add(Triple("m$i", m.at, TimelineRowKind.Marker(m, m.passed || (day.isToday && !m.at.isAfter(now)))))
        }
        if (day.isToday) add(Triple("now", now, TimelineRowKind.Now))
        spans.forEachIndexed { i, band ->
            add(Triple("b${i}s", band.start, TimelineRowKind.BandEdge(band, starts = true)))
            if (!band.open) add(Triple("b${i}e", band.end, TimelineRowKind.BandEdge(band, starts = false)))
        }
    }
    return rows
        .map { (id, at, kind) -> TimelineRow(id, at, kind, spans.filter { it.covers(at) }) }
        .sortedByDescending { it.at }
}

private fun link(entry: TimelineEntry): String? =
    entry.href?.takeIf { href ->
        DeepLinkParser.parse(href).let { it != null && it != AppDestination.Tab(AppTab.Today) }
    }
