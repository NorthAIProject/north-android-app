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
import com.fernandocorreia.khepri.feature.nutrition.ui.daytarget.DayTargetScreen
import com.fernandocorreia.khepri.feature.nutrition.ui.daytarget.DayTargetViewModel
import com.fernandocorreia.khepri.feature.nutrition.ui.goal.BodyAndGoalScreen
import com.fernandocorreia.khepri.feature.nutrition.ui.ingredients.NewIngredientScreen
import com.fernandocorreia.khepri.feature.nutrition.ui.log.LogFoodScreen
import com.fernandocorreia.khepri.feature.nutrition.ui.newplan.NewMealPlanScreen
import com.fernandocorreia.khepri.feature.nutrition.ui.plan.MealPlanScreen
import com.fernandocorreia.khepri.feature.nutrition.ui.plan.MealPlanViewModel
import com.fernandocorreia.khepri.feature.nutrition.ui.plansettings.PlanSettingsScreen
import com.fernandocorreia.khepri.feature.nutrition.ui.plansettings.PlanSettingsViewModel
import com.fernandocorreia.khepri.feature.nutrition.ui.portion.PortionScreen
import com.fernandocorreia.khepri.feature.nutrition.ui.portion.PortionViewModel
import com.fernandocorreia.khepri.feature.nutrition.ui.root.NutritionScreen
import com.fernandocorreia.khepri.feature.nutrition.ui.root.NutritionViewModel
import com.fernandocorreia.khepri.feature.nutrition.ui.scan.ScanMealScreen
import com.fernandocorreia.khepri.feature.nutrition.ui.speak.SpeakMealScreen
import com.fernandocorreia.khepri.feature.nutrition.ui.speak.SpeakMealViewModel
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

/** Draws More's Nutrition section, a meal plan and Body & Goal over it, and their sheets. */
class NutritionEntries @Inject constructor() : EntryInstaller {
    override val sections: Map<String, @Composable () -> Unit> =
        mapOf(NutritionViewModel.SECTION to { NutritionScreen(hiltViewModel()) })

    override fun EntryProviderScope<Route>.install() {
        screen<Route.MealPlan> { route ->
            MealPlanScreen(hiltViewModel<MealPlanViewModel, MealPlanViewModel.Factory> { it.create(route) })
        }
        screen<Route.BodyAndGoal> { BodyAndGoalScreen(hiltViewModel()) }
        screen<Sheet.NewMealPlan>(sheetTitle = R.string.new_meal_plan) { NewMealPlanScreen(hiltViewModel()) }
        screen<Sheet.MealPortion>(sheetTitle = R.string.add_ingredient) { route ->
            PortionScreen(hiltViewModel<PortionViewModel, PortionViewModel.Factory> { it.create(route) })
        }
        screen<Sheet.SpeakMeal>(sheetTitle = R.string.say_a_meal) { route ->
            SpeakMealScreen(hiltViewModel<SpeakMealViewModel, SpeakMealViewModel.Factory> { it.create(route) })
        }
        screen<Sheet.MealDayTarget>(sheetTitle = R.string.change_this_days_target) { route ->
            DayTargetScreen(hiltViewModel<DayTargetViewModel, DayTargetViewModel.Factory> { it.create(route) })
        }
        screen<Sheet.MealPlanSettings>(sheetTitle = R.string.plan_settings) { route ->
            PlanSettingsScreen(hiltViewModel<PlanSettingsViewModel, PlanSettingsViewModel.Factory> { it.create(route) })
        }
        screen<Sheet.LogFood>(sheetTitle = R.string.log_food) { LogFoodScreen(hiltViewModel()) }
        screen<Sheet.ScanMeal>(sheetTitle = R.string.scan_meal) { ScanMealScreen(hiltViewModel()) }
        screen<Sheet.NewIngredient>(sheetTitle = R.string.new_ingredient) { NewIngredientScreen(hiltViewModel()) }
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class NutritionEntriesModule {
    @Binds @IntoSet abstract fun entries(entries: NutritionEntries): EntryInstaller
}
