package com.fernandocorreia.khepri.core.charts

import androidx.compose.ui.graphics.Color
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class ChartScalesTest {
    @Test
    fun `a line's axis leaves room around its values and lands on round numbers`() {
        assertEquals(ValueScale(130.0, 145.0, 5.0), spanScale(listOf(135.8, 140.0), ticks = 4))
        assertEquals(ValueScale(78.0, 84.0, 2.0), spanScale(listOf(79.7, 82.06), ticks = 4))
    }

    @Test
    fun `a flat line and a single value sit inside an axis instead of filling it`() {
        assertEquals(ValueScale(88.0, 92.0, 1.0), spanScale(listOf(90.0, 90.0, 90.0), ticks = 4))
        assertEquals(ValueScale(132.0, 140.0, 2.0), spanScale(listOf(135.8), ticks = 4))
    }

    @Test
    fun `values that are never negative keep an axis that is never negative, and zeros have an axis`() {
        assertEquals(ValueScale(0.0, 0.5, 0.5), spanScale(listOf(0.0, 0.0), ticks = 2))
        assertEquals(ValueScale(0.0, 2.0, 1.0), spanScale(listOf(0.2, 1.0), ticks = 2))
        assertEquals(ValueScale(-2.0, 1.0, 1.0), spanScale(listOf(-1.5, 0.4), ticks = 4))
        assertEquals(ValueScale(0.0, 2.0, 1.0), spanScale(emptyList(), ticks = 2))
    }

    @Test
    fun `a bar axis starts at zero and reaches the largest value in whole steps`() {
        assertEquals(ValueScale(0.0, 20.0, 10.0), zeroScale(17.0, ticks = 3))
        assertEquals(ValueScale(0.0, 15.0, 5.0), zeroScale(13.5, ticks = 3))
        assertEquals(ValueScale(0.0, 3.0, 1.0), zeroScale(3.0, ticks = 3))
        assertEquals(ValueScale(0.0, 200.0, 100.0), zeroScale(140.0, ticks = 2))
        assertEquals(ValueScale(0.0, 1.0, 1.0), zeroScale(0.0, ticks = 3))
        assertEquals(ValueScale(0.0, 1.0, 1.0), zeroScale(0.4, ticks = 3))
    }

    @Test
    fun `steps are 1, 2 or 5 times a power of ten`() {
        assertEquals(
            listOf(1.0, 2.0, 5.0, 5.0, 10.0, 0.5, 0.02, 200.0),
            listOf(1.0, 1.2, 2.6, 5.0, 5.1, 0.35, 0.011, 130.0).map(::roundStep),
        )
        assertEquals(1.0, roundStep(0.0), 0.0)
    }

    @Test
    fun `at most the asked number of weeks keep a label, counted back from the running week`() {
        assertEquals(listOf(0), labelledWeeks(1, labels = 4))
        assertEquals(listOf(1, 3), labelledWeeks(4, labels = 4))
        assertEquals(listOf(0, 2, 4), labelledWeeks(5, labels = 4))
        assertEquals(listOf(1, 3, 5, 7), labelledWeeks(8, labels = 4))
        assertEquals(listOf(2, 5, 8, 11), labelledWeeks(12, labels = 4))
        assertEquals(listOf(4, 11, 18, 25), labelledWeeks(26, labels = 4))
        assertEquals(listOf(12, 25), labelledWeeks(26, labels = 2))
        assertEquals(listOf(3, 7), labelledWeeks(8, labels = 2))
        assertEquals(emptyList<Int>(), labelledWeeks(0, labels = 4))
    }

    @Test
    fun `date labels are spread over the days drawn`() {
        assertEquals(14, dayLabelSpacing(28.0, labels = 3))
        assertEquals(28, dayLabelSpacing(28.0, labels = 2))
        assertEquals(2, dayLabelSpacing(5.0, labels = 3))
        assertEquals(1, dayLabelSpacing(1.0, labels = 3))
        assertEquals(182, dayLabelSpacing(364.0, labels = 3))
    }

    @Test
    fun `a single day gets a day either side, and a span keeps its own ends`() {
        val day = LocalDate.of(2026, 10, 23)
        val epoch = day.toEpochDay().toDouble()
        assertEquals(DaySpan(epoch - 1, epoch + 1, lone = true), DaySpan.of(listOf(day, day)))
        assertEquals(DaySpan(epoch, epoch + 2, lone = false), DaySpan.of(listOf(day.plusDays(2), day)))
    }

    @Test
    fun `a fixed axis ends on a whole step, so its top line says where it stands`() {
        assertEquals(ValueScale(1.0, 5.0, 1.0), (1.0..5.0).inSteps(ticks = 4))
        val scale = (0.55..0.80).inSteps(ticks = 4)
        assertEquals(0.1, scale.step, 1e-9)
        assertEquals(0.85, scale.max, 1e-9)
    }

    @Test
    fun `a series with no values beside one with some takes no room`() {
        val series = listOf(ChartSeries("a", emptyList(), Color.Red), ChartSeries("b", listOf(4.0), Color.Blue))
        assertEquals(4.0, barScale(series, band = null, target = null, ticks = 2).max, 0.0)
    }
}
