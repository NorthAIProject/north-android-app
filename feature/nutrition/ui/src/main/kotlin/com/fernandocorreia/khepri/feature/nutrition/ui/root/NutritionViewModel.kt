package com.fernandocorreia.khepri.feature.nutrition.ui.root

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.fernandocorreia.khepri.core.navigation.AppDestination.Section
import com.fernandocorreia.khepri.core.navigation.AppTab.Today
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.feature.nutrition.domain.model.NewIngredient
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

enum class NutritionPart {
    Today,
    Plans,
    Ingredients,
}

sealed interface NutritionEvent {
    data class Show(val part: NutritionPart) : NutritionEvent

    data object AddIngredient : NutritionEvent

    data object Back : NutritionEvent
}

/** Which part of Nutrition is open. It comes back after process death; the parts load for themselves. */
@HiltViewModel
class NutritionViewModel @Inject constructor(private val navigator: Navigator, private val saved: SavedStateHandle) :
    ViewModel() {
    val part: StateFlow<NutritionPart> = saved.getStateFlow(PART, NutritionPart.Today)

    fun onEvent(event: NutritionEvent) {
        when (event) {
            is NutritionEvent.Show -> saved[PART] = event.part
            NutritionEvent.AddIngredient -> navigator.push(Sheet.NewIngredient)
            NutritionEvent.Back -> navigator.close(Route.Section(SECTION))
        }
    }

    internal companion object {
        /** More's section by its web name. */
        const val SECTION = "nutrition"
        private const val PART = "part"
    }
}
