package com.fernandocorreia.khepri.feature.planimport.ui.navigation

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import com.fernandocorreia.khepri.core.model.PlanKind
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.navigation.ui.screen
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.planimport.ui.root.PlanRootScreen
import com.fernandocorreia.khepri.feature.planimport.ui.root.PlanRootViewModel
import com.fernandocorreia.khepri.feature.planimport.ui.sheet.PlanImportScreen
import com.fernandocorreia.khepri.feature.planimport.ui.sheet.PlanImportViewModel
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

/**
 * Draws the import sheet, which any screen opens with `navigator.push(Sheet.PlanImport(kind))`. Until their lanes are
 * built it also draws the Training tab's root and the Nutrition section: those lanes delete [roots], [sections] and the
 * `root` package here and register their own. Tests pass their own ViewModels.
 */
class PlanImportEntries
internal constructor(
    private val sheet: @Composable (Sheet.PlanImport) -> PlanImportViewModel,
    private val root: @Composable () -> PlanRootViewModel,
) : EntryInstaller {
    @Inject
    constructor() :
        this(
            { route ->
                hiltViewModel<PlanImportViewModel, PlanImportViewModel.Factory>(creationCallback = { it.create(route) })
            },
            { hiltViewModel() },
        )

    override fun EntryProviderScope<Route>.install() {
        screen<Sheet.PlanImport>(sheetTitle = R.string.import_plan) { PlanImportScreen(sheet(it)) }
    }

    override val roots: Map<AppTab, @Composable () -> Unit> =
        mapOf(AppTab.Training to { PlanRootScreen(PlanKind.Workout, root()) })

    override val sections: Map<String, @Composable () -> Unit> =
        mapOf(NUTRITION to { PlanRootScreen(PlanKind.Meal, root()) })

    private companion object {
        const val NUTRITION = "nutrition"
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class PlanImportEntriesModule {
    @Binds @IntoSet abstract fun entries(entries: PlanImportEntries): EntryInstaller
}
