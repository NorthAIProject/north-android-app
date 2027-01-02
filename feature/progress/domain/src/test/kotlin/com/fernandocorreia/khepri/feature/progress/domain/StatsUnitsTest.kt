package com.fernandocorreia.khepri.feature.progress.domain

import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.domain.model.length
import com.fernandocorreia.khepri.feature.progress.domain.model.weight
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class StatsUnitsTest {
    @Test
    fun `values convert by the response's units and are not rounded`() {
        assertEquals(82.55, StatsUnits.Metric.weight(82.55))
        assertEquals(181.99, StatsUnits.Imperial.weight(82.55), 0.01)
        assertEquals(84.5, StatsUnits.Metric.length(84.5))
        assertEquals(33.268, StatsUnits.Imperial.length(84.5), 0.001)
        assertEquals(-0.591, StatsUnits.Imperial.length(-1.5), 0.001)
    }
}
