package com.fernandocorreia.khepri.feature.settings.ui.notifications

import java.time.LocalTime
import java.util.Locale
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ClockTimeTest {
    @Test
    fun `a quiet-hours bound survives wire, picker and back`() {
        listOf("00:00", "07:05", "22:00", "23:59").forEach { wire ->
            assertEquals(wire, ClockTime.wire(ClockTime.clockTimeOf(wire)))
        }
    }

    @Test
    fun `a part that is missing or out of range reads as zero, as iOS does`() {
        assertEquals(LocalTime.MIDNIGHT, ClockTime.clockTimeOf(""))
        assertEquals(LocalTime.of(7, 0), ClockTime.clockTimeOf("7"))
        assertEquals(LocalTime.of(0, 30), ClockTime.clockTimeOf("25:30"))
        assertEquals(LocalTime.of(7, 0), ClockTime.clockTimeOf("07:61"))
        assertEquals(LocalTime.MIDNIGHT, ClockTime.clockTimeOf("ab:cd"))
    }

    @Test
    fun `the wire keeps Latin digits whatever the device's language`() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("ar-EG"))
            assertEquals("07:05", ClockTime.wire(LocalTime.of(7, 5)))
        } finally {
            Locale.setDefault(before)
        }
    }
}
