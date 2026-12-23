package com.fernandocorreia.khepri.feature.planimport.ui.navigation

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.navigation.ui.screen
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.planimport.ui.generate.MealBuildScreen
import com.fernandocorreia.khepri.feature.planimport.ui.sheet.PlanImportScreen
import com.fernandocorreia.khepri.feature.planimport.ui.sheet.PlanImportViewModel
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

/** Draws the import sheet, which any screen opens with `navigator.push(Sheet.PlanImport(kind))`, and Build with AI. */
class PlanImportEntries internal constructor(private val sheet: @Composable (Sheet.PlanImport) -> PlanImportViewModel) :
    EntryInstaller {
    /** Tests pass their own ViewModel. */
    @Inject
    constructor() :
        this({ route ->
            hiltViewModel<PlanImportViewModel, PlanImportViewModel.Factory>(creationCallback = { it.create(route) })
        })

    override fun EntryProviderScope<Route>.install() {
        screen<Sheet.PlanImport>(sheetTitle = R.string.import_plan) { PlanImportScreen(sheet(it)) }
        screen<Sheet.BuildMealPlan>(sheetTitle = R.string.build_meal_plan) { MealBuildScreen(hiltViewModel()) }
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class PlanImportEntriesModule {
    @Binds @IntoSet abstract fun entries(entries: PlanImportEntries): EntryInstaller
}
