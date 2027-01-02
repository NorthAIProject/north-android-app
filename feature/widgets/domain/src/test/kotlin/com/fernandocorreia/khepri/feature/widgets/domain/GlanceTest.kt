package com.fernandocorreia.khepri.feature.widgets.domain

import com.fernandocorreia.khepri.core.common.DayNumbers
import com.fernandocorreia.khepri.feature.widgets.domain.model.Glance
import java.time.LocalDate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class GlanceTest {
    private fun fraction(ml: Int, target: Int) =
        Glance(LocalDate.of(2026, 9, 23), DayNumbers(6, false, ml, target), null).waterFraction

    @Test
    fun `the glass is never more than full, and empty without a target`() {
        assertEquals(0.5f, fraction(1250, 2500))
        assertEquals(1f, fraction(4000, 2500))
        assertEquals(0f, fraction(4000, 0))
    }
}
