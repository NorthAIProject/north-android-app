package com.fernandocorreia.khepri.feature.checkins.ui.earlier

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.ActionState
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.checkins.domain.model.SavedCheckIn
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.LoadCheckInGoals
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.LoadCheckIns
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.UpdateCheckIn
import com.fernandocorreia.khepri.feature.checkins.ui.today.CheckInDraft
import com.fernandocorreia.khepri.feature.checkins.ui.today.CheckInEvent
import com.fernandocorreia.khepri.feature.checkins.ui.today.SavedDraft
import com.fernandocorreia.khepri.feature.checkins.ui.today.withGoalOf
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch

/**
 * iOS's "Edit Check-in" sheet: an earlier day in the form today's check-in is filed with. What was typed survives
 * process death, and stays when the save fails, also when the day was deleted elsewhere meanwhile.
 */
@HiltViewModel(assistedFactory = EditCheckInViewModel.Factory::class)
class EditCheckInViewModel
@AssistedInject
constructor(
    @Assisted private val route: Sheet.EditCheckIn,
    private val loadCheckIns: LoadCheckIns,
    private val loadGoals: LoadCheckInGoals,
    private val updateCheckIn: UpdateCheckIn,
    private val navigator: Navigator,
    saved: SavedStateHandle,
) : ViewModel() {
    private val typed = SavedDraft(saved)
    private val mutableState = MutableStateFlow(EditCheckInUiState())
    val state: StateFlow<EditCheckInUiState> = mutableState.asStateFlow()

    init {
        launchLoad()
    }

    fun onEvent(event: EditCheckInEvent) {
        if (mutableState.value.save == ActionState.Running) return
        when (event) {
            is EditCheckInEvent.Form -> onForm(event.event)
            EditCheckInEvent.Retry -> launchLoad()
            EditCheckInEvent.Cancel -> navigator.close(route)
        }
    }

    private fun onForm(event: CheckInEvent.Form) {
        when (event) {
            CheckInEvent.Save -> save()
            is CheckInEvent.GoalMenu -> mutableState.update { it.copy(goalMenuOpen = event.open) }
            is CheckInEvent.Field ->
                typed.keep(
                    mutableState.updateAndGet { it.copy(draft = it.draft.with(event), goalMenuOpen = false) }.draft
                )
        }
    }

    private fun launchLoad() {
        mutableState.value = EditCheckInUiState()
        viewModelScope.launch {
            when (val answer = loadCheckIns()) {
                is Outcome.Ok -> {
                    val listed = answer.value.earlier + listOfNotNull(answer.value.today)
                    show(listed.firstOrNull { it.id == route.id })
                }
                is Outcome.Err -> mutableState.value = EditCheckInUiState(unread = answer.error.shown())
            }
        }
    }

    /**
     * The goal the check-in is about stays chosen without the goals, or when it is no longer active. The server refuses
     * an inactive one, so such a day is saved only once another goal, or none, is picked.
     */
    private suspend fun show(checkIn: SavedCheckIn?) {
        if (checkIn == null) return navigator.close(route)
        val goals = (loadGoals() as? Outcome.Ok)?.value.orEmpty()
        mutableState.value =
            EditCheckInUiState(
                checkIn,
                goals = goals.withGoalOf(checkIn),
                draft = typed.read() ?: CheckInDraft.of(checkIn),
            )
    }

    private fun save() {
        val asked = mutableState.value
        if (asked.checkIn == null) return
        mutableState.value = asked.copy(save = ActionState.Running)
        viewModelScope.launch {
            when (val answer = updateCheckIn(route.id, asked.draft.toForm())) {
                is Outcome.Ok -> navigator.close(route)
                is Outcome.Err -> mutableState.update { it.copy(save = ActionState.Failed(answer.error)) }
            }
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(route: Sheet.EditCheckIn): EditCheckInViewModel
    }
}
