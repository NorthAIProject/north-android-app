package com.fernandocorreia.khepri.feature.settings.ui.edit

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.model.Outcome
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableJob
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * One settings card a page loads, edits and saves, on the page's [scope]. [fetch] loads it; [overlay] lays the person's
 * unsaved edits (kept elsewhere, such as a `SavedStateHandle`) over each copy that loads. Without one, a reload never
 * replaces an unsaved edit: only the server's copy is refreshed under it.
 * - [load] runs one load at a time, none while a save runs. A reload after a change made elsewhere (`announce`)
 *   replaces one still running, so it never takes an answer from before the change, and says so if it fails; asked for
 *   while a save runs, it runs once the save ends. A load that started before an edit or a save's answer never puts
 *   back what they replaced; a reload loads again instead. Try Again on a card that never loaded shows the spinner
 *   again.
 * - [save] sends the edit (a Save button); text typed while it runs stays on screen, unsent.
 * - [change] edits and sends at once (Units, each diet): the change shows at once, saves run one at a time on the
 *   account's scope with the latest copy, so leaving the page never drops one still waiting, and a refused save puts
 *   back what the server has (any change queued behind it then has nothing to send).
 */
internal class EditableCard<T>(
    private val scope: CoroutineScope,
    private val fetch: suspend () -> Outcome<T>,
    private val overlay: ((T) -> T)? = null,
) {
    private val mutable = MutableStateFlow(Editable<T>())
    private val edits = AtomicInteger()
    private val sending = Mutex()
    private var loading: Job? = null
    private var held: CompletableJob? = null

    val state: StateFlow<Editable<T>> = mutable

    private val busy: Boolean
        get() = mutable.value.saving || sending.isLocked

    /** The load to wait for, running or held back by a save; null when a save keeps a quiet one from starting. */
    fun load(announce: Boolean = false): Job? =
        when {
            !busy -> loading?.takeIf { it.isActive && !announce } ?: startLoad(announce)
            announce -> hold()
            else -> null
        }

    private fun hold(): Job = held ?: Job().also { held = it }

    private fun startLoad(announce: Boolean): Job {
        loading?.cancel()
        mutable.update { if (it.value == null) it.copy(error = null) else it }
        return scope
            .launch {
                do {
                    val started = edits.get()
                    val outcome = fetch()
                    var overtaken = false
                    mutable.update { card ->
                        overtaken = edits.get() != started
                        if (overtaken) card else card.taking(outcome, announce)
                    }
                    val again = overtaken && announce
                    if (again && busy) hold()
                } while (again && !busy)
            }
            .also { loading = it }
    }

    private fun Editable<T>.taking(outcome: Outcome<T>, announce: Boolean): Editable<T> =
        when {
            outcome !is Outcome.Ok -> loaded(outcome, announce)
            overlay != null -> loaded(outcome).edit(overlay)
            hasChanges -> copy(saved = outcome.value)
            else -> loaded(outcome)
        }

    /** The person's edit, kept until it is saved. */
    fun edit(change: (T) -> T) {
        if (mutable.value.value == null) return
        edits.incrementAndGet()
        mutable.update { it.edit(change) }
    }

    /** Sends the edit once; [stored] hears what was sent once the server keeps it, before the page shows it. */
    fun save(send: suspend (T) -> Outcome<T>, stored: (sent: T) -> Unit = {}) {
        val draft = mutable.value.value ?: return
        if (mutable.value.saving) return
        edits.incrementAndGet()
        mutable.update { it.sending() }
        scope.launch {
            val outcome = send(draft)
            if (outcome is Outcome.Ok) stored(draft)
            edits.incrementAndGet()
            mutable.update { it.saved(outcome, sent = draft) }
            reloadIfAsked()
        }
    }

    /** Edits and sends at once, through [writes] so that leaving the page does not cancel what is queued. */
    fun change(writes: AccountWrites, send: suspend (T) -> Outcome<T>, change: (T) -> T) {
        if (mutable.value.value == null) return
        edits.incrementAndGet()
        mutable.update { it.edit(change).copy(error = null) }
        scope.launch {
            writes.run { sendLatest(send) }
            reloadIfAsked()
        }
    }

    /** The reload a save held back; a save queued behind it holds it on. */
    private fun reloadIfAsked() {
        val waiting = held
        if (waiting == null || busy) return
        held = null
        startLoad(announce = true).invokeOnCompletion { waiting.complete() }
    }

    private suspend fun sendLatest(send: suspend (T) -> Outcome<T>): Outcome<Unit> = sending.withLock {
        val draft = mutable.value.value
        if (draft == null || draft == mutable.value.saved) return@withLock Outcome.Ok(Unit)
        mutable.update { it.sending() }
        val outcome = send(draft)
        edits.incrementAndGet()
        when (outcome) {
            is Outcome.Ok -> mutable.update { it.saved(outcome, sent = draft) }
            is Outcome.Err -> mutable.update { it.saved(outcome).copy(value = it.saved) }
        }
        Outcome.Ok(Unit)
    }
}
