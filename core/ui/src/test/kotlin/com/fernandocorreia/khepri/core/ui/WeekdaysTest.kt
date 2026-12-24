package com.fernandocorreia.khepri.core.ui

import java.time.DayOfWeek
import java.util.Locale
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class WeekdaysTest {
    @Test
    fun `a day's letter follows the language`() {
        val portuguese = Locale.forLanguageTag("pt-PT")
        assertEquals("STQQSSD", DayOfWeek.entries.joinToString("") { weekdayInitial(it, portuguese) })
        assertEquals("MTWTFSS", DayOfWeek.entries.joinToString("") { weekdayInitial(it, Locale.ENGLISH) })
    }

    @Test
    fun `a week starts where the language's calendars do, and the server counts from Sunday`() {
        val spanish = calendarWeek(Locale.forLanguageTag("es-ES"))
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 0), spanish.map(::daysFromSunday))
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 6), calendarWeek(Locale.US).map(::daysFromSunday))
        assertEquals("Sunday", weekdayName(daysFromSunday(DayOfWeek.SUNDAY), Locale.ENGLISH))
    }
}
