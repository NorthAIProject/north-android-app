package com.fernandocorreia.khepri.feature.progress.ui.navigation

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.navigation.ui.screen
import com.fernandocorreia.khepri.feature.progress.ui.activity.ActivityYearScreen
import com.fernandocorreia.khepri.feature.progress.ui.activity.ActivityYearViewModel
import com.fernandocorreia.khepri.feature.progress.ui.area.AreaScreen
import com.fernandocorreia.khepri.feature.progress.ui.area.AreaViewModel
import com.fernandocorreia.khepri.feature.progress.ui.areas.AreasByWeekScreen
import com.fernandocorreia.khepri.feature.progress.ui.areas.AreasByWeekViewModel
import com.fernandocorreia.khepri.feature.progress.ui.consistency.ConsistencyScreen
import com.fernandocorreia.khepri.feature.progress.ui.consistency.ConsistencyViewModel
import com.fernandocorreia.khepri.feature.progress.ui.insights.InsightsScreen
import com.fernandocorreia.khepri.feature.progress.ui.insights.InsightsViewModel
import com.fernandocorreia.khepri.feature.progress.ui.lift.LiftStatsScreen
import com.fernandocorreia.khepri.feature.progress.ui.lift.LiftStatsViewModel
import com.fernandocorreia.khepri.feature.progress.ui.lifted.LiftedExerciseScreen
import com.fernandocorreia.khepri.feature.progress.ui.lifted.LiftedExerciseViewModel
import com.fernandocorreia.khepri.feature.progress.ui.metric.MetricScreen
import com.fernandocorreia.khepri.feature.progress.ui.metric.MetricViewModel
import com.fernandocorreia.khepri.feature.progress.ui.stats.TrainingStatsScreen
import com.fernandocorreia.khepri.feature.progress.ui.stats.TrainingStatsViewModel
import com.fernandocorreia.khepri.feature.progress.ui.timeline.TimelineScreen
import com.fernandocorreia.khepri.feature.progress.ui.timeline.TimelineViewModel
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
    private val pages: InsightsPages,
) : EntryInstaller {
    @Inject
    constructor() :
        this(
            { hiltViewModel() },
            { hiltViewModel() },
            { route ->
                hiltViewModel<LiftStatsViewModel, LiftStatsViewModel.Factory>(creationCallback = { it.create(route) })
            },
            InsightsPages(),
        )

    override val roots: Map<AppTab, @Composable () -> Unit> =
        mapOf(AppTab.Progress to { InsightsScreen(viewModel = insights()) })

    override fun EntryProviderScope<Route>.install() {
        screen<Route.TrainingStats> { TrainingStatsScreen(viewModel = stats()) }
        screen<Route.LiftStats> { route -> LiftStatsScreen(viewModel = lift(route)) }
        screen<Route.InsightsPage> { route -> AreaScreen(viewModel = pages.area(route)) }
        screen<Route.ActivityYear> { route -> ActivityYearScreen(route.name, viewModel = pages.activity(route)) }
        screen<Route.LiftedExercise> { route -> LiftedExerciseScreen(viewModel = pages.exercise(route)) }
        screen<Route.InsightMetric> { route -> MetricScreen(viewModel = pages.metric(route)) }
        screen<Route.InsightsAreas> { AreasByWeekScreen(viewModel = pages.areas()) }
        screen<Route.Consistency> { ConsistencyScreen(viewModel = pages.consistency()) }
        screen<Route.InsightsTimeline> { route -> TimelineScreen(viewModel = pages.timeline(route)) }
    }
}

/** Where the pages Insights opens get their ViewModels. */
internal class InsightsPages(
    val area: @Composable (Route.InsightsPage) -> AreaViewModel = { route ->
        hiltViewModel<AreaViewModel, AreaViewModel.Factory>(creationCallback = { it.create(route) })
    },
    val activity: @Composable (Route.ActivityYear) -> ActivityYearViewModel = { route ->
        hiltViewModel<ActivityYearViewModel, ActivityYearViewModel.Factory>(creationCallback = { it.create(route) })
    },
    val exercise: @Composable (Route.LiftedExercise) -> LiftedExerciseViewModel = { route ->
        hiltViewModel<LiftedExerciseViewModel, LiftedExerciseViewModel.Factory>(creationCallback = { it.create(route) })
    },
    val metric: @Composable (Route.InsightMetric) -> MetricViewModel = { route ->
        hiltViewModel<MetricViewModel, MetricViewModel.Factory>(creationCallback = { it.create(route) })
    },
    val areas: @Composable () -> AreasByWeekViewModel = { hiltViewModel() },
    val consistency: @Composable () -> ConsistencyViewModel = { hiltViewModel() },
    val timeline: @Composable (Route.InsightsTimeline) -> TimelineViewModel = { route ->
        hiltViewModel<TimelineViewModel, TimelineViewModel.Factory>(creationCallback = { it.create(route) })
    },
)

@Module
@InstallIn(SingletonComponent::class)
internal abstract class ProgressEntriesModule {
    @Binds @IntoSet abstract fun entries(entries: ProgressEntries): EntryInstaller
}
