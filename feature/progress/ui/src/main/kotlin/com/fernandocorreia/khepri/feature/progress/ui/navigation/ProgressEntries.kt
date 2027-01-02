package com.fernandocorreia.khepri.feature.progress.ui.navigation

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.navigation.ui.screen
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.progress.ui.activity.ActivityYearScreen
import com.fernandocorreia.khepri.feature.progress.ui.activity.ActivityYearViewModel
import com.fernandocorreia.khepri.feature.progress.ui.area.AreaScreen
import com.fernandocorreia.khepri.feature.progress.ui.area.AreaViewModel
import com.fernandocorreia.khepri.feature.progress.ui.areas.AreasByWeekScreen
import com.fernandocorreia.khepri.feature.progress.ui.areas.AreasByWeekViewModel
import com.fernandocorreia.khepri.feature.progress.ui.check.ProgressCheckScreen
import com.fernandocorreia.khepri.feature.progress.ui.check.ProgressCheckViewModel
import com.fernandocorreia.khepri.feature.progress.ui.check.form.NewCheckScreen
import com.fernandocorreia.khepri.feature.progress.ui.check.form.NewCheckViewModel
import com.fernandocorreia.khepri.feature.progress.ui.check.result.CheckResultScreen
import com.fernandocorreia.khepri.feature.progress.ui.check.result.CheckResultViewModel
import com.fernandocorreia.khepri.feature.progress.ui.check.trends.TrendsScreen
import com.fernandocorreia.khepri.feature.progress.ui.check.trends.TrendsViewModel
import com.fernandocorreia.khepri.feature.progress.ui.consistency.ConsistencyScreen
import com.fernandocorreia.khepri.feature.progress.ui.consistency.ConsistencyViewModel
import com.fernandocorreia.khepri.feature.progress.ui.fitness.FitnessScreen
import com.fernandocorreia.khepri.feature.progress.ui.fitness.FitnessViewModel
import com.fernandocorreia.khepri.feature.progress.ui.goals.GoalsScreen
import com.fernandocorreia.khepri.feature.progress.ui.goals.GoalsViewModel
import com.fernandocorreia.khepri.feature.progress.ui.goals.detail.GoalScreen
import com.fernandocorreia.khepri.feature.progress.ui.goals.detail.GoalViewModel
import com.fernandocorreia.khepri.feature.progress.ui.goals.form.GoalFormScreen
import com.fernandocorreia.khepri.feature.progress.ui.goals.form.GoalFormViewModel
import com.fernandocorreia.khepri.feature.progress.ui.goals.form.GoalNoteScreen
import com.fernandocorreia.khepri.feature.progress.ui.goals.form.GoalNoteViewModel
import com.fernandocorreia.khepri.feature.progress.ui.goals.form.MilestoneScreen
import com.fernandocorreia.khepri.feature.progress.ui.goals.form.MilestoneViewModel
import com.fernandocorreia.khepri.feature.progress.ui.horizon.HorizonScreen
import com.fernandocorreia.khepri.feature.progress.ui.horizon.HorizonViewModel
import com.fernandocorreia.khepri.feature.progress.ui.horizon.lift.HorizonLiftScreen
import com.fernandocorreia.khepri.feature.progress.ui.horizon.lift.HorizonLiftViewModel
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
    private val goals: GoalPages = GoalPages(),
    private val horizon: HorizonPages = HorizonPages(),
    private val checks: CheckPages = CheckPages(),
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

    override val sections: Map<String, @Composable () -> Unit> =
        mapOf(
            "goals" to { GoalsScreen(viewModel = goals.list()) },
            "progress-check" to { ProgressCheckScreen(viewModel = checks.list()) },
        )

    override fun EntryProviderScope<Route>.install() {
        screen<Route.TrainingStats> { TrainingStatsScreen(viewModel = stats()) }
        screen<Route.LiftStats> { route -> LiftStatsScreen(viewModel = lift(route)) }
        screen<Route.InsightsPage> { route -> AreaScreen(viewModel = pages.area(route)) }
        screen<Route.ActivityYear> { route -> ActivityYearScreen(route.name, viewModel = pages.activity(route)) }
        screen<Route.LiftedExercise> { route -> LiftedExerciseScreen(viewModel = pages.exercise(route)) }
        screen<Route.InsightMetric> { route -> MetricScreen(viewModel = pages.metric(route)) }
        screen<Route.InsightsAreas> { AreasByWeekScreen(viewModel = pages.areas()) }
        screen<Route.Fitness> { FitnessScreen(viewModel = pages.fitness()) }
        screen<Route.Consistency> { ConsistencyScreen(viewModel = pages.consistency()) }
        screen<Route.InsightsTimeline> { route -> TimelineScreen(viewModel = pages.timeline(route)) }
        screen<Sheet.Horizon>(sheetTitle = R.string.horizon) { HorizonScreen(viewModel = horizon.sheet()) }
        screen<Route.HorizonLift> { route -> HorizonLiftScreen(viewModel = horizon.lift(route)) }
        screen<Sheet.NewProgressCheck>(sheetTitle = R.string.progress_new_check) {
            NewCheckScreen(viewModel = checks.form())
        }
        screen<Route.ProgressCheckResult> { route -> CheckResultScreen(viewModel = checks.result(route)) }
        screen<Route.ProgressTrends> { TrendsScreen(viewModel = checks.trends()) }
        screen<Route.Goal> { route -> GoalScreen(viewModel = goals.goal(route)) }
        screen<Sheet.GoalForm>(sheetTitle = R.string.goal) { route -> GoalFormScreen(viewModel = goals.form(route)) }
        screen<Sheet.GoalNote>(sheetTitle = R.string.add_a_note) { route ->
            GoalNoteScreen(viewModel = goals.note(route))
        }
        screen<Sheet.EditMilestone>(sheetTitle = R.string.edit_milestone) { route ->
            MilestoneScreen(viewModel = goals.milestone(route))
        }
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
    val fitness: @Composable () -> FitnessViewModel = { hiltViewModel() },
    val timeline: @Composable (Route.InsightsTimeline) -> TimelineViewModel = { route ->
        hiltViewModel<TimelineViewModel, TimelineViewModel.Factory>(creationCallback = { it.create(route) })
    },
)

