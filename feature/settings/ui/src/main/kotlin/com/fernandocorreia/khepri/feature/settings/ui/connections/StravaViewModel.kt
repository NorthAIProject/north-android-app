package com.fernandocorreia.khepri.feature.settings.ui.connections

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.map
import com.fernandocorreia.khepri.feature.settings.domain.model.StravaConnectResult
import com.fernandocorreia.khepri.feature.settings.domain.model.StravaStatus
import com.fernandocorreia.khepri.feature.settings.domain.usecase.BeginStravaConnect
import com.fernandocorreia.khepri.feature.settings.domain.usecase.DisconnectStrava
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadStrava
import com.fernandocorreia.khepri.feature.settings.domain.usecase.SyncStrava
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
import com.fernandocorreia.khepri.feature.settings.ui.edit.EditableCard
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
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Settings → Strava (iOS `StravaSettings`): off on a server without Strava; connected, with the last sync, Sync Now and
 * Disconnect; or Connect, which opens Strava's sign-in in the browser. The server finishes the sign-in and the browser
 * comes back with its verdict ([StravaEvent.Returned]). The verdict only picks what to say: anyone can open that link,
 * so whether Strava is connected is always read from the server. The page also reloads each time it comes to the front.
 *
 * A sign-in address that arrives once the person has left the page is dropped: no browser opens unasked later.
 */
@HiltViewModel
class StravaViewModel
@Inject
constructor(
    private val loadStrava: LoadStrava,
    private val beginConnect: BeginStravaConnect,
    private val syncStrava: SyncStrava,
    private val disconnect: DisconnectStrava,
    private val clock: Clock,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val card = EditableCard(viewModelScope, { loadStrava() })
    private val page = MutableStateFlow(StravaPageState(confirming = saved[CONFIRMING] ?: false))
    private val opens = Channel<String>(Channel.BUFFERED)
    private val inFront = MutableStateFlow(false)

    val state: StateFlow<StravaUiState> =
        // Coming to the front also moves "Last sync" on.
        combine(card.state, page, inFront) { status, page, _ -> StravaUiState(status, page, clock.instant()) }
            .onStart { card.load() }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                StravaUiState(card.state.value, page.value, clock.instant()),
            )

    /** Strava's sign-in, to open in the browser. */
    val effects: Flow<String> = opens.receiveAsFlow()

    fun onEvent(event: StravaEvent) {
        when (event) {
            StravaEvent.Connect ->
                act { status ->
                    beginConnect().map { url ->
                        if (inFront.value) {
                            page.update { it.copy(opening = true) }
                            opens.trySend(url)
                        }
                        status
                    }
                }
            StravaEvent.NotOpened -> page.update { it.copy(opening = false) }
            is StravaEvent.Returned -> {
                page.update { it.copy(result = StravaConnectResult.of(event.result), opening = false) }
                card.load(announce = true)
            }
            StravaEvent.Sync -> act { status -> syncStrava().thenLoad(status.copy(syncPending = true)) }
            StravaEvent.AskDisconnect -> confirm(true)
            StravaEvent.CancelDisconnect -> confirm(false)
            StravaEvent.Disconnect ->
                act { status -> disconnect().thenLoad(status.copy(connected = false, syncPending = false)) }
            StravaEvent.Refresh -> refresh()
            StravaEvent.Resumed -> {
                inFront.value = true
                page.update { it.copy(opening = false) }
                card.load()
            }
            StravaEvent.Paused -> inFront.value = false
            StravaEvent.Retry -> card.load()
        }
    }

    /** One action at a time; what the last sign-in said goes, and so does an open confirmation. */
    private fun act(send: suspend (StravaStatus) -> Outcome<StravaStatus>) {
        confirm(false)
        page.update { it.copy(result = null) }
        card.save(send)
    }

    /** The server's status after a write it took, or [expected] when that cannot be read: the write still happened. */
    private suspend fun Outcome<Unit>.thenLoad(expected: StravaStatus): Outcome<StravaStatus> =
        when (this) {
            is Outcome.Ok -> Outcome.Ok((loadStrava() as? Outcome.Ok)?.value ?: expected)
            is Outcome.Err -> this
        }

    private fun refresh() {
        viewModelScope.launch {
            page.update { it.copy(refreshing = true, result = null) }
            card.load(announce = true)?.join()
            page.update { it.copy(refreshing = false) }
        }
    }

    private fun confirm(open: Boolean) {
        saved[CONFIRMING] = open
        page.update { it.copy(confirming = open) }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val CONFIRMING = "confirming-disconnect"
    }
}

/**
 * What the page holds beside the status: how the last sign-in ended, the open confirmation, a pull in progress, and a
 * sign-in on its way to the screen, when a second tap on Connect would open a second one.
 */
@Immutable
data class StravaPageState(
    val result: StravaConnectResult? = null,
    val confirming: Boolean = false,
    val refreshing: Boolean = false,
    val opening: Boolean = false,
)

@Immutable
data class StravaUiState(
    val status: Editable<StravaStatus> = Editable(),
    val page: StravaPageState = StravaPageState(),
    val now: Instant,
)

sealed interface StravaEvent {
    data object Connect : StravaEvent

    /** The phone has no browser to show the sign-in. */
    data object NotOpened : StravaEvent

    /** The browser came back from Strava's sign-in with the server's [result], as sent. */
    data class Returned(val result: String?) : StravaEvent

    data object Sync : StravaEvent

    /** Disconnect tapped: the confirmation opens. */
    data object AskDisconnect : StravaEvent

    data object CancelDisconnect : StravaEvent

    /** Confirmed in the dialog. */
    data object Disconnect : StravaEvent

    data object Refresh : StravaEvent

    /** The page came back to the front. */
    data object Resumed : StravaEvent

    /** The page left the front: another tab, another app, or the sign-in over it. */
    data object Paused : StravaEvent

    data object Retry : StravaEvent
}
