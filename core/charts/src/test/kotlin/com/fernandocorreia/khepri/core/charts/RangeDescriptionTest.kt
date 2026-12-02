package com.fernandocorreia.khepri.core.charts

import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class RangeDescriptionTest {
    private val day = LocalDate.of(2026, 11, 26)

    @Test
    fun `the range reads low to high with the unit, in the language's numbers`() {
        val points = listOf(TrendPoint(day, 72.43), TrendPoint(day.plusDays(1), 71.2))
        assertEquals("71.2–72.4 kg", rangeDescription(points, "kg", Locale.UK))
        assertEquals("71,2–72,4 kg", rangeDescription(points, "kg", Locale.forLanguageTag("pt-PT")))
    }

    @Test
    fun `one value reads once, and no unit adds nothing`() {
        assertEquals("118", rangeDescription(listOf(TrendPoint(day, 118.0), TrendPoint(day, 118.0)), null, Locale.UK))
    }
}
