package com.fernandocorreia.khepri.feature.training.ui.components

import java.util.Locale
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class WeekdaysTest {
    @Test
    fun `the server's names are translated, whatever their case, and one it made up is shown as it came`() {
        val portuguese = Locale.forLanguageTag("pt-PT")
        assertEquals("Segunda-feira", weekdayName("Monday", portuguese))
        assertEquals("Domingo", weekdayName(" sunday ", portuguese))
        assertEquals("Monday", weekdayName("Monday", Locale.ENGLISH))
        assertEquals("Rest day", weekdayName("Rest day", portuguese))
    }
}
