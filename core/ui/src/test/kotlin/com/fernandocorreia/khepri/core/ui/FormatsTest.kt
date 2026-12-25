package com.fernandocorreia.khepri.core.ui

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FormatsTest {
    private val portuguese = Locale.forLanguageTag("pt-PT")

    @Test
    fun `a decimal shows only when there is one, halves away from zero`() {
        assertEquals("90", upToOneDecimal(90.0, Locale.US))
        assertEquals("90", upToOneDecimal(89.96, Locale.US))
        assertEquals("132.5", upToOneDecimal(132.5, Locale.US))
        assertEquals("0.3", upToOneDecimal(0.25, Locale.US))
        assertEquals("-0.3", upToOneDecimal(-0.25, Locale.US))
        assertEquals("1,250", upToOneDecimal(1250.0, Locale.US))
        assertEquals("132,5", upToOneDecimal(132.5, portuguese))
    }

    @Test
    fun `a small negative number is zero, not minus zero`() {
        assertEquals("0", upToOneDecimal(-0.04, Locale.US))
        assertEquals("0", upToOneDecimal(-0.0, Locale.US))
    }

    @Test
    fun `days and months follow the language`() {
        val day = LocalDate.of(2026, 10, 28)
        assertEquals("Oct 28", dayAndMonth(day, Locale.US))
        assertEquals("28 Oct", dayAndMonth(day, Locale.UK))
        assertEquals("28/10", dayAndMonth(day, portuguese))
        assertEquals("Oct 28, 2026", abbreviatedDate(day, Locale.US))
        assertEquals("October 28, 2026", longDate(day, Locale.US))
        assertEquals("November 2026", monthAndYear(YearMonth.of(2026, 11), Locale.US))
        assertEquals("Novembro de 2026", monthAndYear(YearMonth.of(2026, 11), portuguese))
    }
}
