package com.fernandocorreia.khepri.feature.coach.ui.navigation

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.navigation.ui.screen
import com.fernandocorreia.khepri.feature.coach.ui.thread.ThreadScreen
import com.fernandocorreia.khepri.feature.coach.ui.thread.ThreadViewModel
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

/**
 * Draws a coach thread, full screen over the Coach tab (`Route.CoachThread`, from the list or a coach push). [model]
 * gives each thread its entry's ViewModel; tests pass their own.
 */
class CoachEntries
internal constructor(
    private val navigator: Navigator,
    private val model: @Composable (conversationId: String) -> ThreadViewModel,
) : EntryInstaller {
    @Inject
    constructor(
        navigator: Navigator
    ) : this(
        navigator,
        { id -> hiltViewModel<ThreadViewModel, ThreadViewModel.Factory>(creationCallback = { it.create(id) }) },
    )

    override fun EntryProviderScope<Route>.install() {
        screen<Route.CoachThread> { route ->
            ThreadScreen(
                viewModel = model(route.conversationId),
                onBack = { navigator.close(route) },
                // The list opens the new one (Task 4); until then New chat goes back to it.
                onNew = { navigator.close(route) },
                onExercise = { slug -> navigator.open(AppDestination.Exercise(slug)) },
            )
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class CoachEntriesModule {
    @Binds @IntoSet abstract fun entries(entries: CoachEntries): EntryInstaller
}
