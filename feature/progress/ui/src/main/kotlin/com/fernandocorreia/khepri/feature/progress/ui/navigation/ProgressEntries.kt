package com.fernandocorreia.khepri.feature.progress.ui.navigation

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.navigation.ui.screen
import com.fernandocorreia.khepri.feature.progress.ui.insights.InsightsScreen
import com.fernandocorreia.khepri.feature.progress.ui.insights.InsightsViewModel
import com.fernandocorreia.khepri.feature.progress.ui.lift.LiftStatsScreen
import com.fernandocorreia.khepri.feature.progress.ui.lift.LiftStatsViewModel
import com.fernandocorreia.khepri.feature.progress.ui.stats.TrainingStatsScreen
import com.fernandocorreia.khepri.feature.progress.ui.stats.TrainingStatsViewModel
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

/** Draws the Progress tab's root and the pages over it. Tests pass their own ViewModels. */
class ProgressEntries
internal constructor(
    private val insights: @Composable () -> InsightsViewModel,
    private val stats: @Composable () -> TrainingStatsViewModel,
    private val lift: @Composable (Route.LiftStats) -> LiftStatsViewModel,
) : EntryInstaller {
    @Inject
    constructor() :
        this(
            { hiltViewModel() },
            { hiltViewModel() },
            { route ->
                hiltViewModel<LiftStatsViewModel, LiftStatsViewModel.Factory>(creationCallback = { it.create(route) })
            },
        )

    override val roots: Map<AppTab, @Composable () -> Unit> =
        mapOf(AppTab.Progress to { InsightsScreen(viewModel = insights()) })

    override fun EntryProviderScope<Route>.install() {
        screen<Route.TrainingStats> { TrainingStatsScreen(viewModel = stats()) }
        screen<Route.LiftStats> { route -> LiftStatsScreen(viewModel = lift(route)) }
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class ProgressEntriesModule {
    @Binds @IntoSet abstract fun entries(entries: ProgressEntries): EntryInstaller
}
