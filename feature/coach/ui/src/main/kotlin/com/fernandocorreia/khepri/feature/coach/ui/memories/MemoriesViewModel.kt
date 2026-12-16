package com.fernandocorreia.khepri.feature.coach.ui.memories

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.coach.domain.model.MemoryChange
import com.fernandocorreia.khepri.feature.coach.domain.model.MemoryDraft
import com.fernandocorreia.khepri.feature.coach.domain.usecase.ChangeMemory
import com.fernandocorreia.khepri.feature.coach.domain.usecase.LoadMemories
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * What the coach remembers, read live each time as iOS does. Every change reloads the list after it; a memory another
 * device already changed (a 404) just reloads.
 */
@HiltViewModel
class MemoriesViewModel
@Inject
constructor(
    private val loadMemories: LoadMemories,
    private val changeMemory: ChangeMemory,
    private val navigator: Navigator,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val mutableState = MutableStateFlow(MemoriesUiState(editor = saved.editor()))
    private var refreshing: Job? = null

    val state: StateFlow<MemoriesUiState> =
        mutableState
            .onStart { launchRefresh(pull = false) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), mutableState.value)

    fun onEvent(event: MemoriesEvent) {
        when (event) {
            MemoriesEvent.Reload -> launchRefresh(pull = false)
            MemoriesEvent.Refresh -> launchRefresh(pull = true)
            MemoriesEvent.Back -> navigator.pop()
            is MemoriesEvent.Keep -> act(event.id, MemoryChange.Keep(event.id))
            is MemoriesEvent.Discard -> act(event.id, MemoryChange.Discard(event.id))
            is MemoriesEvent.Use -> act(event.id, MemoryChange.Use(event.id, event.use))
            is MemoriesEvent.Forget -> forget(event.id)
            is MemoriesEvent.UndoForget -> undoForget(event.id)
            is MemoriesEvent.CommitForget -> commitForget(event.id)
            MemoriesEvent.Add -> edit(MemoryEditor(id = null, MemoriesUiState.GENERAL, content = ""))
            is MemoriesEvent.Edit -> edit(MemoryEditor(event.memory.id, event.memory.category, event.memory.content))
            is MemoriesEvent.EditorChanged ->
                mutableState.value.editor
                    ?.takeUnless { it.saving }
                    ?.let { edit(it.copy(category = event.category, content = event.content, error = null)) }
            MemoriesEvent.Save -> save()
            MemoriesEvent.CloseEditor -> edit(null)
        }
    }

    /** The latest wins: a load that started before a change would put back what the change replaced. */
    private fun launchRefresh(pull: Boolean) {
        refreshing?.cancel()
        mutableState.update { state ->
            val shown = state.memories
            state.copy(memories = if (shown is Loadable.Content) shown.copy(refreshing = pull) else Loadable.Loading)
        }
        refreshing = viewModelScope.launch {
            val outcome = loadMemories()
            mutableState.update { state ->
                when (outcome) {
                    is Outcome.Ok -> state.copy(memories = Loadable.Content(outcome.value), problem = null)
                    is Outcome.Err ->
                        when (val shown = state.memories) {
                            is Loadable.Content ->
                                state.copy(memories = shown.copy(refreshing = false)).said(outcome.error)
                            else -> state.copy(memories = Loadable.Failed(outcome.error))
                        }
                }
            }
        }
    }

    private fun act(id: String, change: MemoryChange) {
        if (id in mutableState.value.busy) return
        mutableState.update { it.copy(busy = it.busy + id) }
        viewModelScope.launch {
            val error = (changeMemory(change) as? Outcome.Err)?.error
            mutableState.update { it.copy(busy = it.busy - id).said(error) }
            // As iOS: a failure keeps the list and its line; a 404 means it changed elsewhere, so reload.
            if (error == null || error is AppError.NotFound) launchRefresh(pull = false)
        }
    }

    private fun forget(id: String) {
        mutableState.value.undoable?.let(::commitForget)
        mutableState.update { it.copy(forgotten = it.forgotten + id, undoable = id) }
    }

    private fun undoForget(id: String) {
        if (mutableState.value.undoable == id) {
            mutableState.update { it.copy(forgotten = it.forgotten - id, undoable = null) }
        }
    }

    /** The memory comes back, with the reason, when the server did not forget it. */
    private fun commitForget(id: String) {
        if (mutableState.value.undoable != id) return
        mutableState.update { it.copy(undoable = null) }
        viewModelScope.launch {
            val error = (changeMemory(MemoryChange.Forget(id)) as? Outcome.Err)?.error
            if (error != null && error !is AppError.NotFound) {
                mutableState.update { it.copy(forgotten = it.forgotten - id).said(error) }
            }
        }
    }

    private fun edit(editor: MemoryEditor?) {
        mutableState.update { it.copy(editor = editor) }
        saved.keep(editor)
    }

    /** A refused save stays in the form with the reason; the form closes only when the server took it. */
    private fun save() {
        val editor = mutableState.value.editor?.takeIf { it.canSave } ?: return
        val sent = editor.copy(saving = true, error = null)
        edit(sent)
        viewModelScope.launch {
            val draft = MemoryDraft(editor.category, editor.content)
            val outcome = changeMemory(editor.id?.let { MemoryChange.Edit(it, draft) } ?: MemoryChange.Add(draft))
            // The form may have been closed meanwhile, or another opened: only the one that sent it hears back.
            val open = mutableState.value.editor === sent
            when (outcome) {
                is Outcome.Ok -> {
                    if (open) edit(null)
                    launchRefresh(pull = false)
                }
                is Outcome.Err ->
                    if (open && outcome.error != AppError.SignedOut) {
                        edit(editor.copy(saving = false, error = outcome.error))
                    } else {
                        mutableState.update { it.said(outcome.error) }
                    }
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

/** A failure to say, unless it is a 404 (the memory changed elsewhere; the reload shows how) or a sign-out. */
private fun MemoriesUiState.said(error: AppError?): MemoriesUiState =
    if (error == null || error == AppError.SignedOut || error is AppError.NotFound) this else copy(problem = error)

private const val EDITOR_OPEN = "memory-editor-open"
private const val EDITOR_ID = "memory-editor-id"
private const val EDITOR_CATEGORY = "memory-editor-category"
private const val EDITOR_CONTENT = "memory-editor-content"

/** The form survives process death, as a half-written memory should; a save in flight does not. */
private fun SavedStateHandle.keep(editor: MemoryEditor?) {
    set(EDITOR_OPEN, editor != null)
    set(EDITOR_ID, editor?.id)
    set(EDITOR_CATEGORY, editor?.category)
    set(EDITOR_CONTENT, editor?.content)
}

private fun SavedStateHandle.editor(): MemoryEditor? =
    if (get<Boolean>(EDITOR_OPEN) == true) {
        MemoryEditor(
            id = get<String>(EDITOR_ID),
            category = get<String>(EDITOR_CATEGORY) ?: MemoriesUiState.GENERAL,
            content = get<String>(EDITOR_CONTENT).orEmpty(),
        )
    } else {
        null
    }
