package com.fernandocorreia.khepri.core.charts

import java.time.Duration
import java.time.Instant
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class RangeDescriptionTest {
    private val at = Instant.parse("2026-11-26T07:00:00Z")
    private val label = { low: String, high: String -> "Range $low to $high" }

    @Test
    fun `the range reads low to high with the unit, in the language's numbers`() {
        val points = listOf(TrendPoint(at, 72.43), TrendPoint(at.plus(Duration.ofHours(10)), 71.2))
        assertEquals("Range 71.2 to 72.4 kg", rangeDescription(points, "kg", Locale.UK, label))
        assertEquals("Range 71,2 to 72,4 kg", rangeDescription(points, "kg", Locale.forLanguageTag("pt-PT"), label))
    }

    @Test
    fun `one value reads once, and no unit adds nothing`() {
        val points = listOf(TrendPoint(at, 118.0), TrendPoint(at, 118.0))
        assertEquals("118", rangeDescription(points, null, Locale.UK, label))
        assertEquals("118 mmHg", rangeDescription(points, "mmHg", Locale.UK, label))
    }
}
