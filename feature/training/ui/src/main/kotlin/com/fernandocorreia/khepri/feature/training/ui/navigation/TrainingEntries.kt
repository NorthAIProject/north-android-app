package com.fernandocorreia.khepri.feature.training.ui.navigation

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.navigation.ui.screen
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.training.ui.exercise.ExerciseScreen
import com.fernandocorreia.khepri.feature.training.ui.exercise.ExerciseViewModel
import com.fernandocorreia.khepri.feature.training.ui.root.TrainingScreen
import com.fernandocorreia.khepri.feature.training.ui.root.TrainingViewModel
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

/**
 * Draws the Training tab and the exercise sheet any feature opens with `AppDestination.Exercise`. Tests pass their own
 * ViewModels.
 */
class TrainingEntries
internal constructor(
    private val root: @Composable () -> TrainingViewModel,
    private val exercise: @Composable (Sheet.Exercise) -> ExerciseViewModel,
) : EntryInstaller {
    @Inject
    constructor() :
        this(
            { hiltViewModel() },
            { route ->
                hiltViewModel<ExerciseViewModel, ExerciseViewModel.Factory>(creationCallback = { it.create(route) })
            },
        )

    override val roots: Map<AppTab, @Composable () -> Unit> = mapOf(AppTab.Training to { TrainingScreen(root()) })

    override fun EntryProviderScope<Route>.install() {
        screen<Sheet.Exercise>(sheetTitle = R.string.exercise) { ExerciseScreen(exercise(it)) }
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class TrainingEntriesModule {
    @Binds @IntoSet abstract fun entries(entries: TrainingEntries): EntryInstaller
}