/** Where Horizon and a lift in it get their ViewModels. */
internal class HorizonPages(
    val sheet: @Composable () -> HorizonViewModel = { hiltViewModel() },
    val lift: @Composable (Route.HorizonLift) -> HorizonLiftViewModel = { route ->
        hiltViewModel<HorizonLiftViewModel, HorizonLiftViewModel.Factory>(creationCallback = { it.create(route) })
    },
)

/** Where Goals, what it opens and its forms get their ViewModels. */
internal class GoalPages(
    val list: @Composable () -> GoalsViewModel = { hiltViewModel() },
    val goal: @Composable (Route.Goal) -> GoalViewModel = { route ->
        hiltViewModel<GoalViewModel, GoalViewModel.Factory>(creationCallback = { it.create(route) })
    },
    val form: @Composable (Sheet.GoalForm) -> GoalFormViewModel = { route ->
        hiltViewModel<GoalFormViewModel, GoalFormViewModel.Factory>(creationCallback = { it.create(route) })
    },
    val note: @Composable (Sheet.GoalNote) -> GoalNoteViewModel = { route ->
        hiltViewModel<GoalNoteViewModel, GoalNoteViewModel.Factory>(creationCallback = { it.create(route) })
    },
    val milestone: @Composable (Sheet.EditMilestone) -> MilestoneViewModel = { route ->
        hiltViewModel<MilestoneViewModel, MilestoneViewModel.Factory>(creationCallback = { it.create(route) })
    },
)

/** Where the progress checks, a new one, and what they come to get their ViewModels. */
internal class CheckPages(
    val list: @Composable () -> ProgressCheckViewModel = { hiltViewModel() },
    val form: @Composable () -> NewCheckViewModel = { hiltViewModel() },
    val result: @Composable (Route.ProgressCheckResult) -> CheckResultViewModel = { route ->
        hiltViewModel<CheckResultViewModel, CheckResultViewModel.Factory>(creationCallback = { it.create(route) })
    },
    val trends: @Composable () -> TrendsViewModel = { hiltViewModel() },
)

@Module
@InstallIn(SingletonComponent::class)
internal abstract class ProgressEntriesModule {
    @Binds @IntoSet abstract fun entries(entries: ProgressEntries): EntryInstaller
}
