package com.fernandocorreia.khepri.feature.reviews.ui.reports.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.LoadedPage
import com.fernandocorreia.khepri.core.ui.markdown.markdownDocument
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.reviews.domain.model.Report
import com.fernandocorreia.khepri.feature.reviews.domain.usecase.ArchiveReport
import com.fernandocorreia.khepri.feature.reviews.domain.usecase.LoadReport
import com.fernandocorreia.khepri.feature.reviews.domain.usecase.RateReport
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** iOS `ReportDetailView`, which waits for the server before it shows a rating. Here it shows at once. */
@HiltViewModel(assistedFactory = ReportViewModel.Factory::class)
class ReportViewModel
@AssistedInject
constructor(
    @Assisted private val route: Route.Report,
    private val load: LoadReport,
    private val rate: RateReport,
    private val archive: ArchiveReport,
    private val navigator: Navigator,
    private val clock: Clock,
) : ViewModel() {
    private val held = MutableStateFlow<Cached<ReadableReport>?>(null)

    /** Grows with each rating answered: a read that began before one still has the old rating. */
    private var ratings = 0
    private val page = LoadedPage(held, ::read, clock, viewModelScope)
    private val own = MutableStateFlow(ReportUiState())
    val state: StateFlow<ReportUiState> =
        combine(own, page.state) { own, page -> own.copy(page = page, now = clock.instant()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ReportUiState())

    fun onEvent(event: ReportEvent) {
        when (event) {
            is ReportEvent.Rate -> rate(event.helpful)
            ReportEvent.Archive -> archive()
            ReportEvent.Refresh -> {
                own.update { it.copy(error = null) }
                page.refresh()
            }
            ReportEvent.Back -> navigator.close(route)
        }
    }

    private suspend fun read(): Outcome<Unit> {
        val before = ratings
        return when (val answer = load(route.id)) {
            is Outcome.Ok -> {
                if (before == ratings) hold(answer.value)
                Outcome.Ok(Unit)
            }
            is Outcome.Err -> answer
        }
    }

    private fun hold(report: Report) {
        held.value = Cached(ReadableReport(report, markdownDocument(report.body)), clock.instant())
    }

    private fun rate(helpful: Boolean) {
        val report = held.value?.value?.report ?: return
        if (own.value.rating != null) return
        val wanted = helpful.takeIf { report.helpful != it }
        own.update { it.copy(rating = ReportUiState.Rating(wanted), error = null) }
        viewModelScope.launch {
            val answer = rate(route.id, wanted)
            if (answer is Outcome.Ok) {
                ratings++
                hold(answer.value)
            }
            own.update { it.copy(rating = null, error = (answer as? Outcome.Err)?.error?.shown()) }
        }
    }

    /** The page closes once the report is put away, and stays with the reason when it is not. */
    private fun archive() {
        if (own.value.archiving) return
        own.update { it.copy(archiving = true, error = null) }
        viewModelScope.launch {
            when (val answer = archive(route.id)) {
                is Outcome.Ok -> navigator.close(route)
                is Outcome.Err -> own.update { it.copy(archiving = false, error = answer.error.shown()) }
            }
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(route: Route.Report): ReportViewModel
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
