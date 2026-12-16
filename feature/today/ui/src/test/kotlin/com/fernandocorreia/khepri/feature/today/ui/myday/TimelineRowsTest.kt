package com.fernandocorreia.khepri.feature.today.ui.myday

import com.fernandocorreia.khepri.feature.today.domain.model.Day
import com.fernandocorreia.khepri.feature.today.domain.model.DayFast
import com.fernandocorreia.khepri.feature.today.domain.model.DayMarker
import com.fernandocorreia.khepri.feature.today.domain.model.DaySleep
import com.fernandocorreia.khepri.feature.today.domain.model.FastPhase
import com.fernandocorreia.khepri.feature.today.domain.model.TimelineEntry
import com.fernandocorreia.khepri.feature.today.domain.model.TrendKey
import com.fernandocorreia.khepri.feature.today.domain.model.TrendSample
import com.fernandocorreia.khepri.feature.today.ui.day
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** iOS `DayStoreTests`' timeline cases, with its day: now 2026-09-26 14:46 UTC, lunch an hour ago, water in an hour. */
class TimelineRowsTest {
    private val now = Instant.ofEpochSecond(1_790_444_760)

    private fun hour(offset: Long) = now.plus(Duration.ofHours(offset))

    private fun response(isToday: Boolean = true) =
        day(LocalDate.of(2026, 9, 26))
            .copy(
                isToday = isToday,
                now = now,
                timeline =
                    listOf(
                        TimelineEntry("food", hour(-1), "Lunch", "utensils", null, null),
                        TimelineEntry("hydration", hour(1), "Water", "droplet", null, null),
                    ),
                markers = listOf(DayMarker("kitchen_closes", "Kitchen closes", hour(5), passed = false)),
            )

    @Test
    fun `the timeline reads latest first with now and markers in place`() {
        assertEquals(listOf("m0", "e1", "now", "e0"), timelineRows(response(), now).map { it.id })
        assertTrue(timelineRows(response(isToday = false), now).none { it.id == "now" })
    }

    @Test
    fun `a running fast shades the rows it covers`() {
        val fasting = response().copy(fast = DayFast(hour(-2), 16, 120, FastPhase.Fasting, 0.125, endedAt = null))
        val rows = timelineRows(fasting, now)
        assertTrue(rows.any { it.id == "b0s" }, "the fast's start is a row")
        assertTrue(rows.none { it.id == "b0e" }, "a running fast has no end row")
        assertEquals(BandKind.Fast, rows.first { it.id == "e0" }.bands.first().kind, "lunch falls inside the fast")
        assertTrue(rows.first { it.id == "e1" }.bands.isEmpty(), "water an hour from now is after it")
    }

    @Test
    fun `a night's sleep and an ended fast each get a start and an end row`() {
        val sleep = DaySleep(420, "apple_health", hour(-15), hour(-8), quality = null)
        val fast = DayFast(hour(-20), 16, 600, FastPhase.Fed, 1.0, endedAt = hour(-4))
        val rows = timelineRows(response().copy(sleep = sleep, fast = fast), now)
        assertEquals(listOf("m0", "e1", "now", "e0", "b1e", "b0e", "b0s", "b1s"), rows.map { it.id })
        assertEquals(listOf(BandKind.Sleep, BandKind.Fast), rows.first { it.id == "b0e" }.bands.map { it.kind })
        assertTrue(rows.first { it.id == "e0" }.bands.isEmpty())
    }

    @Test
    fun `a sleep with no window, or a fast not yet started, draws no band`() {
        val sleep = DaySleep(420, "manual", start = null, end = null, quality = 3)
        val fast = DayFast(hour(1), 16, 0, FastPhase.Fed, 0.0, endedAt = null)
        assertEquals(emptyList<Band>(), bands(response().copy(sleep = sleep, fast = fast), now))
    }

    @Test
    fun `a rule dims once today's now reaches it, and keeps what the server said on any day`() {
        fun passed(day: Day, at: Instant) =
            timelineRows(day, at).map { it.kind }.filterIsInstance<TimelineRowKind.Marker>().single().passed
        assertFalse(passed(response(), now))
        assertTrue(passed(response(), hour(5)))
        assertFalse(passed(response(isToday = false), hour(6)))
        val told = response(isToday = false).let { it.copy(markers = it.markers.map { m -> m.copy(passed = true) }) }
        assertTrue(passed(told, now))
    }

    @Test
    fun `an entry links only where this build leads somewhere off the Today tab`() {
        val hrefs =
            listOf("/app/nutrition/log", "/app", "/app/today", "", null, "/app/unknown-place", "https://example.com")
        val day =
            response()
                .copy(
                    timeline = hrefs.map { TimelineEntry("food", hour(-1), "Lunch", "utensils", null, it) },
                    markers = emptyList(),
                )
        val links = timelineRows(day, now).mapNotNull { it.kind as? TimelineRowKind.Entry }.map { it.link }
        assertEquals(listOf("/app/nutrition/log", null, null, null, null, null, null), links)
    }

    @Test
    fun `readings keep every reading at its instant, and a daily series keeps its latest a day`() {
        val lisbon = ZoneId.of("Europe/Lisbon")
        val samples =
            listOf(
                TrendSample(Instant.parse("2026-11-25T21:00:00Z"), 72.6),
                TrendSample(Instant.parse("2026-11-25T07:00:00Z"), 72.9),
                TrendSample(Instant.parse("2026-11-26T07:00:00Z"), 72.1),
            )
        val weight = chartPoints(TrendKey.Weight, samples, lisbon)
        assertEquals(samples.map { it.at }.sorted(), weight.map { it.at })
        assertEquals(listOf(72.9, 72.6, 72.1), weight.map { it.value })
        assertEquals(listOf(72.6, 72.1), chartPoints(TrendKey.Sleep, samples, lisbon).map { it.value })
        assertEquals(
            listOf(72.9, 72.1),
            chartPoints(TrendKey.Caffeine, samples, ZoneOffset.ofHours(4)).map { it.value },
        )
    }
}
