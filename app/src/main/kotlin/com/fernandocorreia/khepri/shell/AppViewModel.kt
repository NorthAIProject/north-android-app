package com.fernandocorreia.khepri.shell

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.ApplicationScope
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.navigation.tour.GuidedTour
import com.fernandocorreia.khepri.core.session.AppPhase
import com.fernandocorreia.khepri.core.session.SessionManager
import com.fernandocorreia.khepri.feature.auth.domain.usecase.LoadAiConsent
import com.fernandocorreia.khepri.feature.auth.domain.usecase.ObserveAiConsent
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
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
) : ViewModel() {
    val phase: StateFlow<AppPhase> = session.phase

    private val consentGate = ConsentGate(phase, observeConsent, loadConsent, viewModelScope)

    /** Whether the AI consent question covers the app. */
    val asksConsent: StateFlow<Boolean> = consentGate.asks

    /** Whether [asksConsent] is known yet: the guided tour waits for it, so the question never lands on top of it. */
    val consentSettled: StateFlow<Boolean> = consentGate.settled

    /**
     * The signed-out screens' ViewModels. It outlives rotation and is cleared when those screens leave
     * (`ScopedViewModels`), so nothing typed on the login screen is there after the next sign-out (on iOS the screen's
     * model goes with it).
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

    /** The activity came to the foreground. */
    fun onForeground() = consentGate.foreground()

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
