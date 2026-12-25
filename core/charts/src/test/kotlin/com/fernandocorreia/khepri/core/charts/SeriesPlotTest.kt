package com.fernandocorreia.khepri.core.charts

import org.junit.Assert.assertEquals
import org.junit.Test

class SeriesPlotTest {
    @Test
    fun `a missing value breaks the line`() {
        assertEquals(listOf(listOf(0, 1), listOf(3)), unbrokenRuns(listOf(4.0, 3.0, null, 5.0, null)))
        assertEquals(emptyList<List<Int>>(), unbrokenRuns(listOf(null, null)))
        assertEquals(listOf(listOf(0, 1, 2)), unbrokenRuns(listOf(1.0, 2.0, 3.0)))
    }

    @Test
    fun `at most five labels, the first always there`() {
        assertEquals(listOf(0, 1, 2, 3, 4), labelledSlots(count = 5, labels = 5))
        assertEquals(listOf(0, 2, 4, 6), labelledSlots(count = 7, labels = 5))
        assertEquals(listOf(0, 6, 12, 18, 24), labelledSlots(count = 30, labels = 5))
        assertEquals(emptyList<Int>(), labelledSlots(count = 0, labels = 5))
    }

    @Test
    fun `a reversed scale puts the smallest value on top`() {
        val scale = ValueScale(300.0, 400.0, 50.0)

        assertEquals(1f, heightShare(400.0, scale, reversed = false))
        assertEquals(0f, heightShare(400.0, scale, reversed = true))
        assertEquals(1f, heightShare(300.0, scale, reversed = true))
        assertEquals(0.25f, heightShare(325.0, scale, reversed = false))
    }

    @Test
    fun `a value outside its scale stays on the plot`() {
        val scale = ValueScale(1.0, 5.0, 1.0)

        assertEquals(1f, heightShare(9.0, scale, reversed = false))
        assertEquals(0f, heightShare(0.0, scale, reversed = false))
    }

    @Test
    fun `bars start at zero and make room for the band and the target`() {
        val series = listOf(ChartSeries("Steps", listOf(4.0, null, 7.0)))

        assertEquals(ValueScale(0.0, 10.0, 5.0), barScale(series, band = null, target = null, ticks = 3))
        assertEquals(ValueScale(0.0, 15.0, 5.0), barScale(series, ValueBand(6.0, 12.0), target = null, ticks = 3))
        assertEquals(ValueScale(0.0, 10.0, 5.0), barScale(series, band = null, target = 8.0, ticks = 3))
    }

    @Test
    fun `slices share the ring in order and an empty one takes none of it`() {
        assertEquals(
            listOf(0f to 270f, 270f to 0f, 270f to 90f),
            sweeps(listOf(3.0, 0.0, 1.0)),
        )
        assertEquals(emptyList<Pair<Float, Float>>(), sweeps(listOf(0.0, 0.0)))
    }
}
