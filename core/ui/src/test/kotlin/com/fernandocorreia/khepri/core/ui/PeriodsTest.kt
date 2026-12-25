package com.fernandocorreia.khepri.core.ui

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PeriodsTest {
    private val monday = LocalDate.of(2026, 9, 28)

    @Test
    fun `a week says a month once when both days are in it`() {
        assertEquals("Oct 5–11", daySpan(monday.plusWeeks(1), monday.plusDays(13), Locale.US).withoutSpaces())
        assertEquals("Sep 28–Oct 4", daySpan(monday, monday.plusDays(6), Locale.US).withoutSpaces())
    }

    @Test
    fun `the days are the ones given, whatever the phone's zone`() {
        val was = java.util.TimeZone.getDefault()
        try {
            for (zone in listOf("Pacific/Kiritimati", "Pacific/Honolulu")) {
                java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone(zone))
                assertTrue(daySpan(monday, monday.plusDays(6), Locale.US).run { "28" in this && "4" in this })
            }
        } finally {
            java.util.TimeZone.setDefault(was)
        }
    }

    @Test
    fun `a day in full starts with a capital`() {
        assertEquals("Monday, September 28, 2026", completeDate(monday, Locale.US))
        assertEquals("Segunda-feira, 28 de setembro de 2026", completeDate(monday, Locale.forLanguageTag("pt-PT")))
    }

    /** ICU puts thin spaces round the dash, and which ones differs by version. */
    private fun String.withoutSpaces() = replace(Regex("[\\s\\u2009\\u202f]*–[\\s\\u2009\\u202f]*"), "–")
}
