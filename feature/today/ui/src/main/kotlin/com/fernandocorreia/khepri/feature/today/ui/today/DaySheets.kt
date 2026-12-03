package com.fernandocorreia.khepri.feature.today.ui.today

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.ui.ActionState
import com.fernandocorreia.khepri.feature.today.domain.model.Day
import com.fernandocorreia.khepri.feature.today.ui.myday.DayCardKind
import com.fernandocorreia.khepri.feature.today.ui.myday.DaySheet
import com.fernandocorreia.khepri.feature.today.ui.myday.FastControls
import com.fernandocorreia.khepri.feature.today.ui.myday.fastControls
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * My Day's sheets for [TodayViewModel]: the open card, kept in [saved] by its ordinal so it survives process death, and
 * the fast sheet's one write at a time on [scope]. Like iOS `DayStore.perform`, every write reloads the day: a success
 * through the bus (waited for in [rounds]), a failure through [reload].
 */
internal class DaySheets(
    private val saved: SavedStateHandle,
    private val scope: CoroutineScope,
    private val rounds: RefreshRounds,
    private val reload: () -> Unit,
) {
    private val fastAction = MutableStateFlow<ActionState>(ActionState.Idle)
    private val starting = MutableStateFlow<Int?>(null)

    /** The open card and the fast write; the zone is left for the caller. */
    val state: Flow<DaySheet> =
        combine(saved.getStateFlow(OPEN_CARD, NO_CARD), fastAction, starting) { card, action, hours ->
            DaySheet(DayCardKind.entries.getOrNull(card), action, hours)
        }

    fun open(kind: DayCardKind) {
        saved[OPEN_CARD] = kind.ordinal
    }

    /**
     * Closes the open sheet. Closing the fast sheet clears a failed write's error, which it has shown; a failure that
     * lands while another sheet or none is open is kept until the fast sheet is closed or the next write starts.
     */
    fun close() {
        val wasFast = saved.get<Int>(OPEN_CARD) == DayCardKind.Fast.ordinal
        saved[OPEN_CARD] = NO_CARD
        if (wasFast && fastAction.value is ActionState.Failed) fastAction.value = ActionState.Idle
    }

    /**
     * Runs [write] when [day] (the one on screen) offers [control] and no other write is saving; [hours] is the preset
     * being started. Ok stays Running until the reload the write set off has finished, then closes the fast sheet if it
     * is still the open one. A failure shows in the fast sheet and still reloads; a write dropped by sign-out shows
     * nothing and reloads nothing.
     */
    fun saveFast(day: Day?, control: FastControls, hours: Int?, write: suspend () -> Outcome<Unit>) {
        if (fastAction.value == ActionState.Running || day == null || fastControls(day) != control) return
        fastAction.value = ActionState.Running
        starting.value = hours
        val mark = rounds.mark()
        scope.launch {
            val result = write()
            when {
                result is Outcome.Ok -> {
                    rounds.awaitAfter(mark)
                    finish(ActionState.Idle)
                    if (saved.get<Int>(OPEN_CARD) == DayCardKind.Fast.ordinal) saved[OPEN_CARD] = NO_CARD
                }
                result is Outcome.Err && result.error !is AppError.SignedOut -> {
                    finish(ActionState.Failed(result.error))
                    reload()
                }
                else -> finish(ActionState.Idle)
            }
        }
    }

    private fun finish(action: ActionState) {
        starting.value = null
        fastAction.value = action
    }

    internal companion object {
        const val OPEN_CARD = "open-card"
        const val NO_CARD = -1
    }
}

/**
 * Counts the bus's reasons to reload and the refresh rounds that covered them, so a write can wait for the round that
 * read its result. A round covers the asks made before it started; one that started during the write covers none of the
 * write's.
 */
internal class RefreshRounds {
    private var asks = 0
    private val covered = MutableStateFlow(0)

    /** A write landed on the bus. */
    fun asked() {
        asks++
    }

    /** The asks so far: read before a write, and by a round as it starts. */
    fun mark(): Int = asks

    /** A round that started at [mark] has finished. */
    fun finished(mark: Int) {
        covered.value = maxOf(covered.value, mark)
    }

    /** Waits for a finished round that covers an ask made after [mark]. */
    suspend fun awaitAfter(mark: Int) {
        covered.first { it > mark }
    }
}
