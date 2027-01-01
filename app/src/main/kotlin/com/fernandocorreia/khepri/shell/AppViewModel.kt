package com.fernandocorreia.khepri.shell

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.ApplicationScope
import com.fernandocorreia.khepri.core.common.CrewUnread
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.common.UnreadCounts
import com.fernandocorreia.khepri.core.navigation.tour.GuidedTour
import com.fernandocorreia.khepri.core.session.AppPhase
import com.fernandocorreia.khepri.core.session.SessionManager
import com.fernandocorreia.khepri.feature.auth.domain.usecase.LoadAiConsent
import com.fernandocorreia.khepri.feature.auth.domain.usecase.ObserveAiConsent
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The phase the root shows, and the actions the phase screens offer. */
@HiltViewModel
class AppViewModel
@Inject
constructor(
    private val session: SessionManager,
    loadConsent: LoadAiConsent,
    observeConsent: ObserveAiConsent,
    @ApplicationScope private val scope: CoroutineScope,
    /** The guided tour over the tabs; built here, at launch, so its flag is read before the tabs draw. */
    val tour: GuidedTour,
    private val unread: CrewUnread,
) : ViewModel() {
    /**
     * The signed-out screens' ViewModels. It outlives rotation and is cleared when those screens leave
     * (`ScopedViewModels`) and again as the phase begins (`clearsOnEntry`), so nothing typed on the login screen is
     * there after the next sign-out (on iOS the screen's model goes with it).
     */
    val signedOutStore: ViewModelStore = ViewModelStore()

    /**
     * The consent question's ViewModel, cleared when the question leaves, so a failed save never shows to the next
     * account.
     */
    val consentStore: ViewModelStore = ViewModelStore()

    /**
     * The wizard's ViewModel, cleared when onboarding leaves, so the next account's wizard starts from its own draft.
     * Not saved across process death: the draft on disk is what resumes it.
     */
    val onboardingStore: ViewModelStore = ViewModelStore()

    val phase: StateFlow<AppPhase> =
        session.phase
            .clearsOnEntry {
                if (it == AppPhase.SignedOut) signedOutStore
                else if (it == AppPhase.Onboarding) onboardingStore else null
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, session.phase.value)

    private val consentGate = ConsentGate(phase, observeConsent, loadConsent, viewModelScope)

    /** Whether the AI consent question covers the app. */
    val asksConsent: StateFlow<Boolean> =
        consentGate.asks
            .clearsOnEntry { if (it) consentStore else null }
            .stateIn(viewModelScope, SharingStarted.Eagerly, consentGate.asks.value)

    /** Whether [asksConsent] is known yet: the guided tour waits for it, so the question never lands on top of it. */
    val consentSettled: StateFlow<Boolean> = consentGate.settled

    /** Crew messages waiting to be read, for the badge on More. */
    val crewUnread: StateFlow<UnreadCounts> = unread.counts

    init {
        // Somebody who has just signed in has counts too; nobody has none.
        viewModelScope.launch { phase.collect { if (it == AppPhase.SignedIn) unread.refresh() } }
    }

    /** The activity came to the foreground. */
    fun onForeground() {
        consentGate.foreground()
        unread.refresh()
    }

    /** On the application scope: leaving the screen must not cancel a retry or a sign-out halfway. */
    fun retry() {
        scope.launch { session.retry() }
    }

    fun signOut() {
        scope.launch { session.signOut(SignOutReason.Explicit) }
    }

    override fun onCleared() {
        signedOutStore.clear()
        consentStore.clear()
        onboardingStore.clear()
    }
}

/**
 * Empties the ViewModel store of each state as it begins. `ScopedViewModels` clears a store when its screen leaves but
 * keeps it through a rotation; a rotation just as the screen leaves (in the phase fade, or in the background while a
 * sign-out finishes) would otherwise hand the old ViewModel, and the last account's answers, to the next screen of the
 * kind.
 */
internal fun <T> Flow<T>.clearsOnEntry(storeFor: (T) -> ViewModelStore?): Flow<T> =
    distinctUntilChanged().onEach { storeFor(it)?.clear() }
