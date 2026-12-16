package com.fernandocorreia.khepri.feature.coach.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.ScreenAsk
import com.fernandocorreia.khepri.core.navigation.ui.ConsumeAsks
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.navigation.ui.screen
import com.fernandocorreia.khepri.feature.coach.ui.decisions.DecisionScreen
import com.fernandocorreia.khepri.feature.coach.ui.decisions.DecisionViewModel
import com.fernandocorreia.khepri.feature.coach.ui.decisions.DecisionsScreen
import com.fernandocorreia.khepri.feature.coach.ui.decisions.DecisionsViewModel
import com.fernandocorreia.khepri.feature.coach.ui.list.CoachScreen
import com.fernandocorreia.khepri.feature.coach.ui.list.CoachViewModel
import com.fernandocorreia.khepri.feature.coach.ui.memories.MemoriesScreen
import com.fernandocorreia.khepri.feature.coach.ui.memories.MemoriesViewModel
import com.fernandocorreia.khepri.feature.coach.ui.quick.CoachOrb
import com.fernandocorreia.khepri.feature.coach.ui.quick.Orb
import com.fernandocorreia.khepri.feature.coach.ui.quick.QuickCoachEvent
import com.fernandocorreia.khepri.feature.coach.ui.quick.QuickCoachHost
import com.fernandocorreia.khepri.feature.coach.ui.quick.QuickCoachViewModel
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
 * or a coach push). The orb over Today and the quick coach it opens share [quick]. [list] and [model] give each its
 * entry's ViewModel; tests pass their own.
 */
class CoachEntries
internal constructor(
    private val navigator: Navigator,
    private val list: @Composable () -> CoachViewModel,
    private val model: @Composable (conversationId: String) -> ThreadViewModel,
    private val quick: @Composable () -> QuickCoachViewModel,
    private val memories: @Composable () -> MemoriesViewModel = { hiltViewModel() },
    private val decisions: @Composable () -> DecisionsViewModel = { hiltViewModel() },
    private val decision: @Composable (id: String) -> DecisionViewModel = { id ->
        hiltViewModel<DecisionViewModel, DecisionViewModel.Factory>(creationCallback = { it.create(id) })
    },
) : EntryInstaller {
    @Inject
    constructor(
        navigator: Navigator
    ) : this(
        navigator,
        { hiltViewModel() },
        { id -> hiltViewModel<ThreadViewModel, ThreadViewModel.Factory>(creationCallback = { it.create(id) }) },
        { hiltViewModel() },
    )

    override val sections: Map<String, @Composable () -> Unit> =
        mapOf(
            "memories" to { MemoriesScreen(viewModel = memories()) },
            "decisions" to { DecisionsScreen(viewModel = decisions()) },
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

    override val floats: Map<AppTab, @Composable () -> Unit> =
        mapOf(
            AppTab.Today to
                {
                    val viewModel = quick()
                    val state by viewModel.state.collectAsStateWithLifecycle()
                    if (state.orb != Orb.Hidden) {
                        CoachOrb(
                            hint = state.orb == Orb.WithHint,
                            onTap = { navigator.open(AppDestination.Tab(AppTab.Coach)) },
                            onHold = { viewModel.onEvent(QuickCoachEvent.Open) },
                        )
                    }
                }
        )

    override val shell: @Composable (place: Route, content: @Composable () -> Unit) -> Unit = { place, content ->
        QuickCoachHost(
            quick(),
            place,
            onOpenChat = { navigator.open(AppDestination.Conversation(it)) },
            onExercise = { navigator.open(AppDestination.Exercise(it)) },
            content = content,
        )
    }

    override fun EntryProviderScope<Route>.install() {
        screen<Route.Decision> { route -> DecisionScreen(viewModel = decision(route.id)) }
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
