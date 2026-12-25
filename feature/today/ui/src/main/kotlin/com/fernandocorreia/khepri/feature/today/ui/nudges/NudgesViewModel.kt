package com.fernandocorreia.khepri.feature.today.ui.nudges

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.DeepLinkParser
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.LoadedPage
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.today.domain.model.Nudge
import com.fernandocorreia.khepri.feature.today.domain.model.Nudges
import com.fernandocorreia.khepri.feature.today.domain.usecase.DismissNudge
import com.fernandocorreia.khepri.feature.today.domain.usecase.LoadNudges
import com.fernandocorreia.khepri.feature.today.domain.usecase.MarkNudgeRead
import com.fernandocorreia.khepri.feature.today.domain.usecase.OpenNudge
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [changing] are the nudges whose answer is awaited, and [error] is why the last one asked for did not happen. */
data class NudgesUiState(
    val now: Instant,
    val page: PageState<Nudges> = PageState(),
    val changing: Set<String> = emptySet(),
    val error: AppError? = null,
)

sealed interface NudgesEvent {
    data class Open(val id: String) : NudgesEvent

    data class MarkRead(val id: String) : NudgesEvent

    data class Dismiss(val id: String) : NudgesEvent

    data object Retry : NudgesEvent

    data object Done : NudgesEvent
}

/** What the list asks of the nudges. */
class NudgeActions
@Inject
constructor(val load: LoadNudges, val open: OpenNudge, val markRead: MarkNudgeRead, val dismiss: DismissNudge)

/** iOS `NudgesList`. Held only while the sheet lives. */
@HiltViewModel
class NudgesViewModel
@Inject
constructor(private val nudges: NudgeActions, private val navigator: Navigator, private val clock: Clock) :
    ViewModel() {
    private val held = MutableStateFlow<Cached<Nudges>?>(null)
    /** Grows with each change: a read that began before one still has the nudge as it was. */
    private var changes = 0
    private var opening: Job? = null
    private val page = LoadedPage(held, ::read, clock, viewModelScope)
    private val own = MutableStateFlow(NudgesUiState(clock.instant()))
    val state: StateFlow<NudgesUiState> =
        combine(own, page.state) { own, page -> own.copy(page = page, now = clock.instant()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), own.value)

    fun onEvent(event: NudgesEvent) {
        when (event) {
            is NudgesEvent.Open -> open(event.id)
            is NudgesEvent.MarkRead -> change(event.id, { nudges.markRead(it) }) { keep(event.id, Nudge::asRead) }
            is NudgesEvent.Dismiss -> change(event.id, { nudges.dismiss(it) }) { keep(event.id) { null } }
            NudgesEvent.Retry -> page.refresh()
            NudgesEvent.Done -> navigator.close(Sheet.Nudges)
        }
    }

    /** Goes where the server says. A link this build cannot place leaves the list open, with the nudge read. */
    private fun open(id: String) {
        // Two opened at once would leave the person where the slower answer leads.
        if (opening?.isActive == true) return
        opening =
            change(id, { nudges.open(it) }) { opened ->
                val destination = DeepLinkParser.parse(opened.href)
                if (destination == null) {
                    keep(id, Nudge::asRead)
                } else {
                    navigator.close(Sheet.Nudges)
                    navigator.open(destination)
                }
            }
    }

    /** One change at a time on a nudge. One that is gone, dismissed elsewhere, leaves the list. */
    private fun <T> change(id: String, ask: suspend (String) -> Outcome<T>, done: (T) -> Unit): Job? {
        if (id in own.value.changing) return null
        own.update { it.copy(changing = it.changing + id, error = null) }
        return viewModelScope.launch {
            val answer = ask(id)
            val error = (answer as? Outcome.Err)?.error
            when {
                answer is Outcome.Ok -> done(answer.value)
                error is AppError.NotFound -> keep(id) { null }
            }
            val shown = error?.shown()?.takeUnless { it is AppError.NotFound }
            own.update { it.copy(changing = it.changing - id, error = shown) }
        }
    }

    /** Puts what [change] makes of the nudge in its place, or takes it out, and reads the list again. */
    private fun keep(id: String, change: (Nudge) -> Nudge?) {
        changes++
        held.update { list ->
            list?.copy(
                value = list.value.copy(items = list.value.items.mapNotNull { if (it.id == id) change(it) else it })
            )
        }
        page.reload()
    }

    private suspend fun read(): Outcome<Unit> {
        val before = changes
        return when (val answer = nudges.load()) {
            is Outcome.Ok -> {
                if (before == changes) held.value = Cached(answer.value, clock.instant())
                Outcome.Ok(Unit)
            }
            is Outcome.Err -> answer
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

private fun Nudge.asRead() = copy(unread = false)
