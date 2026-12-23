package com.fernandocorreia.khepri.feature.nutrition.ui.speak

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlanEdit
import com.fernandocorreia.khepri.feature.nutrition.domain.model.NewPortion
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanWrite
import com.fernandocorreia.khepri.feature.nutrition.domain.model.ReadMeal
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.MealReader
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.EditMealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.ReadMealText
import com.fernandocorreia.khepri.feature.nutrition.ui.FakeMealPlan
import com.fernandocorreia.khepri.feature.nutrition.ui.ModelTest
import com.fernandocorreia.khepri.feature.nutrition.ui.overage
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SpeakMealViewModelTest : ModelTest() {
    private val route = Sheet.SpeakMeal("weeks", "lunch")
    private val plans = FakeMealPlan()
    private val reader = FakeReader()
    private val saved = SavedStateHandle()
    private val model by lazy { open() }
    private val state
        get() = model.state.value

    private fun open() =
        SpeakMealViewModel(
                route,
                ReadMealText(reader),
                EditMealPlan(plans, immediateAccountWrites(), bus),
                navigator,
                saved,
            )
            .also { watch(it.state) }

    private fun send(vararg events: SpeakMealEvent) {
        events.forEach {
            model.onEvent(it)
            advance()
        }
    }

    private fun read() = send(SpeakMealEvent.Text(" chicken and rice "), SpeakMealEvent.Find)

    @Test
    fun `only a food with a single match is ticked`() {
        send(SpeakMealEvent.Text("  "), SpeakMealEvent.Find)
        assertEquals(emptyList<String>(), reader.asked)
        read()
        assertEquals(listOf("chicken and rice"), reader.asked)
        assertEquals(listOf(true, false, false), state.foods?.map { it.included })
        assertEquals(listOf("chicken"), state.kept.map { it.ingredientId })
        assertEquals(listOf("and a good chat"), state.unparsed)
    }

    @Test
    fun `choosing an ingredient ticks its row, and Add sends the kept rows in one batch`() {
        read()
        send(SpeakMealEvent.Include(1, true))
        assertEquals(1, state.kept.size)
        send(SpeakMealEvent.OpenChoices(1), SpeakMealEvent.Choose(1, "brown-rice"))
        assertNull(state.choosing)
        assertEquals(2, state.kept.size)
        send(SpeakMealEvent.Grams(0, 205), SpeakMealEvent.Add)
        val batch = listOf(NewPortion("chicken", 205.0), NewPortion("brown-rice", 157.5))
        assertEquals(listOf(MealPlanEdit.AddPortions("lunch", batch) to false), plans.edits)
        assertEquals(listOf<Route>(route), navigator.closed)
    }

    @Test
    fun `a refused batch keeps its rows and asks`() {
        read()
        plans.answers += Outcome.Ok(PlanWrite.Over(overage))
        send(SpeakMealEvent.Add)
        assertEquals(overage, state.edit.over)
        assertEquals(3, state.foods?.size)
        send(SpeakMealEvent.LeaveOut)
        plans.answers += Outcome.Err(offline)
        send(SpeakMealEvent.Add)
        assertEquals(offline, state.edit.error)
        assertTrue(state.canAdd)
        assertEquals(emptyList<Route>(), navigator.closed)
    }

    @Test
    fun `text that could not be read stays, with what was found before`() {
        read()
        reader.answer = Outcome.Err(offline)
        send(SpeakMealEvent.Text("two eggs"), SpeakMealEvent.Find)
        assertEquals(offline, state.error)
        assertEquals("two eggs", state.text)
        assertEquals(3, state.foods?.size)
        assertFalse(state.reading)
        assertEquals("two eggs", open().state.value.text)
    }

    @Test
    fun `grams heard out of bounds are brought within them`() {
        val heard = previewReadMeal.foods.first()
        assertEquals(1.0, SpokenFood(heard.copy(grams = 0.0)).grams)
        assertEquals(5000.0, SpokenFood(heard.copy(grams = 9000.0)).grams)
    }

    private class FakeReader : MealReader {
        val asked = mutableListOf<String>()
        var answer: Outcome<ReadMeal> = Outcome.Ok(previewReadMeal)

        override suspend fun read(text: String): Outcome<ReadMeal> {
            asked += text
            return answer
        }
    }
}
