package com.fernandocorreia.khepri.feature.progress.ui.timeline

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.feature.progress.domain.model.Timeline
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadTimeline
import com.fernandocorreia.khepri.feature.progress.ui.block.BlockLoader
import com.fernandocorreia.khepri.feature.progress.ui.page.PageLoads
import com.fernandocorreia.khepri.feature.progress.ui.page.STOP_TIMEOUT_MS
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/** iOS `TimelinePage`: what was logged in the window Insights shows, all of it or one kind. */
@HiltViewModel(assistedFactory = TimelineViewModel.Factory::class)
class TimelineViewModel
@AssistedInject
constructor(
    @Assisted private val route: Route.InsightsTimeline,
    private val loadTimeline: LoadTimeline,
    private val navigator: Navigator,
    bus: DataChangeBus,
    clock: Clock,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val screen = MutableStateFlow(TimelineUiState(kind = saved[KIND], zone = clock.zone))
    private val timeline =
        BlockLoader(viewModelScope) {
            val kind = screen.value.kind
            val answer = loadTimeline(route.range, kind)
            if (answer is Outcome.Ok) screen.update { it.copy(filters = answer.value.filters) }
            if (kind == null || answer !is Outcome.Ok || answer.value.filters.any { it.kind == kind }) answer
            else everything()
        }
    private val loads = PageLoads(viewModelScope, bus) { listOf(timeline) }

    val state: StateFlow<TimelineUiState> =
        combine(screen, timeline.state, loads.pulling) { screen, timeline, pulling ->
                screen.copy(timeline = timeline, pulling = pulling)
            }
            .onStart { loads.load() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), screen.value)

    fun onEvent(event: TimelineEvent) {
        when (event) {
            TimelineEvent.Reload -> loads.load()
            TimelineEvent.Refresh -> loads.pull()
            TimelineEvent.Retry -> timeline.reload()
            TimelineEvent.Back -> navigator.close(route)
            is TimelineEvent.Choose -> screen.update { it.copy(isChoosing = event.open) }
            is TimelineEvent.PickKind -> pick(event.kind)
        }
    }

    /** The window holds no more of the kind picked, and the server offers it no longer. */
    private suspend fun everything(): Outcome<Timeline> {
        saved[KIND] = null
        screen.update { it.copy(kind = null) }
        return loadTimeline(route.range, null)
    }

    private fun pick(kind: String?) {
        screen.update { it.copy(isChoosing = false) }
        if (kind == screen.value.kind) return
        saved[KIND] = kind
        screen.update { it.copy(kind = kind) }
        timeline.replace()
    }

    @AssistedFactory
    interface Factory {
        fun create(route: Route.InsightsTimeline): TimelineViewModel
    }

    private companion object {
        const val KIND = "timeline-kind"
    }
}
