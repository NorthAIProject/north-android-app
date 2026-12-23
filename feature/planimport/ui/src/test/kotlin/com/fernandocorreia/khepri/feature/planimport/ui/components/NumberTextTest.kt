package com.fernandocorreia.khepri.feature.planimport.ui.components

import java.util.Locale
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NumberTextTest {
    private val portuguese = Locale.forLanguageTag("pt-PT")

    @Test
    fun `a number is edited in the language's own mark, without grouping`() {
        assertEquals("1250.5", numberText(1250.5, Locale.ENGLISH))
        assertEquals("1250,5", numberText(1250.5, portuguese))
        assertEquals("150", numberText(150.0, portuguese))
        assertEquals("", numberText(null, portuguese))
    }

    @Test
    fun `either mark is read, once`() {
        assertEquals(12.5, typedNumber("12,5"))
        assertEquals(12.5, typedNumber("12.5"))
        assertEquals(12.0, typedNumber("12."))
        assertNull(typedNumber(""))
        assertNull(typedNumber(","))
        assertTrue(isNumberText("12,"))
        assertFalse(isNumberText("1.250,5"))
        assertFalse(isNumberText("-5"))
        assertFalse(isNumberText("123456789"))
    }

    @Test
    fun `weekdays count from Sunday`() {
        assertEquals("Sunday", weekdayName(0, Locale.ENGLISH))
        assertEquals("Saturday", weekdayName(6, Locale.ENGLISH))
        assertEquals("segunda-feira", weekdayName(1, portuguese))
    }
}
