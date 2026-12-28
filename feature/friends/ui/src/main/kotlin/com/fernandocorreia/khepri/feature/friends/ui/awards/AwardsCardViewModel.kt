package com.fernandocorreia.khepri.feature.friends.ui.awards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.LivePage
import com.fernandocorreia.khepri.feature.friends.domain.model.Awards
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadOwnAwards
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** iOS `AwardsCard`. Null until your awards are read: the card then only leads to them. */
@HiltViewModel
class AwardsCardViewModel
@Inject
constructor(load: LoadOwnAwards, private val navigator: Navigator, clock: Clock, bus: DataChangeBus) : ViewModel() {
    private val page = LivePage(clock, viewModelScope) { load() }
    val state: StateFlow<Awards?> =
        page.state.map { page.value }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    init {
        // Whatever is written can earn a badge.
        viewModelScope.launch { bus.reloads(*DataScope.entries.toTypedArray()).collect { page.reload() } }
    }

    fun open() = navigator.push(ownAwards(page.value?.handle))

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

/** Your own profile, which shows your awards as others see them; without a [handle] there is none. */
internal fun ownAwards(handle: String?): Route = handle?.let(Route::Profile) ?: Route.Section("awards")
