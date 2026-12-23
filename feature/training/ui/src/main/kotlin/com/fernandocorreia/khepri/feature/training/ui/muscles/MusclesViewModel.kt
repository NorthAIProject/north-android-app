package com.fernandocorreia.khepri.feature.training.ui.muscles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.feature.training.domain.model.MuscleHeat
import com.fernandocorreia.khepri.feature.training.domain.usecase.ObserveMuscles
import com.fernandocorreia.khepri.feature.training.domain.usecase.RefreshMuscles
import com.fernandocorreia.khepri.feature.training.ui.components.LoadedPage
import com.fernandocorreia.khepri.feature.training.ui.components.PageState
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed interface MusclesEvent {
    data class Open(val id: String) : MusclesEvent

    data object Refresh : MusclesEvent

    data object Back : MusclesEvent
}

/** iOS `MusclesScreen`: what the last week worked, and each muscle's exercises. */
@HiltViewModel
class MusclesViewModel
@Inject
constructor(
    observe: ObserveMuscles,
    refresh: RefreshMuscles,
    private val navigator: Navigator,
    clock: Clock,
    bus: DataChangeBus,
) : ViewModel() {
    private val page = LoadedPage(observe(), { refresh() }, clock, viewModelScope)
    val state: StateFlow<PageState<MuscleHeat>> = page.state

    init {
        viewModelScope.launch { bus.reloads(DataScope.Training).collect { page.reload() } }
    }

    fun onEvent(event: MusclesEvent) {
        when (event) {
            is MusclesEvent.Open -> navigator.push(Sheet.Muscle(event.id))
            MusclesEvent.Refresh -> page.refresh()
            MusclesEvent.Back -> navigator.close(Route.Muscles)
        }
    }
}
