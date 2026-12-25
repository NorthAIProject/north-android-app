package com.fernandocorreia.khepri.feature.progress.ui.horizon

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.SharedPictures
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.progress.domain.model.Horizon
import com.fernandocorreia.khepri.feature.progress.domain.model.WhatIf
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadHorizon
import com.fernandocorreia.khepri.feature.progress.ui.block.BlockLoader
import com.fernandocorreia.khepri.feature.progress.ui.page.PageLoads
import com.fernandocorreia.khepri.feature.progress.ui.page.STOP_TIMEOUT_MS
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * iOS `HorizonStore`: the forecast under a what-if, and the day looked at, which stays when the what-if changes. A
 * newer what-if replaces one still loading. One that fails leaves the forecast on screen and goes back to the what-if
 * that forecast answers; iOS keeps the new one lit over numbers that do not follow it.
 */
@HiltViewModel
class HorizonViewModel
@Inject
constructor(
    private val loadHorizon: LoadHorizon,
    private val navigator: Navigator,
    private val pictures: SharedPictures,
    bus: DataChangeBus,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val whatIf = MutableStateFlow(saved.whatIf())
    private val dayIndex = MutableStateFlow(saved.get<Int>(DAY) ?: 0)
    private val loading = MutableStateFlow(false)
    private val horizon = BlockLoader(viewModelScope, ::ask)
    private val loads = PageLoads(viewModelScope, bus) { listOf(horizon) }

    val state: StateFlow<HorizonUiState> =
        combine(horizon.state, whatIf, dayIndex, loading, ::HorizonUiState)
            .onStart { loads.load() }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                HorizonUiState(whatIf = whatIf.value, dayIndex = dayIndex.value),
            )

    private val shares = Channel<ShareHorizon>(Channel.BUFFERED)
    val effects: Flow<ShareHorizon> = shares.receiveAsFlow()

    fun onEvent(event: HorizonEvent) {
        val now = whatIf.value
        when (event) {
            is HorizonEvent.LookAt -> lookAt(event.index)
            is HorizonEvent.TakeWeeksOff ->
                change(now.copy(weeksOff = if (now.weeksOff == event.weeks) 0 else event.weeks))
            HorizonEvent.ToggleLighterWeek -> change(now.copy(lighterWeek = !now.lighterWeek))
            HorizonEvent.ToggleExtraSession -> change(now.copy(extraSession = !now.extraSession))
            HorizonEvent.PlainForecast -> change(WhatIf())
            is HorizonEvent.OpenLift -> navigator.push(Route.HorizonLift(event.lift.key, event.lift.name))
            HorizonEvent.Retry -> horizon.reload()
            is HorizonEvent.Share ->
                viewModelScope.launch { shares.send(ShareHorizon(event.picture?.let { pictures.keep(it) })) }
            HorizonEvent.Done -> navigator.close(Sheet.Horizon)
        }
    }

    /** Replaced while it runs, it is cancelled here, so [loading] stays the newer one's. */
    private suspend fun ask(): Outcome<Horizon> {
        loading.value = true
        val outcome = loadHorizon(whatIf.value)
        if (outcome is Outcome.Err) horizon.state.value.value?.let { want(it.whatIf) }
        loading.value = false
        return outcome
    }

    private fun change(wanted: WhatIf) {
        if (wanted == whatIf.value) return
        want(wanted)
        horizon.load(restart = true)
    }

    private fun want(wanted: WhatIf) {
        whatIf.value = wanted
        saved[WEEKS_OFF] = wanted.weeksOff
        saved[LIGHTER_WEEK] = wanted.lighterWeek
        saved[EXTRA_SESSION] = wanted.extraSession
    }

    private fun lookAt(index: Int) {
        dayIndex.value = index
        saved[DAY] = index
    }

    private companion object {
        const val WEEKS_OFF = "horizon-weeks-off"
        const val LIGHTER_WEEK = "horizon-lighter-week"
        const val EXTRA_SESSION = "horizon-extra-session"
        const val DAY = "horizon-day"

        fun SavedStateHandle.whatIf() =
            WhatIf(get<Int>(WEEKS_OFF) ?: 0, get<Boolean>(LIGHTER_WEEK) ?: false, get<Boolean>(EXTRA_SESSION) ?: false)
    }
}
