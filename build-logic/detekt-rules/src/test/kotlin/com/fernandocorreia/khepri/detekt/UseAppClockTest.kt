package com.fernandocorreia.khepri.detekt

import dev.detekt.api.Config
import dev.detekt.test.lint
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class UseAppClockTest {
    private val rule = UseAppClock(Config.empty)

    private fun findings(code: String) = rule.lint(code).size

    @Test
    fun `reports the device zone`() {
        assertEquals(1, findings("fun f() = java.time.ZoneId.systemDefault()"))
        assertEquals(1, findings("import java.time.ZoneId\nfun f() = ZoneId.systemDefault()"))
        assertEquals(1, findings("fun f() = java.util.TimeZone.getDefault()"))
        assertEquals(1, findings("fun f() = java.time.LocalDate.now(java.time.Clock.systemDefaultZone())"))
    }

    @Test
    fun `reports the device language`() {
        assertEquals(1, findings("import java.util.Locale\nfun f() = Locale.getDefault()"))
    }

    @Test
    fun `reports now without a clock`() {
        assertEquals(1, findings("import java.time.LocalDate\nfun f() = LocalDate.now()"))
        assertEquals(1, findings("import java.time.Instant\nfun f() = Instant.now()"))
    }

    @Test
    fun `accepts the injected clock and its zone`() {
        val code =
            """
            import java.time.Clock
            import java.time.LocalDate
            import java.time.Instant
            fun f(clock: Clock) = LocalDate.now(clock) to Instant.now(clock) to clock.zone
            """
                .trimIndent()
        assertEquals(0, findings(code))
    }

    @Test
    fun `accepts a fixed zone and locale`() {
        assertEquals(0, findings("fun f() = java.time.ZoneId.of(\"Europe/Lisbon\") to java.util.Locale.UK"))
    }
}
