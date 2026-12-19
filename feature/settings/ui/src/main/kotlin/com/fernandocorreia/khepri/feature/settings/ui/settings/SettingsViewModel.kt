package com.fernandocorreia.khepri.feature.settings.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.AppVersion
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.SignOutAction
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.tour.GuidedTour
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadProfile
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Settings' root: the account line, the rows, Show Me Around and Sign Out. The pages each load their own card. The
 * account line comes from the profile card and follows a rename; until it loads, and if it fails, the row reads
 * "Account" and still opens.
 */
@HiltViewModel
class SettingsViewModel
@Inject
constructor(
    private val loadProfile: LoadProfile,
    private val signOut: SignOutAction,
    private val tour: GuidedTour,
    bus: DataChangeBus,
    version: AppVersion,
) : ViewModel() {
    private val mutable = MutableStateFlow(SettingsUiState(version = version.toString()))
    private var loading: Job? = null

    val state: StateFlow<SettingsUiState> =
        mutable
            .onStart { launchLoad() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), mutable.value)

    init {
        viewModelScope.launch { bus.reloads(DataScope.Profile).collect { launchLoad() } }
    }

    fun onEvent(event: SettingsEvent) {
        when (event) {
            SettingsEvent.SignOut -> signOut.signOut()
            SettingsEvent.ShowMeAround -> tour.restart()
        }
    }

    private fun launchLoad() {
        loading?.cancel()
        loading = viewModelScope.launch {
            val outcome = loadProfile()
            if (outcome is Outcome.Ok) {
                mutable.update { it.copy(account = AccountLine(outcome.value.displayName, outcome.value.email)) }
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

/** What Settings' root shows besides its fixed rows. */
data class SettingsUiState(val version: String, val account: AccountLine? = null)

/** The first row: the name (or "Account" when blank) with the email beside it. */
data class AccountLine(val name: String, val email: String)

sealed interface SettingsEvent {
    /** Confirmed in the dialog. */
    data object SignOut : SettingsEvent

    /** Replays the guided tour (iOS restarts it and closes Settings). */
    data object ShowMeAround : SettingsEvent
}
