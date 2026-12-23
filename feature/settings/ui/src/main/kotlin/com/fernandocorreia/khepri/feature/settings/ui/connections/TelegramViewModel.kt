package com.fernandocorreia.khepri.feature.settings.ui.connections

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.map
import com.fernandocorreia.khepri.feature.settings.domain.model.TelegramCode
import com.fernandocorreia.khepri.feature.settings.domain.model.TelegramSettings
import com.fernandocorreia.khepri.feature.settings.domain.usecase.IssueTelegramCode
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadTelegram
import com.fernandocorreia.khepri.feature.settings.domain.usecase.UnlinkTelegram
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
import com.fernandocorreia.khepri.feature.settings.ui.edit.EditableCard
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn

/**
 * Settings → Telegram (iOS `TelegramSettings`): off on a server without a bot; linked, with the bot and the last
 * message, and Disconnect; or Link Telegram, which issues a one-time code and opens Telegram with it. The page reloads
 * each time it comes back to the front (back from Telegram, the link has probably just happened). The code is held in
 * memory only and survives those reloads.
 */
@HiltViewModel
class TelegramViewModel
@Inject
constructor(
    private val loadTelegram: LoadTelegram,
    private val issueCode: IssueTelegramCode,
    private val unlink: UnlinkTelegram,
    private val clock: Clock,
) : ViewModel() {
    private val card: EditableCard<TelegramView> =
        EditableCard(viewModelScope, { loadTelegram().map { TelegramView(it, issued()) } })
    private val opens = Channel<String>(Channel.BUFFERED)

    val state: StateFlow<TelegramUiState> =
        card.state
            .map { TelegramUiState(it, clock.instant()) }
            .onStart { card.load() }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                TelegramUiState(card.state.value, clock.instant()),
            )

    /** A deep link to open in Telegram. */
    val effects: Flow<String> = opens.receiveAsFlow()

    fun onEvent(event: TelegramEvent) {
        when (event) {
            TelegramEvent.Link ->
                card.save({ view ->
                    issueCode().map { code ->
                        code.deepLink?.let(opens::trySend)
                        view.copy(code = code)
                    }
                })
            TelegramEvent.Unlink ->
                card.save({ view ->
                    unlink().map { view.copy(settings = view.settings.copy(linked = false, lastSeenAt = null)) }
                })
            TelegramEvent.Resumed,
            TelegramEvent.Retry -> card.load()
        }
    }

    /** The code issued on this visit, kept through a reload. */
    private fun issued(): TelegramCode? = card.state.value.value?.code

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

/** What the server says, and the code issued on this visit. */
@Immutable data class TelegramView(val settings: TelegramSettings, val code: TelegramCode? = null)

@Immutable data class TelegramUiState(val view: Editable<TelegramView> = Editable(), val now: Instant)

sealed interface TelegramEvent {
    data object Link : TelegramEvent

    data object Unlink : TelegramEvent

    /** The page came back to the front. */
    data object Resumed : TelegramEvent

    data object Retry : TelegramEvent
}
