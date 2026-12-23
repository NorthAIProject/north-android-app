package com.fernandocorreia.khepri.feature.training.ui.navigation

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.navigation.ui.screen
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.training.ui.exercise.ExerciseScreen
import com.fernandocorreia.khepri.feature.training.ui.exercise.ExerciseViewModel
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

/** Draws training's screens, and the exercise sheet any feature opens with `AppDestination.Exercise`. */
class TrainingEntries internal constructor(private val exercise: @Composable (Sheet.Exercise) -> ExerciseViewModel) :
    EntryInstaller {
    @Inject
    constructor() :
        this({ route ->
            hiltViewModel<ExerciseViewModel, ExerciseViewModel.Factory>(creationCallback = { it.create(route) })
        })

    override fun EntryProviderScope<Route>.install() {
        screen<Sheet.Exercise>(sheetTitle = R.string.exercise) { ExerciseScreen(exercise(it)) }
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class TrainingEntriesModule {
    @Binds @IntoSet abstract fun entries(entries: TrainingEntries): EntryInstaller
}
