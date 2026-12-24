package com.fernandocorreia.khepri.feature.wellbeing.ui.journal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.LoadedPage
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Journal
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.LoadJournal
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.ZoneId
import java.time.ZoneOffset
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class JournalUiState(val page: PageState<Journal> = PageState(), val zone: ZoneId = ZoneOffset.UTC)

sealed interface JournalEvent {
    data object Write : JournalEvent

    data object Refresh : JournalEvent

    data object Back : JournalEvent
}

/** iOS `JournalScreen`. Entries are private: they are held only while the screen lives. */
@HiltViewModel
class JournalViewModel
@Inject
constructor(
    private val load: LoadJournal,
    private val navigator: Navigator,
    private val clock: Clock,
    bus: DataChangeBus,
) : ViewModel() {
    private val held = MutableStateFlow<Cached<Journal>?>(null)
    private val page = LoadedPage(held, ::read, clock, viewModelScope)
    val state: StateFlow<JournalUiState> =
        page.state
            .map { JournalUiState(it, clock.zone) }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                JournalUiState(zone = clock.zone),
            )

    init {
        viewModelScope.launch { bus.reloads(DataScope.Journal).collect { page.reload() } }
    }

    fun onEvent(event: JournalEvent) {
        when (event) {
            JournalEvent.Write -> navigator.push(Sheet.WriteJournal)
            JournalEvent.Refresh -> page.refresh()
            JournalEvent.Back -> navigator.pop()
        }
    }

    private suspend fun read(): Outcome<Unit> =
        when (val answer = load()) {
            is Outcome.Ok -> {
                held.value = Cached(answer.value, clock.instant())
                Outcome.Ok(Unit)
            }
            is Outcome.Err -> answer
        }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
