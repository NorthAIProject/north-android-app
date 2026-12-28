package com.fernandocorreia.khepri.feature.friends.ui.awards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.feature.friends.domain.AwardsCenter
import com.fernandocorreia.khepri.feature.friends.domain.model.Award
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadOwnAwards
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** [awards] is empty while nothing is celebrated. While it is up, one more can join and none leaves. */
data class CelebrationUiState(val zone: ZoneId, val awards: List<Award> = emptyList())

sealed interface CelebrationEvent {
    /** Whether the app is in front and nothing else in it holds the person. */
    data class Free(val isFree: Boolean) : CelebrationEvent

    data class InFront(val id: String) : CelebrationEvent

    data object ViewProfile : CelebrationEvent

    data object Done : CelebrationEvent
}

/**
 * When what [AwardsCenter] holds is shown. It opens once the person is free, and stays until they close it. An award
 * that was never in front by then waits for the next time: another earned, or the person free again.
 */
@HiltViewModel
class CelebrationViewModel
@Inject
constructor(
    private val center: AwardsCenter,
    private val loadAwards: LoadOwnAwards,
    private val navigator: Navigator,
    private val session: SignedInState,
    clock: Clock,
) : ViewModel() {
    private val own = MutableStateFlow(CelebrationUiState(clock.zone))
    val state: StateFlow<CelebrationUiState> = own.asStateFlow()

    /** Whose awards these are. This ViewModel outlives an account, and what one was shown is never the next one's. */
    private var owner = session.account.value
    private var isFree = false
    private var passed = emptySet<String>()

    /** Read as it opens, so View on Profile seldom waits. Closing cancels it, and a View on Profile still waiting. */
    private var handle: Deferred<String?>? = null
    private var leaving: Job? = null

    init {
        viewModelScope.launch { center.pending.collect { show(it) } }
        viewModelScope.launch { session.account.collect(::belongTo) }
    }

    fun onEvent(event: CelebrationEvent) {
        when (event) {
            is CelebrationEvent.Free -> {
                isFree = event.isFree
                if (!isFree) passed = emptySet()
                show(center.pending.value)
            }
            is CelebrationEvent.InFront -> center.didShow(event.id)
            CelebrationEvent.ViewProfile -> viewProfile()
            CelebrationEvent.Done -> done()
        }
    }

    private fun show(pending: List<Award>) {
        val shown = own.value.awards.map { it.id }
        when {
            shown.isNotEmpty() ->
                own.update { it.copy(awards = it.awards + pending.filter { new -> new.id !in shown }) }
            isFree && session.account.value != null && pending.any { it.id !in passed } -> {
                handle = viewModelScope.async { (loadAwards() as? Outcome.Ok)?.value?.handle }
                own.update { it.copy(awards = pending) }
            }
        }
    }

    private fun belongTo(account: String?) {
        if (account == owner) return
        owner = account
        passed = emptySet()
        close()
    }

    private fun viewProfile() {
        if (leaving?.isActive == true) return
        leaving = viewModelScope.launch {
            val profile = ownAwards(withTimeoutOrNull(HANDLE_WAIT_MS) { handle?.await() })
            done()
            navigator.open(AppDestination.Tab(AppTab.Progress))
            navigator.push(profile)
        }
    }

    private fun done() {
        center.dismiss()
        passed = center.pending.value.mapTo(mutableSetOf()) { it.id }
        close()
    }

    private fun close() {
        handle?.cancel()
        own.update { it.copy(awards = emptyList()) }
    }

    private companion object {
        const val HANDLE_WAIT_MS = 2_000L
    }
}
