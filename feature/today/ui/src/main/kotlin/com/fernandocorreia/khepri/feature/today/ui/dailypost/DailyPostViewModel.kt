package com.fernandocorreia.khepri.feature.today.ui.dailypost

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.ui.LoadedPage
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.today.domain.model.DailyPost
import com.fernandocorreia.khepri.feature.today.domain.model.DailyPosts
import com.fernandocorreia.khepri.feature.today.domain.usecase.LoadDailyPosts
import com.fernandocorreia.khepri.feature.today.domain.usecase.SetPostKudos
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [refused] is the post whose kudos the server did not take, and why. */
data class DailyPostUiState(
    val page: PageState<DailyPosts> = PageState(),
    val refused: Pair<String, AppError>? = null,
)

sealed interface DailyPostEvent {
    data class Kudos(val post: DailyPost) : DailyPostEvent

    data class AskCoach(val post: DailyPost) : DailyPostEvent

    data object Refresh : DailyPostEvent

    data object Back : DailyPostEvent
}

/** iOS `DailyPostScreen`. */
@HiltViewModel
class DailyPostViewModel
@Inject
constructor(
    private val load: LoadDailyPosts,
    private val setKudos: SetPostKudos,
    private val navigator: Navigator,
    private val clock: Clock,
) : ViewModel() {
    /** The posts as the server has them. */
    private val held = MutableStateFlow<Cached<DailyPosts>?>(null)
    /** Kudos given or taken back that the server has not answered yet, by post: shown over [held] at once. */
    private val wishes = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    private val refused = MutableStateFlow<Pair<String, AppError>?>(null)
    /** Grows with each kudos taken: a read that began before one still has the post without it. */
    private var changes = 0
    private val shown =
        combine(held, wishes) { held, wishes ->
            held?.copy(value = held.value.map { post -> wishes[post.id]?.let(post::withKudos) ?: post })
        }
    private val page = LoadedPage(shown, ::read, clock, viewModelScope)
    val state: StateFlow<DailyPostUiState> =
        combine(page.state, refused, ::DailyPostUiState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DailyPostUiState())

    fun onEvent(event: DailyPostEvent) {
        when (event) {
            is DailyPostEvent.Kudos -> wish(event.post.id, given = !event.post.kudoed)
            is DailyPostEvent.AskCoach -> navigator.open(AppDestination.AskCoach(event.post.coachDraft))
            DailyPostEvent.Refresh -> page.refresh()
            DailyPostEvent.Back -> navigator.pop()
        }
    }

    /** One request at a time for a post, until the server has the last thing wished for. A refusal takes it back. */
    private fun wish(id: String, given: Boolean) {
        val isSending = id in wishes.value
        wishes.update { it + (id to given) }
        refused.value = null
        if (isSending) return
        viewModelScope.launch {
            do {
                val sent = wishes.value.getValue(id)
                val error = send(id, sent)
                if (error != null) refused.value = error.shown()?.let { id to it }
            } while (error == null && wishes.value[id] != sent)
            wishes.update { it - id }
        }
    }

    private suspend fun send(id: String, given: Boolean): AppError? =
        when (val answer = setKudos(id, given)) {
            is Outcome.Ok -> {
                changes++
                held.update { own ->
                    own?.copy(value = own.value.map { if (it.id == id) it.withKudos(given) else it })
                }
                null
            }
            is Outcome.Err -> answer.error
        }

    private suspend fun read(): Outcome<Unit> {
        while (true) {
            val before = changes
            when (val answer = load()) {
                is Outcome.Err -> return answer
                is Outcome.Ok ->
                    if (before == changes) {
                        held.value = Cached(answer.value, clock.instant())
                        return Outcome.Ok(Unit)
                    }
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

private fun DailyPosts.map(change: (DailyPost) -> DailyPost) = DailyPosts(today?.let(change), earlier.map(change))
