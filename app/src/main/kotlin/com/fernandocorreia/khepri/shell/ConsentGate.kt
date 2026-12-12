package com.fernandocorreia.khepri.shell

import com.fernandocorreia.khepri.core.session.AppPhase
import com.fernandocorreia.khepri.feature.auth.domain.model.ConsentChoice
import com.fernandocorreia.khepri.feature.auth.domain.usecase.LoadAiConsent
import com.fernandocorreia.khepri.feature.auth.domain.usecase.ObserveAiConsent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * iOS `asksAIConsent`: the AI consent question covers the signed-in app and onboarding while the account has not
 * answered. Entering either phase reads the answer, and so does coming to the foreground in one (iOS reads on every
 * `scenePhase == .active`), so an account that launched offline is asked once the connection is back. A failed read
 * leaves the answer unknown and asks nothing; a known answer is not read again.
 */
internal class ConsentGate(
    private val phase: StateFlow<AppPhase>,
    observe: ObserveAiConsent,
    private val load: LoadAiConsent,
    private val scope: CoroutineScope,
) {
    val asks: StateFlow<Boolean> =
        combine(phase, observe()) { shown, consent -> shown.coveredByConsent() && consent.needsAnswer }
            .stateIn(scope, SharingStarted.Eagerly, false)

    /** Whether the read that entering the phase starts has come back (or the answer was already known). */
    private val read = MutableStateFlow(false)

    /**
     * Whether [asks] can be trusted: the answer is known, or the read has come back (a failed read asks nothing). Until
     * then the app must not put anything over the tabs that the question would then cover (the guided tour).
     */
    val settled: StateFlow<Boolean> =
        combine(phase, observe(), read) { shown, consent, done ->
                !shown.coveredByConsent() || done || consent.choice != ConsentChoice.Unknown
            }
            .stateIn(scope, SharingStarted.Eagerly, false)

    init {
        scope.launch {
            phase
                .map { it.coveredByConsent() }
                .distinctUntilChanged()
                .collect { covered ->
                    read.value = false
                    if (covered) {
                        load()
                        read.value = true
                    }
                }
        }
    }

    fun foreground() {
        if (phase.value.coveredByConsent()) scope.launch { load() }
    }
}

internal fun AppPhase.coveredByConsent(): Boolean = this == AppPhase.SignedIn || this == AppPhase.Onboarding
