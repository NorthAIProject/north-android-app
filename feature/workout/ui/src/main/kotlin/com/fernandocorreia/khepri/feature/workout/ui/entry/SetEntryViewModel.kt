package com.fernandocorreia.khepri.feature.workout.ui.entry

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.AccountUnits
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.feature.workout.domain.WorkoutHolder
import com.fernandocorreia.khepri.feature.workout.domain.model.LiftMath
import com.fernandocorreia.khepri.feature.workout.domain.model.SetKind
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import com.fernandocorreia.khepri.feature.workout.domain.model.WorkoutPhase
import com.fernandocorreia.khepri.feature.workout.domain.session.WorkoutSession
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * iOS `SetEntrySheet`: what was on the bar and how many times, asked before a set counts. It opens on the best guess,
 * so most sets are one tap. A set already in, or a workout that is gone, closes it.
 */
@HiltViewModel(assistedFactory = SetEntryViewModel.Factory::class)
class SetEntryViewModel
@AssistedInject
constructor(
    @Assisted private val route: Sheet.SetEntry,
    private val holder: WorkoutHolder,
    private val units: AccountUnits,
    private val navigator: Navigator,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val mutable = MutableStateFlow(SetEntryUiState())
    val state: StateFlow<SetEntryUiState> = mutable.asStateFlow()

    init {
        viewModelScope.launch {
            holder.restore()
            val imperial = units.imperial.first() == true
            val workout = waiting()?.workout?.value
            if (workout == null) navigator.close(route) else mutable.value = form(workout, imperial).restored()
        }
    }

    fun onEvent(event: SetEntryEvent) {
        val form = mutable.value
        when (event) {
            is SetEntryEvent.Kind -> change(form.copy(kind = event.kind))
            is SetEntryEvent.Weight -> change(form.copy(typed = event.typed))
            is SetEntryEvent.StepWeight -> change(form.stepped(event.up))
            is SetEntryEvent.Bodyweight -> change(form.copy(isBodyweight = event.on))
            is SetEntryEvent.Reps -> change(form.copy(reps = event.count))
            is SetEntryEvent.Reserve -> change(form.copy(rir = event.rir))
            SetEntryEvent.Log -> log(form)
            SetEntryEvent.Cancel -> navigator.close(route)
        }
    }

    private fun log(form: SetEntryUiState) {
        val entry = form.entry ?: return
        waiting()?.completeSet(entry)
        navigator.close(route)
    }

    /** The workout, while the set this sheet is for is the one in hand. A second tap finds it already in. */
    private fun waiting(): WorkoutSession? =
        holder.session.value?.takeIf {
            val workout = it.workout.value
            workout.phase == WorkoutPhase.Working && workout.logged.size == route.logged
        }

    private fun form(workout: Workout, imperial: Boolean): SetEntryUiState {
        val suggestedKg = workout.suggestedWeightKg
        return SetEntryUiState(
            exerciseName = workout.current?.name.orEmpty(),
            setNumber = workout.setNumber,
            imperial = imperial,
            kind = workout.suggestedKind,
            stepped = LiftMath.shown(suggestedKg ?: 0.0, imperial),
            isBodyweight = suggestedKg == 0.0,
            reps = workout.suggestedReps.coerceIn(SetEntryUiState.REPS),
            suggestion = workout.nextSetForCurrent?.reason,
            lastTime = workout.lastTimeForCurrent,
            isLoaded = true,
        )
    }

    private fun change(form: SetEntryUiState) {
        mutable.value = form
        saved[KIND] = form.kind.name
        saved[STEPPED] = form.stepped
        saved[TYPED] = form.typed
        saved[BODYWEIGHT] = form.isBodyweight
        saved[REPS] = form.reps
        saved[RESERVE] = form.rir
    }

    private fun SetEntryUiState.restored(): SetEntryUiState {
        val kind = saved.get<String>(KIND) ?: return this
        return copy(
            kind = SetKind.valueOf(kind),
            stepped = saved[STEPPED] ?: stepped,
            typed = saved[TYPED],
            isBodyweight = saved[BODYWEIGHT] ?: isBodyweight,
            reps = saved[REPS] ?: reps,
            rir = saved[RESERVE],
        )
    }

    @AssistedFactory
    interface Factory {
        fun create(route: Sheet.SetEntry): SetEntryViewModel
    }

    private companion object {
        const val KIND = "kind"
        const val STEPPED = "stepped"
        const val TYPED = "typed"
        const val BODYWEIGHT = "bodyweight"
        const val REPS = "reps"
        const val RESERVE = "reserve"
    }
}

private fun SetEntryUiState.stepped(up: Boolean): SetEntryUiState {
    val most = LiftMath.shown(LiftMath.MOST_KG, imperial)
    val to = (weight ?: 0.0) + if (up) step else -step
    return copy(stepped = to.coerceIn(0.0, most), typed = null)
}
