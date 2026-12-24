package com.fernandocorreia.khepri.feature.wellbeing.ui.care

import java.util.Locale
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class WeekSectionTest {
    @Test
    fun `the server's day is named in the reader's language, and one it made up as it came`() {
        assertEquals("Seg", dayName("Mon", Locale.forLanguageTag("pt-PT")))
        assertEquals("Dom", dayName("Sun", Locale.forLanguageTag("es")))
        assertEquals("Wed", dayName("Wed", Locale.ENGLISH))
        assertEquals("Today", dayName("Today", Locale.ENGLISH))
    }
}
