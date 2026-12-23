package com.fernandocorreia.khepri.feature.progress.domain

import com.fernandocorreia.khepri.feature.progress.domain.model.MonthSteps
import com.fernandocorreia.khepri.feature.progress.domain.usecase.StepMonth
import java.time.Clock
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** The web's `monthSteps` (`changes.ts`), with its values. */
class StepMonthTest {
    private fun at(instant: String, zone: ZoneId = ZoneOffset.UTC) =
        StepMonth(Clock.fixed(Instant.parse(instant), zone))

    private val december = at("2026-12-21T09:00:00Z")

    @Test
    fun `the current month has no next month`() {
        assertEquals(MonthSteps(YearMonth.of(2026, 11), next = null), december(YearMonth.of(2026, 12)))
    }

    @Test
    fun `an earlier month steps both ways, up to the current month`() {
        assertEquals(
            MonthSteps(YearMonth.of(2026, 10), YearMonth.of(2026, 12)),
            december(YearMonth.of(2026, 11)),
        )
        assertEquals(MonthSteps(YearMonth.of(2026, 9), YearMonth.of(2026, 11)), december(YearMonth.of(2026, 10)))
    }

    @Test
    fun `stepping crosses the year`() {
        val january = at("2027-01-10T09:00:00Z")
        assertEquals(MonthSteps(YearMonth.of(2026, 12), next = null), january(YearMonth.of(2027, 1)))
        assertEquals(MonthSteps(YearMonth.of(2026, 11), YearMonth.of(2027, 1)), january(YearMonth.of(2026, 12)))
    }

    @Test
    fun `a month ahead of the clock steps back to the current one`() {
        assertEquals(MonthSteps(YearMonth.of(2026, 12), next = null), december(YearMonth.of(2027, 3)))
    }

    @Test
    fun `the current month is the clock's zone's, not UTC's`() {
        val newYearInTokyo = at("2026-12-31T16:00:00Z", ZoneId.of("Asia/Tokyo"))
        val stillDecember = at("2026-12-31T16:00:00Z", ZoneId.of("America/Los_Angeles"))
        assertEquals(YearMonth.of(2027, 1), newYearInTokyo(YearMonth.of(2026, 12)).next)
        assertEquals(null, stillDecember(YearMonth.of(2026, 12)).next)
    }
}
