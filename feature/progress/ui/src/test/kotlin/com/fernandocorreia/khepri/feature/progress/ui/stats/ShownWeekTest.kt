package com.fernandocorreia.khepri.feature.progress.ui.stats

import com.fernandocorreia.khepri.feature.progress.ui.WEEKS
import com.fernandocorreia.khepri.feature.progress.ui.area.signed
import com.fernandocorreia.khepri.feature.progress.ui.balance
import java.util.Locale
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ShownWeekTest {
    private val balance = balance()

    @Test
    fun `the last finished week shows first, between its neighbours`() {
        val shown = balance.shownWeek(null)
        assertEquals(WEEKS[2], shown?.week?.weekStart)
        assertEquals(WeekName.LastFinished, shown?.name)
        assertEquals(WEEKS[1], shown?.previous)
        assertEquals(WEEKS[3], shown?.next)
    }

    @Test
    fun `the weeks end at the running one and at the first sent`() {
        val running = balance.shownWeek(WEEKS[3])
        assertEquals(WeekName.Running, running?.name)
        assertNull(running?.next)
        val first = balance.shownWeek(WEEKS[0])
        assertEquals(WeekName.Earlier, first?.name)
        assertNull(first?.previous)
    }

    @Test
    fun `a week no longer sent falls back to the default, and none sent is none`() {
        assertEquals(WEEKS[2], balance.shownWeek(WEEKS[0].minusWeeks(9))?.week?.weekStart)
        assertNull(balance.copy(weeks = emptyList()).shownWeek(null))
        val only = balance.copy(weeks = balance.weeks.takeLast(1)).shownWeek(null)
        assertEquals(WeekName.Running, only?.name)
    }

    @Test
    fun `one scale holds the longest bar of any week`() {
        assertEquals(9.0, balance.setsScale)
        assertEquals(1.0, balance.copy(weeks = emptyList()).setsScale)
    }

    @Test
    fun `a move carries its sign, and none once it rounds to nothing`() {
        assertEquals("+1.5", signed(1.5, Locale.ENGLISH))
        assertEquals("-0.5", signed(-0.5, Locale.ENGLISH))
        assertEquals("0", signed(-0.04, Locale.ENGLISH))
        assertEquals("0", signed(0.04, Locale.ENGLISH))
        assertEquals("+1,5", signed(1.5, Locale.forLanguageTag("pt-PT")))
    }
}
