package com.fernandocorreia.khepri.feature.planimport.domain

import com.fernandocorreia.khepri.feature.planimport.domain.model.IngredientChoice
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealDraft
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealEdit
import com.fernandocorreia.khepri.feature.planimport.domain.model.choice
import com.fernandocorreia.khepri.feature.planimport.domain.model.edited
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MealDraftTest {
    private fun MealDraft.lunch() = days[0].meals[0]

    private fun MealDraft.Meal.options() = alternatives.orEmpty()

    @Test
    fun `a refreshed draft keeps each row's id by its place`() {
        val first = mealDraft(listOf("Breakfast" to listOf(food("Oats"), food("Milk"))))
        val refreshed =
            mealDraft(
                    listOf("Breakfast" to listOf(food("Oats", 80.0), food("Milk"), food("Honey"))),
                    listOf("Lunch" to listOf(food("Rice"))),
                )
                .keepingIds(first)

        assertEquals(first.days[0].id, refreshed.days[0].id)
        assertEquals(first.lunch().id, refreshed.lunch().id)
        val old = first.lunch().foods.map { it.id }
        assertEquals(old, refreshed.lunch().foods.map { it.id }.take(2))
        assertEquals(80.0, refreshed.lunch().foods[0].grams)
        assertFalse(refreshed.lunch().foods[2].id in old)
        assertNotEquals(first.days[0].id, refreshed.days[1].id)
    }

    @Test
    fun `a refresh keeps the ids of the options and their foods`() {
        val shown = optionsDraft()
        assertEquals(shown, optionsDraft().keepingIds(shown))
    }

    @Test
    fun `names go in without asking for new totals`() {
        val draft = mealDraft(listOf("Breakfast" to listOf(food("Oats"))))
        val meal = MealEdit.MealName(draft.lunch().id, "First meal")
        val name = MealEdit.Name("Lean")
        val edited = draft.edited(meal).edited(name)
        assertEquals("Lean", edited.name)
        assertEquals("First meal", edited.lunch().name)
        assertEquals(draft.lunch().foods, edited.lunch().foods)
        assertFalse(meal.movesTotals || name.movesTotals)
        assertTrue(MealEdit.Grams("x", 1.0).movesTotals)
    }

    @Test
    fun `the last day cannot be removed`() {
        val one = mealDraft(listOf("Breakfast" to listOf(food("Oats"))))
        assertFalse(one.canRemoveDay)
        assertEquals(one, one.edited(MealEdit.RemoveDay(one.days[0].id)))
        val two = mealDraft(listOf("Breakfast" to listOf(food("Oats"))), listOf("Lunch" to listOf(food("Rice"))))
        assertTrue(two.canRemoveDay)
        assertEquals(listOf(two.days[1]), two.edited(MealEdit.RemoveDay(two.days[0].id)).days)
    }

    @Test
    fun `the file's advice is trimmed, and blank is none`() {
        assertEquals("Beber 2 L de água.\nSem açúcar.", optionsDraft().advice)
        assertNull(optionsDraft().copy(notes = " \n").advice)
        assertTrue(optionsDraft().isEveryDay)
    }

    @Test
    fun `an edit to an alternative changes only that food`() {
        val draft = optionsDraft()
        val cod = draft.lunch().options()[0].foods[0]
        val edited = draft.edited(MealEdit.Grams(cod.id, 200.0))
        assertEquals(cod.copy(grams = 200.0), edited.lunch().options()[0].foods[0])
        assertEquals(draft, edited.edited(MealEdit.Grams(cod.id, 250.0)))
    }

    @Test
    fun `emptying an alternative removes only that option`() {
        val draft = optionsDraft()
        val left = draft.edited(MealEdit.RemoveFood(draft.lunch().options()[0].foods[0].id)).lunch()
        assertEquals(listOf(draft.lunch().options()[1]), left.alternatives)
        assertEquals(draft.lunch().foods, left.foods)
    }

    @Test
    fun `emptying the first option promotes the next, and a meal with none left goes`() {
        var draft = optionsDraft()
        draft = draft.edited(MealEdit.RemoveFood(draft.lunch().foods[0].id))
        assertEquals(listOf("Cod"), draft.lunch().foods.map { it.food })
        assertEquals("Opção 2", draft.lunch().optionLabel)
        assertEquals(1, draft.lunch().alternatives?.size)

        draft = draft.edited(MealEdit.RemoveFood(draft.lunch().foods[0].id))
        assertNull(draft.lunch().optionLabel, "an unlabelled option leaves no label")
        draft.lunch().foods.forEach { draft = draft.edited(MealEdit.RemoveFood(it.id)) }
        assertEquals(listOf("Snack"), draft.days[0].meals.map { it.name })
    }

    @Test
    fun `a meal made optional and back is as the server sent it`() {
        val draft = optionsDraft()
        val optional = draft.edited(MealEdit.MealOptional(draft.lunch().id, true))
        assertTrue(optional.lunch().isOptional)
        assertEquals(draft, optional.edited(MealEdit.MealOptional(draft.lunch().id, false)))
    }

    @Test
    fun `an ingredient is a catalog one, the person's own or none`() {
        val draft = mealDraft(listOf("Breakfast" to listOf(food("Oats"))))
        val id = draft.lunch().foods[0].id
        fun after(choice: IngredientChoice) = draft.edited(MealEdit.Ingredient(id, choice)).lunch().foods[0]
        assertEquals("i1", after(IngredientChoice.Catalog("i1")).ingredientId)
        val mine = after(IngredientChoice.Mine)
        assertTrue(mine.saveAsMine && mine.ingredientId == null)
        listOf(IngredientChoice.None, IngredientChoice.Mine, IngredientChoice.Catalog("i1")).forEach {
            assertEquals(it, after(it).choice)
        }
    }

    @Test
    fun `the plan's settings go in`() {
        val draft = mealDraft(listOf("Breakfast" to listOf(food("Oats"))))
        val edited =
            listOf(
                    MealEdit.Mode(MealDraft.ADVANCED),
                    MealEdit.CarbType(MealDraft.CUSTOM),
                    MealEdit.CarbShare(35.5),
                    MealEdit.Weekday(draft.days[0].id, 0),
                )
                .fold(draft, MealDraft::edited)
        assertTrue(edited.isAdvanced)
        assertEquals("custom" to 35.5, edited.planType to edited.customCarbPct)
        assertEquals(0, edited.days[0].weekday)
    }
}
