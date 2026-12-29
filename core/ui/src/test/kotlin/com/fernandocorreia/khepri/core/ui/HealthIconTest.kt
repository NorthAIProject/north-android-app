package com.fernandocorreia.khepri.core.ui

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class HealthIconTest {
    @Test
    fun `an unknown key still gets an icon`() {
        assertEquals(R.drawable.ic_health, healthIcon("grip-strength"))
        assertEquals(R.drawable.ic_steps, healthIcon("steps"))
    }
}
