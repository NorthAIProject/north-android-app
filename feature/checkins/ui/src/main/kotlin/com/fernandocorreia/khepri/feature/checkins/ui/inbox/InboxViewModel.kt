package com.fernandocorreia.khepri.feature.checkins.ui.inbox

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.ui.LoadedPage
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.checkins.domain.model.Inbox
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.AddToInbox
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.DismissInboxItem
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.FileInboxItem
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.LoadCheckInGoals
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.LoadInbox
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

/**
 * iOS `InboxScreen`: save now, decide later. What waits is held only while the screen lives; what is being typed
 * survives process death.
 */
@HiltViewModel
class InboxViewModel
@Inject
constructor(
    private val load: LoadInbox,
    private val loadGoals: LoadCheckInGoals,
    private val addToInbox: AddToInbox,
    private val fileItem: FileInboxItem,
    private val dismissItem: DismissInboxItem,
    private val navigator: Navigator,
    private val clock: Clock,
    bus: DataChangeBus,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val held = MutableStateFlow<Cached<Inbox>?>(null)
    /** What was filed or dismissed here: a read that began before that still lists it. */
    private val gone = mutableSetOf<String>()
    private val page = LoadedPage(held, ::read, clock, viewModelScope)
    private val own = MutableStateFlow(InboxUiState(text = saved[TEXT] ?: ""))
    val state: StateFlow<InboxUiState> =
        combine(own, page.state) { own, page -> own.copy(page = page) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), own.value)

    init {
        launchGoals()
        viewModelScope.launch { bus.reloads(DataScope.Goals).collect { launchGoals() } }
    }

    fun onEvent(event: InboxEvent) {
        when (event) {
            is InboxEvent.Text -> type(event.text)
            InboxEvent.Save -> save()
            is InboxEvent.File -> leave(event.id) { fileItem(event.id, event.filing).error() }
            is InboxEvent.AskGoal -> own.update { it.copy(choosingGoalFor = event.id) }
            InboxEvent.CloseGoals -> own.update { it.copy(choosingGoalFor = null) }
            is InboxEvent.Dismiss ->
                // One that is gone already is what was asked for.
                leave(event.id) { dismissItem(event.id).error().takeUnless { it is AppError.NotFound } }
            InboxEvent.Refresh -> {
                own.update { it.copy(error = null) }
                page.refresh()
                launchGoals()
            }
            InboxEvent.Back -> navigator.pop()
        }
    }

    private suspend fun read(): Outcome<Unit> =
        when (val answer = load()) {
            is Outcome.Ok -> {
                held.value = Cached(gone.fold(answer.value, Inbox::without), clock.instant())
                Outcome.Ok(Unit)
            }
            is Outcome.Err -> answer
        }

    /** Goals that do not load keep the ones there; without any, "A Goal…" is not offered. */
    private fun launchGoals() {
        viewModelScope.launch {
            val answer = loadGoals()
            if (answer is Outcome.Ok) own.update { it.copy(goals = answer.value) }
        }
    }

    private fun type(text: String) {
        if (own.value.saving) return
        saved[TEXT] = text
        own.update { it.copy(text = text) }
    }

    private fun save() {
        val asked = own.value
        if (!asked.canSave) return
        own.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            when (val answer = addToInbox(asked.text)) {
                is Outcome.Ok -> {
                    saved.remove<String>(TEXT)
                    own.update { it.copy(text = "", saving = false) }
                    page.reload()
                }
                is Outcome.Err -> own.update { it.copy(saving = false, error = answer.error.shown()) }
            }
        }
    }

    /**
     * An item goes once [write] is done. A refusal keeps it and has the list read again: it may have been filed or
     * dismissed elsewhere, or its goal deleted.
     */
    private fun leave(id: String, write: suspend () -> AppError?) {
        if (id in own.value.leaving) return
        own.update { it.copy(leaving = it.leaving + id, choosingGoalFor = null, error = null) }
        viewModelScope.launch {
            val error = write()
            if (error == null) {
                gone += id
                held.update { it?.copy(value = it.value.without(id)) }
            }
            if (error !is AppError.Network) page.reload()
            own.update { it.copy(leaving = it.leaving - id, error = error?.shown()) }
        }
    }

    private fun Outcome<Unit>.error(): AppError? = (this as? Outcome.Err)?.error

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val TEXT = "inbox-text"
    }
}
