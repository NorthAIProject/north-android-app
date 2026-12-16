package com.fernandocorreia.khepri.feature.coach.domain

import com.fernandocorreia.khepri.feature.coach.domain.model.MemoryUse
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class MemoryUseTest {
    @Test
    fun `pinned is Always and excluded is Never`() {
        assertEquals(MemoryUse.Always, MemoryUse.of(pinned = true, excluded = false))
        assertEquals(MemoryUse.Never, MemoryUse.of(pinned = false, excluded = true))
        assertEquals(MemoryUse.WhenRelevant, MemoryUse.of(pinned = false, excluded = false))
    }
}
