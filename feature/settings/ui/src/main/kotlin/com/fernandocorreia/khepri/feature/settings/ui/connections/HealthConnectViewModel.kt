package com.fernandocorreia.khepri.feature.settings.ui.connections

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.HealthAccess
import com.fernandocorreia.khepri.core.common.HealthAvailability
import com.fernandocorreia.khepri.core.common.HealthConnection
import com.fernandocorreia.khepri.core.common.HealthLink
import com.fernandocorreia.khepri.core.common.HealthSyncEnd
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Settings → Health Connect (iOS `HealthSettings`): whether it syncs, when it last did, and a way to stop. Switching it
 * on opens the system's permission screen first ([effects]), and it goes on only if something was allowed there, which
 * iOS cannot know. What is allowed is asked again each time the page comes to the front: the person changes it in
 * Health Connect, not here.
 */
@HiltViewModel
class HealthConnectViewModel
@Inject
constructor(
    private val health: HealthConnection,
    private val clock: Clock,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val page = MutableStateFlow(HealthPageState(confirming = saved[CONFIRMING] ?: false))
    private val asks = Channel<Set<String>>(Channel.BUFFERED)

    val state: StateFlow<HealthConnectUiState> =
        combine(health.link, page) { link, page -> HealthConnectUiState(link, page, clock.instant()) }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                HealthConnectUiState(null, page.value, clock.instant()),
            )

    /** Permissions for the system's screen to ask for. */
    val effects: Flow<Set<String>> = asks.receiveAsFlow()

    fun onEvent(event: HealthConnectEvent) {
        when (event) {
            HealthConnectEvent.Resumed -> look()
            HealthConnectEvent.TurnOn,
            HealthConnectEvent.AllowNew ->
                if (!page.value.working) {
                    page.update { it.copy(working = true, error = null) }
                    asks.trySend(health.wanted())
                }
            HealthConnectEvent.Answered -> act { answered() }
            HealthConnectEvent.Sync -> if (!page.value.working) act { sync() }
            HealthConnectEvent.AskStop -> confirm(true)
            HealthConnectEvent.CancelStop -> confirm(false)
            HealthConnectEvent.Stop -> act { health.stop() }
            HealthConnectEvent.StopAndDelete -> act { health.stopAndDelete() }
        }
    }

    private suspend fun answered(): Outcome<*> =
        when (val allowed = health.answered(switchOn = true)) {
            is Outcome.Err -> allowed
            is Outcome.Ok -> if (allowed.value) sync() else allowed.also { page.update { it.copy(refused = true) } }
        }

    private suspend fun sync(): Outcome<HealthSyncEnd> {
        page.update { it.copy(syncing = true) }
        return health.sync()
    }

    private fun act(action: suspend () -> Outcome<*>) {
        confirm(false)
        page.update { it.copy(working = true, error = null, refused = false) }
        viewModelScope.launch {
            val failure = (action() as? Outcome.Err)?.error
            page.update { it.copy(working = false, syncing = false, error = failure) }
            look()
        }
    }

    private fun look() {
        val availability = health.availability
        page.update { it.copy(availability = availability) }
        if (availability != HealthAvailability.Available) return
        viewModelScope.launch {
            // Unread, it only leaves a hint out: a sync says what is wrong.
            val access = (health.access() as? Outcome.Ok)?.value
            page.update { it.copy(access = access, refused = it.refused && access?.anythingAllowed != true) }
        }
    }

    private fun confirm(open: Boolean) {
        saved[CONFIRMING] = open
        page.update { it.copy(confirming = open) }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val CONFIRMING = "confirming-stop"
    }
}

/** What the page holds beside the account's switch. */
@Immutable
data class HealthPageState(
    /** Null until the page was in front once. */
    val availability: HealthAvailability? = null,
    val access: HealthAccess? = null,
    /** From the tap to the end, the system's own screen included. */
    val working: Boolean = false,
    val syncing: Boolean = false,
    /** The system's screen closed with nothing allowed. */
    val refused: Boolean = false,
    val confirming: Boolean = false,
    val error: AppError? = null,
)

/** [link] is null until it is read from the phone. */
@Immutable
data class HealthConnectUiState(
    val link: HealthLink?,
    val page: HealthPageState = HealthPageState(),
    val now: Instant,
) {
    /** Switched on or just asked, and Health Connect lets the app read nothing. */
    val nothingAllowed: Boolean
        get() = page.refused || (link?.enabled == true && page.access?.anythingAllowed == false)
}

sealed interface HealthConnectEvent {
    /** The page came to the front: opened, or back from Health Connect or the store. */
    data object Resumed : HealthConnectEvent

    data object TurnOn : HealthConnectEvent

    /** Allow New Health Data: the system's screen lists only what it has not asked about. */
    data object AllowNew : HealthConnectEvent

    /** The system's screen closed, whatever was allowed. */
    data object Answered : HealthConnectEvent

    data object Sync : HealthConnectEvent

    /** Switched off: the confirmation opens. */
    data object AskStop : HealthConnectEvent

    data object CancelStop : HealthConnectEvent

    data object Stop : HealthConnectEvent

    data object StopAndDelete : HealthConnectEvent
}
