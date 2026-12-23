package com.fernandocorreia.khepri.core.common

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AccountZoneClockTest {
    @Test
    fun `today is the account's day once its zone is known`() {
        var zone: ZoneId? = null
        val phone = Clock.fixed(Instant.parse("2026-10-14T23:30:00Z"), ZoneOffset.UTC)
        val clock = AccountZoneClock(phone) { zone }
        assertEquals(LocalDate.of(2026, 10, 14), LocalDate.now(clock))
        zone = ZoneId.of("Asia/Tokyo")
        assertEquals(LocalDate.of(2026, 10, 15), LocalDate.now(clock))
        assertEquals(phone.instant(), clock.instant())
    }
}
