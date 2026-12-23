package com.fernandocorreia.khepri.feature.training.ui.prescription

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.feature.training.domain.model.PlanEdit
import com.fernandocorreia.khepri.feature.training.domain.usecase.EditPlan
import com.fernandocorreia.khepri.feature.training.domain.usecase.ObserveTraining
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class PrescriptionUiState(
    val name: String = "",
    val sets: Int = 3,
    val reps: String = "",
    val restSeconds: Int = 90,
    val isLoaded: Boolean = false,
) {
    val canSave: Boolean
        get() = isLoaded && reps.isNotBlank()

    companion object {
        val SETS = 1..12
        val REST = 0..600
        const val REST_STEP = 15
    }
}

sealed interface PrescriptionEvent {
    data class Sets(val count: Int) : PrescriptionEvent

    data class Reps(val text: String) : PrescriptionEvent

    data class Rest(val seconds: Int) : PrescriptionEvent

    data object Save : PrescriptionEvent

    data object Cancel : PrescriptionEvent
}

/** iOS `PrescriptionSheet`. It starts from the plan as written, not from what a lighter week asks for. */
@HiltViewModel(assistedFactory = PrescriptionViewModel.Factory::class)
class PrescriptionViewModel
@AssistedInject
constructor(
    @Assisted private val route: Sheet.Prescription,
    observe: ObserveTraining,
    private val edit: EditPlan,
    private val navigator: Navigator,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val mutable = MutableStateFlow(PrescriptionUiState())
    val state: StateFlow<PrescriptionUiState> = mutable.asStateFlow()

    init {
        viewModelScope.launch {
            val plan = observe().filterNotNull().first().value.detail(route.planId)
            val exercise = plan?.days?.getOrNull(route.day)?.exercises?.getOrNull(route.index)
            if (exercise == null) {
                navigator.close(route)
            } else {
                mutable.value =
                    PrescriptionUiState(
                        name = exercise.name,
                        sets = saved[SETS] ?: exercise.sets.coerceIn(PrescriptionUiState.SETS),
                        reps = saved[REPS] ?: exercise.reps,
                        restSeconds = saved[REST] ?: exercise.restSeconds.coerceIn(PrescriptionUiState.REST),
                        isLoaded = true,
                    )
            }
        }
    }

    fun onEvent(event: PrescriptionEvent) {
        when (event) {
            is PrescriptionEvent.Sets -> change(mutable.value.copy(sets = event.count))
            is PrescriptionEvent.Reps -> change(mutable.value.copy(reps = event.text))
            is PrescriptionEvent.Rest -> change(mutable.value.copy(restSeconds = event.seconds))
            PrescriptionEvent.Save -> save()
            PrescriptionEvent.Cancel -> navigator.close(route)
        }
    }

    private fun change(form: PrescriptionUiState) {
        mutable.value = form
        saved[SETS] = form.sets
        saved[REPS] = form.reps
        saved[REST] = form.restSeconds
    }

    private fun save() {
        val form = mutable.value
        if (!form.canSave) return
        val change = PlanEdit.Prescribe(route.day, route.index, form.sets, form.reps.trim(), form.restSeconds)
        viewModelScope.launch { edit(route.planId, change) }
        navigator.close(route)
    }

    @AssistedFactory
    interface Factory {
        fun create(route: Sheet.Prescription): PrescriptionViewModel
    }

    private companion object {
        const val SETS = "sets"
        const val REPS = "reps"
        const val REST = "rest"
    }
}
