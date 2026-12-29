package com.fernandocorreia.khepri.feature.settings.ui.settings

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.AppVersion
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.SignOutAction
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.common.review.ReviewPrompter
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.tour.GuidedTour
import com.fernandocorreia.khepri.feature.settings.domain.appearance.AppearanceChoice
import com.fernandocorreia.khepri.feature.settings.domain.appearance.AppearanceSetting
import com.fernandocorreia.khepri.feature.settings.domain.usecase.ExportAccount
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadProfile
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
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
    private val appearance: AppearanceChoice,
    private val exportAccount: ExportAccount,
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

    init {
        viewModelScope.launch {
            appearance.stored.filterNotNull().collect { stored ->
                updateAppearance { it.copy(chosen = stored.setting) }
            }
        }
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
            SettingsEvent.OpenAppearance -> updateAppearance { it.copy(open = true) }
            SettingsEvent.CloseAppearance -> updateAppearance { it.copy(open = false) }
            is SettingsEvent.ChooseAppearance -> choose(event.setting)
            is SettingsEvent.Export -> export(event.destination)
        }
    }

    /** The last reason stays until this choice is settled, as iOS. */
    private fun choose(setting: AppearanceSetting) {
        updateAppearance { it.copy(open = false) }
        viewModelScope.launch {
            val error = (appearance.choose(setting) as? Outcome.Err)?.error
            updateAppearance { it.copy(error = error.takeUnless { reason -> reason is AppError.SignedOut }) }
        }
    }

    private fun export(destination: String) {
        if (mutable.value.export is ExportState.Running) return
        mutable.update { it.copy(export = ExportState.Running) }
        viewModelScope.launch {
            val ended =
                when (val outcome = exportAccount(destination)) {
                    is Outcome.Ok -> ExportState.Saved
                    is Outcome.Err ->
                        if (outcome.error is AppError.SignedOut) ExportState.Idle else ExportState.Failed(outcome.error)
                }
            mutable.update { it.copy(export = ended) }
        }
    }

    private fun updateAppearance(change: (AppearanceState) -> AppearanceState) = mutable.update {
        it.copy(appearance = change(it.appearance))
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
    val appearance: AppearanceState = AppearanceState(),
    val export: ExportState = ExportState.Idle,
)

/** The Export My Data row: what the last export came to, until Settings is left. */
sealed interface ExportState {
    data object Idle : ExportState

    data object Running : ExportState

    data object Saved : ExportState

    data class Failed(val error: AppError) : ExportState
}

/** The Appearance row: the choice (null until read), whether its menu is open, and why the account did not take it. */
data class AppearanceState(
    val chosen: AppearanceSetting? = null,
    val open: Boolean = false,
    val error: AppError? = null,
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

    /** "Ask me to rate Rumosol" switched; kept on this device, as iOS. */
    data class AskToRate(val on: Boolean) : SettingsEvent

    data object OpenAppearance : SettingsEvent

    data object CloseAppearance : SettingsEvent

    /** Drawn at once, kept on this phone and saved to the account. */
    data class ChooseAppearance(val setting: AppearanceSetting) : SettingsEvent

    /** Everything in the account goes to the document picked for it, by its content URI. */
    data class Export(val destination: String) : SettingsEvent
}
