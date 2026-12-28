package com.fernandocorreia.khepri.core.navigation.tour

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * iOS `GuidedTour`: where a person is on the three-step tour of the tabs. Logic only; the overlay draws [current]. The
 * finished flag is per device and survives sign-out, as iOS keeps it in `UserDefaults`: the tour describes this app's
 * layout, not the account. The flag is read once, as the tour is built, so the tabs never wait for the disk.
 */
public class GuidedTour(private val store: TourFlagStore, private val scope: CoroutineScope) {
    private val step = MutableStateFlow<TourStep?>(null)
    private val lock = Mutex()
    private val stored: Deferred<Boolean> = scope.async { store.finished() }
    private val over = MutableStateFlow(false)
    private var isRead = false

    /** The step on screen, or null when the tour is not running. */
    public val current: StateFlow<TourStep?> = step.asStateFlow()

    /** False until the stored flag is read, and while the tour runs or is still to come. */
    public val finished: StateFlow<Boolean> = over.asStateFlow()

    init {
        scope.launch { lock.withLock { isFinished() } }
    }

    /** `(n, 3)` for "n of 3", or null when the tour is not running. */
    public val progress: Pair<Int, Int>?
        get() = step.value?.let { it.ordinal + 1 to TourStep.entries.size }

    /** Starts at the first step for someone who has not finished or skipped it, once the stored flag is read. */
    public fun startIfNeeded() {
        scope.launch {
            lock.withLock { if (step.value == null && !isFinished()) step.value = TourStep.entries.first() }
        }
    }

    /**
     * Moves past [from], or finishes after the last step. Does nothing unless [from] is still on screen, so a second
     * tap on Next does not skip a step. The last step stays on screen until the flag is written.
     */
    public fun advance(from: TourStep) {
        scope.launch {
            lock.withLock {
                if (step.value != from) return@withLock
                val next = TourStep.entries.getOrNull(from.ordinal + 1)
                if (next != null) step.value = next else finish()
            }
        }
    }

    /** Ends the tour for good (Settings can bring it back); the step stays on screen until the flag is written. */
    public fun skip() {
        scope.launch { lock.withLock { if (step.value != null) finish() } }
    }

    /** Replays from the first step: iOS Settings, Show Me Around. */
    public fun restart() {
        scope.launch {
            lock.withLock {
                store.setFinished(false)
                isRead = true
                over.value = false
                step.value = TourStep.entries.first()
            }
        }
    }

    /** Takes the tour off screen without finishing it: at sign-out, so the next account does not open on "2 of 3". */
    public suspend fun dismiss() {
        lock.withLock { step.value = null }
    }

    private suspend fun isFinished(): Boolean {
        if (!isRead) {
            over.value = stored.await()
            isRead = true
        }
        return over.value
    }

    private suspend fun finish() {
        store.setFinished(true)
        isRead = true
        over.value = true
        step.value = null
    }
}
