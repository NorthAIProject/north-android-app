package com.fernandocorreia.khepri.feature.progress.ui.block

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Loads one [StatsBlock] on the screen's [scope]; held by the screen only, never stored. */
internal class BlockLoader<T>(private val scope: CoroutineScope, private val fetch: suspend () -> Outcome<T>) {
    private val mutable = MutableStateFlow(StatsBlock<T>())
    private var running: Job? = null

    /** What is shown answers another question: a failure takes its place. */
    private var isReplacing = false

    val state: StateFlow<StatsBlock<T>> = mutable.asStateFlow()

    /**
     * Asks again behind what is shown, a failure included. A load already running is joined, unless [restart]: then its
     * answer is no longer wanted.
     */
    fun load(restart: Boolean = false): Job {
        running?.let { if (it.isActive && !restart) return it else it.cancel() }
        return start()
    }

    /**
     * Asks for something else, another window say. What is shown stays until the answer, but it is no stand-in for a
     * failure.
     */
    fun replace(): Job {
        running?.cancel()
        isReplacing = true
        return start()
    }

    private fun start(): Job =
        scope
            .launch {
                val outcome = fetch()
                if (outcome is Outcome.Err && outcome.error == AppError.SignedOut) return@launch
                mutable.update { shown -> (if (isReplacing) StatsBlock() else shown).after(outcome) }
                isReplacing = false
            }
            .also { running = it }

    /** Asks again from nothing: Try Again, or something else is asked for now. */
    fun reload(): Job {
        running?.cancel()
        mutable.value = StatsBlock()
        return load(restart = true)
    }
}
