package com.fernandocorreia.khepri.feature.today.ui.today

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.ui.ActionState
import com.fernandocorreia.khepri.feature.today.domain.model.Day
import com.fernandocorreia.khepri.feature.today.ui.myday.DayCardKind
import com.fernandocorreia.khepri.feature.today.ui.myday.FastControls
import com.fernandocorreia.khepri.feature.today.ui.myday.fastControls
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * My Day's sheets for [TodayViewModel]: the open card, kept in [saved] by its ordinal so it survives process death, and
 * the fast sheet's one write at a time on [scope].
 */
internal class DaySheets(private val saved: SavedStateHandle, private val scope: CoroutineScope) {
    private val fastAction = MutableStateFlow<ActionState>(ActionState.Idle)

    /** The open card and the fast write's state. */
    val state: Flow<Pair<DayCardKind?, ActionState>> =
        combine(saved.getStateFlow(OPEN_CARD, NO_CARD), fastAction) { card, action ->
            DayCardKind.entries.getOrNull(card) to action
        }

    /** Opens [kind]'s sheet, or closes the open one; a failed fast's error goes with the sheet it was shown in. */
    fun open(kind: DayCardKind?) {
        saved[OPEN_CARD] = kind?.ordinal ?: NO_CARD
        if (fastAction.value is ActionState.Failed) fastAction.value = ActionState.Idle
    }

    /**
     * Runs [write] when [day] (the one on screen) offers [control] and no other write is saving. Ok closes the fast
     * sheet (the bus reloads the day); a failure stays in the sheet; a write dropped by sign-out shows nothing.
     */
    fun saveFast(day: Day?, control: FastControls, write: suspend () -> Outcome<Unit>) {
        if (fastAction.value == ActionState.Running || day == null || fastControls(day) != control) return
        fastAction.value = ActionState.Running
        scope.launch {
            when (val result = write()) {
                is Outcome.Ok -> {
                    fastAction.value = ActionState.Idle
                    if (saved.get<Int>(OPEN_CARD) == DayCardKind.Fast.ordinal) saved[OPEN_CARD] = NO_CARD
                }
                is Outcome.Err ->
                    fastAction.value =
                        if (result.error is AppError.SignedOut) ActionState.Idle else ActionState.Failed(result.error)
            }
        }
    }

    internal companion object {
        const val OPEN_CARD = "open-card"
        const val NO_CARD = -1
    }
}
