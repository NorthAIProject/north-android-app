package com.fernandocorreia.khepri.feature.nutrition.ui.navigation

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.navigation.ui.screen
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.nutrition.domain.model.NewIngredient
import com.fernandocorreia.khepri.feature.nutrition.ui.ingredients.NewIngredientScreen
import com.fernandocorreia.khepri.feature.nutrition.ui.log.LogFoodScreen
import com.fernandocorreia.khepri.feature.nutrition.ui.root.NutritionScreen
import com.fernandocorreia.khepri.feature.nutrition.ui.root.NutritionViewModel
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

/** Draws More's Nutrition section and its sheets. */
class NutritionEntries @Inject constructor() : EntryInstaller {
    override val sections: Map<String, @Composable () -> Unit> =
        mapOf(NutritionViewModel.SECTION to { NutritionScreen(hiltViewModel()) })

    override fun EntryProviderScope<Route>.install() {
        screen<Sheet.LogFood>(sheetTitle = R.string.log_food) { LogFoodScreen(hiltViewModel()) }
        screen<Sheet.NewIngredient>(sheetTitle = R.string.new_ingredient) { NewIngredientScreen(hiltViewModel()) }
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class NutritionEntriesModule {
    @Binds @IntoSet abstract fun entries(entries: NutritionEntries): EntryInstaller
}
