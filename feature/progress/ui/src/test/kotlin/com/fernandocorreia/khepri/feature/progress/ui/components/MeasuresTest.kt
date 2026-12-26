package com.fernandocorreia.khepri.feature.progress.ui.components

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class MeasuresTest {
    @Test
    fun `a pace or a race time counts minutes, and hours only when there are any`() {
        assertEquals("5:48", clockText(348.2))
        assertEquals("6:00", clockText(359.6))
        assertEquals("26:12", clockText(1572.0))
        assertEquals("1:02:09", clockText(3729.0))
    }

    @Test
    fun `a chart reads its slots, and only its title when there are too many to listen to`() {
        assertEquals(
            "Water. Mon: 1.8, Wed: 2",
            spokenSeries("Water", listOf("Mon", "Tue", "Wed"), listOf("1.8", null, "2")),
        )
        assertEquals("Water", spokenSeries("Water", listOf("Mon"), listOf(null)))
        assertEquals("Water", spokenSeries("Water", List(32) { "d$it" }, List(32) { "1" }))
    }
}
