package com.fernandocorreia.khepri.feature.progress.ui.check.result

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.AccountUnits
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.LivePage
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.domain.usecase.DeleteProgressCheck
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadProgressChecks
import com.fernandocorreia.khepri.feature.progress.ui.check.FrameSize
import com.fernandocorreia.khepri.feature.progress.ui.check.KeptPhotos
import com.fernandocorreia.khepri.feature.progress.ui.check.ShownPhotos
import com.fernandocorreia.khepri.feature.progress.ui.page.STOP_TIMEOUT_MS
import com.fernandocorreia.khepri.feature.progress.ui.page.know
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
import kotlinx.coroutines.launch

/** One check by its id, out of all of them: there is no call for a single one. */
@HiltViewModel(assistedFactory = CheckResultViewModel.Factory::class)
class CheckResultViewModel
@AssistedInject
constructor(
    @Assisted private val route: Route.ProgressCheckResult,
    private val load: LoadProgressChecks,
    private val delete: DeleteProgressCheck,
    kept: KeptPhotos,
    units: AccountUnits,
    private val navigator: Navigator,
    clock: Clock,
    bus: DataChangeBus,
) : ViewModel() {
    private val page = LivePage(clock, viewModelScope, ::read)
    private val photos = ShownPhotos(kept, FrameSize.Form, viewModelScope)
    private val own = MutableStateFlow(CheckResultUiState())
    val state: StateFlow<CheckResultUiState> =
        combine(own, page.state, photos.photos, photos.gate, units.imperial) { own, page, photos, gate, imperial ->
                val units = if (imperial == true) StatsUnits.Imperial else StatsUnits.Metric
                own.copy(page = page, photos = photos, gate = gate, units = units)
            }
            .onStart { viewModelScope.launch { units.know() } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), CheckResultUiState())

    init {
        viewModelScope.launch {
            bus.reloads(DataScope.Profile).collect { if (!own.value.isDeleting) page.reload() }
        }
    }

    fun onEvent(event: CheckResultEvent) {
        when (event) {
            CheckResultEvent.Refresh -> page.refresh()
            is CheckResultEvent.Unlocked -> photos.answered(event.done)
            is CheckResultEvent.AskCoach -> navigator.open(AppDestination.AskCoach(event.draft))
            CheckResultEvent.OpenBodyAndGoal -> navigator.push(Route.BodyAndGoal)
            is CheckResultEvent.AskToDelete -> own.update { it.copy(isAsking = event.open) }
            CheckResultEvent.Delete -> deleteIt()
            CheckResultEvent.Back -> navigator.close(route)
        }
    }

    private suspend fun read(): Outcome<ShownCheck> =
        when (val answer = load.all()) {
            is Outcome.Err -> answer
            is Outcome.Ok -> {
                val checks = answer.value.checks
                val at = checks.indexOfFirst { it.id == route.id }
                if (at < 0) {
                    // Deleted somewhere else: there is nothing to come back to.
                    navigator.close(route)
                    Outcome.Err(AppError.NotFound(null))
                } else {
                    photos.refresh(checks[at].photos.values)
                    photos.ask(checks[at].photos.values)
                    Outcome.Ok(ShownCheck(checks[at], checks.getOrNull(at + 1)))
                }
            }
        }

    private fun deleteIt() {
        if (own.value.isDeleting) return
        own.update { it.copy(isAsking = false, isDeleting = true, error = null) }
        viewModelScope.launch {
            when (val answer = delete(route.id)) {
                is Outcome.Ok -> navigator.close(route)
                is Outcome.Err -> own.update { it.copy(isDeleting = false, error = answer.error.shown()) }
            }
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(route: Route.ProgressCheckResult): CheckResultViewModel
    }
}
