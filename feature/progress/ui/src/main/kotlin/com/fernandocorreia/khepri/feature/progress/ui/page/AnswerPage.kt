package com.fernandocorreia.khepri.feature.progress.ui.page

import androidx.compose.runtime.Immutable
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.feature.progress.ui.block.BlockLoader
import com.fernandocorreia.khepri.feature.progress.ui.block.StatsBlock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

/** A pushed page that is one answer of the server's. */
@Immutable data class PageUiState<out T>(val answer: StatsBlock<T> = StatsBlock(), val pulling: Boolean = false)

sealed interface PageEvent {
    /** The page appeared. A load already running is joined. */
    data object Reload : PageEvent

    /** Pulled to refresh. */
    data object Refresh : PageEvent

    /** Try Again, with nothing shown. */
    data object Retry : PageEvent

    data object Back : PageEvent

    data class Open(val route: Route) : PageEvent
}

/** What the ViewModel of such a page is made of: [fetch] asks for the answer, and Back closes [route]. */
internal class AnswerPage<T>(
    scope: CoroutineScope,
    bus: DataChangeBus,
    private val navigator: Navigator,
    private val route: Route,
    fetch: suspend () -> Outcome<T>,
) {
    private val answer = BlockLoader(scope, fetch)
    private val loads = PageLoads(scope, bus) { listOf(answer) }

    val state: StateFlow<PageUiState<T>> =
        combine(answer.state, loads.pulling, ::PageUiState)
            .onStart { loads.load() }
            .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), PageUiState())

    fun onEvent(event: PageEvent) {
        when (event) {
            PageEvent.Reload -> loads.load()
            PageEvent.Refresh -> loads.pull()
            PageEvent.Retry -> answer.reload()
            PageEvent.Back -> navigator.close(route)
            is PageEvent.Open -> navigator.push(event.route)
        }
    }
}

/** How long a screen keeps its answers with nobody watching, as a rotation. */
internal const val STOP_TIMEOUT_MS = 5_000L
