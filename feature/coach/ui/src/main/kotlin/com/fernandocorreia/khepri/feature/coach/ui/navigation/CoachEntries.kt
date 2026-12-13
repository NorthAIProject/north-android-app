package com.fernandocorreia.khepri.feature.coach.ui.navigation

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.ScreenAsk
import com.fernandocorreia.khepri.core.navigation.ui.ConsumeAsks
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.navigation.ui.screen
import com.fernandocorreia.khepri.feature.coach.ui.list.CoachScreen
import com.fernandocorreia.khepri.feature.coach.ui.list.CoachViewModel
import com.fernandocorreia.khepri.feature.coach.ui.thread.ThreadEvent
import com.fernandocorreia.khepri.feature.coach.ui.thread.ThreadScreen
import com.fernandocorreia.khepri.feature.coach.ui.thread.ThreadViewModel
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

/**
 * Draws the Coach tab's root, the conversations, and a thread full screen over it (`Route.CoachThread`, from the list
 * or a coach push). [list] and [model] give each its entry's ViewModel; tests pass their own.
 */
class CoachEntries
internal constructor(
    private val navigator: Navigator,
    private val list: @Composable () -> CoachViewModel,
    private val model: @Composable (conversationId: String) -> ThreadViewModel,
) : EntryInstaller {
    @Inject
    constructor(
        navigator: Navigator
    ) : this(
        navigator,
        { hiltViewModel() },
        { id -> hiltViewModel<ThreadViewModel, ThreadViewModel.Factory>(creationCallback = { it.create(id) }) },
    )

    override val roots: Map<AppTab, @Composable () -> Unit> =
        mapOf(
            AppTab.Coach to
                {
                    CoachScreen(
                        viewModel = list(),
                        onOpen = { id, draft -> navigator.open(AppDestination.Conversation(id, draft)) },
                        onReviewSharing = { navigator.open(AppDestination.Settings) },
                    )
                }
        )

    override fun EntryProviderScope<Route>.install() {
        screen<Route.CoachThread> { route ->
            val viewModel = model(route.conversationId)
            ConsumeAsks(
                pick = { (it as? ScreenAsk.ThreadDraft)?.takeIf { ask -> ask.conversationId == route.conversationId } }
            ) {
                viewModel.onEvent(ThreadEvent.ComposerChanged(it.draft))
            }
            ThreadScreen(
                viewModel = viewModel,
                onBack = { navigator.close(route) },
                onOpen = { id -> navigator.open(AppDestination.Conversation(id)) },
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
