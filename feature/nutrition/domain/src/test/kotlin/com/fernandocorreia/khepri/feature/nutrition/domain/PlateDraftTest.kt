package com.fernandocorreia.khepri.feature.nutrition.domain

import com.fernandocorreia.khepri.core.model.MealEstimate
import com.fernandocorreia.khepri.core.model.PlanMacros
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlateDraft
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class PlateDraftTest {
    private val wine =
        MealEstimate.Food("Wine", 150.4, PlanMacros(125.0, proteinG = 0.0, carbG = 4.0, fatG = 0.0), alcoholG = 16.0)
    private val oil = MealEstimate.Food("Oil", 0.4, PlanMacros(3.6, proteinG = 0.0, carbG = 0.0, fatG = 0.4))
    private val draft =
        PlateDraft.of(
            MealEstimate(
                "Dinner",
                listOf(wine, oil),
                PlanMacros(128.6, 0.0, 4.0, 0.4),
                MealEstimate.Confidence.Low,
            ),
            "id",
        )

    @Test
    fun `an untouched plate goes back as it came`() {
        assertEquals(listOf("150", "1"), draft.lines.map { it.typed })
        assertEquals(listOf(wine, oil), draft.plate?.foods)
    }

    @Test
    fun `a food follows its weight, alcohol too, and the rest stays`() {
        val half = requireNotNull(draft.weigh(0, "75").plate).foods
        assertEquals(75.0, half.first().grams)
        assertEquals(125.0 * 75 / 150.4, half.first().macros.calories, 1e-9)
        assertEquals(16.0 * 75 / 150.4, requireNotNull(half.first().alcoholG), 1e-9)
        assertEquals(oil, half.last())
    }

    @Test
    fun `a plate without foods, or with a weight that is none, cannot be added`() {
        listOf("", "0", "2001", "a lot").forEach { assertNull(draft.weigh(0, it).plate, it) }
        assertNull(draft.without(0).without(1).plate)
        assertEquals(listOf(oil), draft.without(0).plate?.foods)
    }
}
