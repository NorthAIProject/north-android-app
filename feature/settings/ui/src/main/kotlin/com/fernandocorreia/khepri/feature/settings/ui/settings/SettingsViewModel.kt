package com.fernandocorreia.khepri.feature.settings.ui.settings

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.AppVersion
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.SignOutAction
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.common.review.ReviewPrompter
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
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
 * Settings' root: the account line, the rows, Show Me Around, the switch for being asked to rate Khepri (this device's,
 * read live) and Sign Out. The pages each load their own card. The account line comes from the profile card and follows
 * a rename; until it loads, and if it fails, the row reads "Account" and still opens. An open sign-out confirmation
 * survives process death.
 */
@HiltViewModel
class SettingsViewModel
@Inject
constructor(
    private val loadProfile: LoadProfile,
    private val signOut: SignOutAction,
    private val tour: GuidedTour,
    private val navigator: Navigator,
    private val reviews: ReviewPrompter,
    private val saved: SavedStateHandle,
    bus: DataChangeBus,
    version: AppVersion,
) : ViewModel() {
    private val mutable =
        MutableStateFlow(
            SettingsUiState(version = version.toString(), confirmingSignOut = saved[CONFIRMING_SIGN_OUT] ?: false)
        )
    private var loading: Job? = null

    val state: StateFlow<SettingsUiState> =
        mutable
            .onStart { launchLoad() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), mutable.value)

    init {
        viewModelScope.launch { bus.reloads(DataScope.Profile).collect { launchLoad() } }
        viewModelScope.launch { reviews.enabled.collect { on -> mutable.update { it.copy(askToRate = on) } } }
    }

    fun onEvent(event: SettingsEvent) {
        when (event) {
            SettingsEvent.AskSignOut -> confirmSignOut(true)
            SettingsEvent.CancelSignOut -> confirmSignOut(false)
            SettingsEvent.SignOut -> {
                confirmSignOut(false)
                signOut.signOut()
            }
            SettingsEvent.ShowMeAround -> {
                tour.restart()
                navigator.popToRoot()
            }
            is SettingsEvent.AskToRate -> viewModelScope.launch { reviews.setEnabled(event.on) }
        }
    }

    private fun confirmSignOut(open: Boolean) {
        saved[CONFIRMING_SIGN_OUT] = open
        mutable.update { it.copy(confirmingSignOut = open) }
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
        const val CONFIRMING_SIGN_OUT = "confirming-sign-out"
    }
}

/** What Settings' root shows besides its fixed rows. */
data class SettingsUiState(
    val version: String,
    val account: AccountLine? = null,
    val confirmingSignOut: Boolean = false,
    /** This device's rating switch as stored, null until read: the row waits for it, so it never flips on screen. */
    val askToRate: Boolean? = null,
)

/** The first row: the name (or "Account" when blank) with the email beside it. */
data class AccountLine(val name: String, val email: String)

sealed interface SettingsEvent {
    /** Sign Out tapped: the confirmation opens. */
    data object AskSignOut : SettingsEvent

    data object CancelSignOut : SettingsEvent

    /** Confirmed in the dialog. */
    data object SignOut : SettingsEvent

    /** Replays the guided tour and leaves Settings for More's root (iOS restarts it and closes Settings). */
    data object ShowMeAround : SettingsEvent

    /** "Ask me to rate Khepri" switched; kept on this device, as iOS. */
    data class AskToRate(val on: Boolean) : SettingsEvent
}
