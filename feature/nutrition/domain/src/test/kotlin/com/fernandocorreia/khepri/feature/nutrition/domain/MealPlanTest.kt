package com.fernandocorreia.khepri.feature.nutrition.domain

import com.fernandocorreia.khepri.core.model.PlanMacros
import com.fernandocorreia.khepri.feature.nutrition.domain.model.CarbTypes
import com.fernandocorreia.khepri.feature.nutrition.domain.model.DayStatus
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealOption
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlanEdit
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanDay
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanMeal
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanMode
import com.fernandocorreia.khepri.feature.nutrition.domain.model.addOption
import com.fernandocorreia.khepri.feature.nutrition.domain.model.toAdvanced
import com.fernandocorreia.khepri.feature.nutrition.domain.model.toEasy
import com.fernandocorreia.khepri.feature.nutrition.domain.model.withSettings
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** iOS `MealPlanTests`, the part that needs no server. */
class MealPlanTest {
    private val none = PlanMacros(0.0, 0.0, 0.0, 0.0)
    private val left = PlanMacros(calories = 1560.0, proteinG = 150.0, carbG = 30.0, fatG = 70.0)
    private val breakfast = PlanMeal("Breakfast", listOf(option("breakfast", 1, 40.0)))
    private val lunch =
        PlanMeal(
            "Almoço",
            listOf(
                option("chicken", 1, 165.0, "Opção 1"),
                option("fish", 2, 206.0, "Opção 2"),
                option("tofu", 3, 165.0),
            ),
        )
    private val monday =
        PlanDay("monday", weekday = 1, listOf(breakfast, lunch), status = DayStatus(left, none, left, none))
    private val tuesday =
        PlanDay(
            "tuesday",
            weekday = 2,
            listOf(breakfast, lunch).map { meal ->
                meal.copy(options = meal.options.map { it.copy(id = "t-${it.id}") })
            },
        )
    private val plan =
        MealPlan("plan", "Week", "Mine", "low_carb", PlanMode.Advanced, listOf(monday, tuesday), customCarbPct = null)

    private fun option(id: String, place: Int, calories: Double, label: String? = null) =
        MealOption(id, place, calories, emptyList(), label)

    @Test
    fun `the preview subtracts the portion from what the day has left`() {
        val oats = PlanMacros(calories = 380.0, proteinG = 13.0, carbG = 68.0, fatG = 7.0)
        // 50 g of oats is 34 g of carbs: 4 g past what is left.
        val after = requireNotNull(monday.remainingAfter(oats, 50.0))
        assertEquals(-4.0, after.carbG)
        assertEquals(143.5, after.proteinG)
        assertNull(tuesday.remainingAfter(oats, 50.0))
    }

    @Test
    fun `the log list offers only today's options, each by its own id`() {
        val meals = plan.loggableMeals(today = 1)
        assertEquals(listOf("breakfast", "chicken", "fish", "tofu"), meals.map { it.id })
        assertEquals(listOf(null, "Opção 1", "Opção 2", null), meals.map { it.option?.label })
        assertEquals(listOf(null, 1, 2, 3), meals.map { it.option?.place })
        assertTrue(meals.all { it.weekday == null && it.plan == "Week" })
        assertEquals(206.0, meals[2].calories)
    }

    @Test
    fun `a plan with no day for today offers every day by weekday`() {
        val meals = plan.loggableMeals(today = 0)
        assertEquals(listOf(1, 1, 1, 1, 2, 2, 2, 2), meals.map { it.weekday })
        assertTrue(meals.takeLast(4).all { it.id.startsWith("t-") })
        assertEquals("Almoço", meals.last().meal)
    }

    @Test
    fun `an alternative is found but never counts toward its day`() {
        assertEquals("monday", plan.dayCounting("chicken")?.id)
        assertNull(plan.dayCounting("fish"))
        assertTrue(plan.isAlternative("fish"))
        assertFalse(plan.isAlternative("chicken"))
        assertFalse(plan.isAlternative("breakfast"))
    }

    @Test
    fun `switching to easy confirms the reset and drops a custom share`() {
        val custom = plan.copy(carbType = CarbTypes.CUSTOM, customCarbPct = 40.0)
        assertEquals(
            MealPlanEdit.Settings("Week", "Mine", "mid_carb", PlanMode.Easy, confirmReset = true),
            custom.toEasy(CarbTypes.MID),
        )
    }

    @Test
    fun `switching to advanced keeps the name and the carbs`() {
        assertEquals(
            MealPlanEdit.Settings("Week", "Mine", "low_carb", PlanMode.Advanced),
            plan.copy(mode = PlanMode.Easy).toAdvanced(),
        )
    }

    @Test
    fun `settings keep the mode, and send a share only for custom carbs`() {
        assertEquals(
            MealPlanEdit.Settings("Autumn", "Mine", "high_carb", PlanMode.Advanced),
            plan.withSettings(" Autumn ", "high_carb", 40.0),
        )
        assertEquals(
            MealPlanEdit.Settings("Autumn", "Mine", "custom", PlanMode.Advanced, 40.0),
            plan.withSettings("Autumn", "custom", 40.0),
        )
    }

    @Test
    fun `an option's label is trimmed, and a blank one is none`() {
        assertEquals(MealPlanEdit.AddOption("m", "Peixe"), addOption("m", "  Peixe "))
        assertEquals(MealPlanEdit.AddOption("m", null), addOption("m", "   "))
    }

    @Test
    fun `the free weekdays are Monday first`() {
        assertEquals(listOf(3, 4, 5, 6, 0), plan.freeWeekdays)
    }
}
