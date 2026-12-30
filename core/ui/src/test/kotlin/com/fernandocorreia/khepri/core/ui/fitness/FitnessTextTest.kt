package com.fernandocorreia.khepri.core.ui.fitness

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** The port of iOS `FitnessFormatTests`. */
@RunWith(AndroidJUnit4::class)
class FitnessTextTest {
    @Test
    fun `compact numbers read like the design`() {
        assertEquals("325", compactNumber(325.0, Locale.US))
        assertEquals("6.5k", compactNumber(6_512.0, Locale.US))
        assertEquals("10k", compactNumber(10_020.0, Locale.US))
        assertEquals("30.9k", compactNumber(30_940.0, Locale.US))
        assertEquals("6,5k", compactNumber(6_512.0, Locale.forLanguageTag("pt-PT")))
    }

    @Test
    fun `changes carry their sign`() {
        assertEquals("+2.8k", signedNumber(2_812.0, Locale.US))
        assertEquals("-1.6k", signedNumber(-1_630.0, Locale.US))
        assertEquals("+325", signedNumber(325.0, Locale.US))
        assertEquals("0", signedNumber(0.2, Locale.US))
    }
}
