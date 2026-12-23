package com.fernandocorreia.khepri.feature.nutrition.ui.root

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.navigation.AppDestination.Section
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.feature.nutrition.domain.model.NewIngredient
import com.fernandocorreia.khepri.feature.nutrition.ui.FakeNavigator
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class NutritionViewModelTest {
    @Test
    fun `the open part comes back, and Back closes the section`() {
        val saved = SavedStateHandle()
        val navigator = FakeNavigator()
        NutritionViewModel(navigator, saved).onEvent(NutritionEvent.Show(NutritionPart.Ingredients))
        val model = NutritionViewModel(navigator, saved)
        assertEquals(NutritionPart.Ingredients, model.part.value)
        model.onEvent(NutritionEvent.AddIngredient)
        model.onEvent(NutritionEvent.Back)
        assertEquals(listOf<Route>(Sheet.NewIngredient), navigator.pushed)
        assertEquals(listOf<Route>(Route.Section("nutrition")), navigator.closed)
    }
}
