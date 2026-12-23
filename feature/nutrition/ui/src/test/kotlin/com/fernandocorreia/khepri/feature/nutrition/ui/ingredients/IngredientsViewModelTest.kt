package com.fernandocorreia.khepri.feature.nutrition.ui.ingredients

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PlanMacros
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.feature.nutrition.domain.model.NewIngredient
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.CreateIngredient
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.DeleteIngredient
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.SearchIngredients
import com.fernandocorreia.khepri.feature.nutrition.ui.FakeIngredients
import com.fernandocorreia.khepri.feature.nutrition.ui.ModelTest
import com.fernandocorreia.khepri.feature.nutrition.ui.components.IngredientSearch
import com.fernandocorreia.khepri.feature.nutrition.ui.log.previewFoods
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class IngredientsViewModelTest : ModelTest() {
    private val ingredients = FakeIngredients()

    @Test
    fun `a food added or deleted anywhere is looked for again`() {
        val model = IngredientsViewModel(SearchIngredients(ingredients), DeleteIngredient(ingredients, writes), bus)
        watch(model.state)
        model.onEvent(IngredientsEvent.Search("rye"))
        advance(IngredientSearch.PAUSE_MS)
        model.onEvent(IngredientsEvent.Delete("bread"))
        advance()
        assertEquals(listOf("bread"), ingredients.deleted)
        assertEquals(listOf("", "rye", "rye"), ingredients.searches)
        ingredients.write = Outcome.Err(offline)
        model.onEvent(IngredientsEvent.Delete("bread"))
        advance()
        assertEquals(offline, model.state.value.error)
        assertEquals(previewFoods, model.state.value.search.found)
    }

    @Test
    fun `a new food needs its name and calories, and the rest counts as none`() {
        val saved = SavedStateHandle()
        fun open() = NewIngredientViewModel(CreateIngredient(ingredients, writes), navigator, saved)
        open().run {
            onEvent(NewIngredientEvent.Name(" Rye bread "))
            assertFalse(state.value.canSave)
            onEvent(NewIngredientEvent.Calories(0.0))
            assertTrue(state.value.canSave)
            onEvent(NewIngredientEvent.Calories(250.0))
            onEvent(NewIngredientEvent.Fat(3.5))
        }
        // After process death.
        val model = open()
        assertEquals(NewIngredientUiState(" Rye bread ", calories = 250.0, fatG = 3.5), model.state.value)
        ingredients.write = Outcome.Err(offline)
        model.onEvent(NewIngredientEvent.Save)
        advance()
        assertEquals(offline, model.state.value.error)
        ingredients.write = Outcome.Ok(Unit)
        model.onEvent(NewIngredientEvent.Save)
        advance()
        assertEquals(NewIngredient("Rye bread", PlanMacros(250.0, 0.0, 0.0, 3.5)), ingredients.created.last())
        assertEquals(listOf<Route>(Sheet.NewIngredient), navigator.closed)
        assertEquals(listOf(DataScope.Nutrition), bus.emitted)
    }
}
