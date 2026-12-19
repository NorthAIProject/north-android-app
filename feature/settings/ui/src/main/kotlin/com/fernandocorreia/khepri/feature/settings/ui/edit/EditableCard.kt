package com.fernandocorreia.khepri.feature.settings.ui.edit

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.model.Outcome
import java.util.concurrent.atomic.AtomicInteger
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
 * unsaved edits (kept elsewhere, such as a `SavedStateHandle`) over each copy that loads.
 * - [load] runs one load at a time; a load that started before an edit or a save never puts back what they replaced.
 *   Try Again on a card that never loaded shows the spinner again.
 * - [save] sends the edit (a Save button); text typed while it runs stays on screen, unsent.
 * - [change] edits and sends at once (Units, each diet): the change shows at once, saves run one at a time on the
 *   account's scope with the latest copy, so leaving the page never drops one still waiting, and a refused save puts
 *   back what the server has (any change queued behind it then has nothing to send).
 */
internal class EditableCard<T>(
    private val scope: CoroutineScope,
    private val fetch: suspend () -> Outcome<T>,
    private val overlay: (T) -> T = { it },
) {
    private val mutable = MutableStateFlow(Editable<T>())
    private val edits = AtomicInteger()
    private val sending = Mutex()
    private var loading: Job? = null

    val state: StateFlow<Editable<T>> = mutable

    fun load() {
        if (loading?.isActive == true || mutable.value.saving) return
        mutable.update { if (it.value == null) it.copy(error = null) else it }
        val started = edits.get()
        loading = scope.launch {
            val outcome = fetch()
            mutable.update { card ->
                when {
                    edits.get() != started -> card
                    outcome is Outcome.Ok -> card.loaded(outcome).edit(overlay)
                    else -> card.loaded(outcome)
                }
            }
        }
    }

    /** The person's edit, kept until it is saved. */
    fun edit(change: (T) -> T) {
        edits.incrementAndGet()
        mutable.update { it.edit(change) }
    }

    /** Sends the edit once; [stored] hears what was sent and what the server kept, before the page shows it. */
    fun save(send: suspend (T) -> Outcome<T>, stored: (sent: T, kept: T) -> Unit = { _, _ -> }) {
        val draft = mutable.value.value ?: return
        if (mutable.value.saving) return
        edits.incrementAndGet()
        mutable.update { it.sending() }
        scope.launch {
            val outcome = send(draft)
            if (outcome is Outcome.Ok) stored(draft, outcome.value)
            mutable.update { it.saved(outcome, sent = draft) }
        }
    }

    /** Edits and sends at once, through [writes] so that leaving the page does not cancel what is queued. */
    fun change(writes: AccountWrites, send: suspend (T) -> Outcome<T>, change: (T) -> T) {
        if (mutable.value.value == null) return
        edits.incrementAndGet()
        mutable.update { it.edit(change).copy(error = null) }
        scope.launch { writes.run { sendLatest(send) } }
    }

    private suspend fun sendLatest(send: suspend (T) -> Outcome<T>): Outcome<Unit> = sending.withLock {
        val draft = mutable.value.value
        if (draft == null || draft == mutable.value.saved) return@withLock Outcome.Ok(Unit)
        mutable.update { it.sending() }
        when (val outcome = send(draft)) {
            is Outcome.Ok -> mutable.update { it.saved(outcome, sent = draft) }
            is Outcome.Err -> mutable.update { it.saved(outcome).copy(value = it.saved) }
        }
        Outcome.Ok(Unit)
    }
}
