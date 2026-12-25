package com.fernandocorreia.khepri.feature.reviews.ui.reports

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.LoadedPage
import com.fernandocorreia.khepri.feature.reviews.domain.model.ReportSummary
import com.fernandocorreia.khepri.feature.reviews.domain.usecase.LoadReports
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** iOS `ReportsScreen`. The archived reports are a list of their own, read once it is looked at. */
@HiltViewModel
class ReportsViewModel
@Inject
constructor(
    private val load: LoadReports,
    private val navigator: Navigator,
    private val clock: Clock,
    bus: DataChangeBus,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private inner class Shelf(private val archived: Boolean) {
        val held = MutableStateFlow<Cached<List<ReportSummary>>?>(null)
        val page = LoadedPage(held, ::read, clock, viewModelScope)

        private suspend fun read(): Outcome<Unit> =
            when (val answer = load(archived)) {
                is Outcome.Ok -> {
                    held.value = Cached(answer.value, clock.instant())
                    Outcome.Ok(Unit)
                }
                is Outcome.Err -> answer
            }
    }

    private val shelves = listOf(false, true).associateWith { Shelf(it) }
    private val archived = MutableStateFlow(saved[ARCHIVED] ?: false)
    private val shelf
        get() = shelves.getValue(archived.value)

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<ReportsUiState> =
        archived
            .flatMapLatest { archived ->
                shelves.getValue(archived).page.state.map { ReportsUiState(it, archived, clock.instant()) }
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                ReportsUiState(archived = archived.value, now = clock.instant()),
            )

    init {
        viewModelScope.launch {
            bus.reloads(DataScope.Reports).collect {
                shelves.values.filter { it.held.value != null }.forEach { it.page.reload() }
            }
        }
    }

    fun onEvent(event: ReportsEvent) {
        when (event) {
            is ReportsEvent.ShowArchived -> {
                saved[ARCHIVED] = event.archived
                archived.value = event.archived
            }
            is ReportsEvent.Open -> navigator.push(Route.Report(event.id))
            ReportsEvent.Refresh -> shelf.page.refresh()
            ReportsEvent.Back -> navigator.pop()
        }
    }

    private companion object {
        const val ARCHIVED = "reports-archived"
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
