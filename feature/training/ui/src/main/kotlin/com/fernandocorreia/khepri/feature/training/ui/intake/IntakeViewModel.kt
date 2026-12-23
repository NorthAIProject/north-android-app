package com.fernandocorreia.khepri.feature.training.ui.intake

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.feature.training.domain.model.TrainingIntake
import com.fernandocorreia.khepri.feature.training.domain.usecase.CreatePlan
import com.fernandocorreia.khepri.feature.training.domain.usecase.LoadIntake
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * iOS `IntakeSheet`: the questions a plan is built from, starting with the answers the last one was. What was answered
 * before those came stays. The plan goes on being built when the sheet or the app is left, and is followed when done.
 */
@HiltViewModel
class IntakeViewModel
@Inject
constructor(
    private val lastIntake: LoadIntake,
    private val createPlan: CreatePlan,
    private val navigator: Navigator,
    saved: SavedStateHandle,
) : ViewModel() {
    private val draft = IntakeDraft(saved)
    private val mutable = MutableStateFlow(IntakeUiState().let { it.copy(form = draft.read(it.form)) })
    val state: StateFlow<IntakeUiState> = mutable.asStateFlow()

    init {
        if (!draft.isPrefilled) viewModelScope.launch { prefill() }
    }

    fun onEvent(event: IntakeEvent) {
        if (mutable.value.creating) return
        when (event) {
            is IntakeEvent.Goal -> edit(IntakeField.Goal) { copy(goal = event.text) }
            is IntakeEvent.Experience -> edit(IntakeField.Experience) { copy(experience = event.value) }
            is IntakeEvent.Days -> edit(IntakeField.Days) { copy(daysPerWeek = event.count) }
            is IntakeEvent.Minutes -> edit(IntakeField.Minutes) { copy(sessionMinutes = event.count) }
            is IntakeEvent.Limitations -> edit(IntakeField.Limitations) { copy(limitations = event.text) }
            is IntakeEvent.Weekday ->
                edit(IntakeField.Weekdays) {
                    copy(weekdays = weekdays.having(event.weekday, event.weekday !in weekdays))
                }
            is IntakeEvent.Equipment ->
                edit(IntakeField.Equipment) { copy(equipment = equipment.having(event.value, event.isOn)) }
            IntakeEvent.Create -> if (mutable.value.canCreate) create()
            IntakeEvent.Cancel -> navigator.close(Sheet.NewPlan)
        }
    }

    private fun edit(field: IntakeField, change: TrainingIntake.() -> TrainingIntake) {
        draft.touch(field)
        show(mutable.value.form.change())
    }

    private fun show(form: TrainingIntake) {
        draft.write(form)
        mutable.update { it.copy(form = form) }
    }

    /** With no last answers, or none that could be read, the form starts from its own. */
    private suspend fun prefill() {
        val last = (lastIntake() as? Outcome.Ok)?.value
        if (last != null && !mutable.value.creating) show(mutable.value.form.filledFrom(last, draft.touched))
        draft.isPrefilled = true
    }

    private fun create() {
        val asked = mutable.value.run { form.copy(daysPerWeek = trainingDays) }
        mutable.update { it.copy(creating = true, error = null) }
        viewModelScope.launch {
            when (val outcome = createPlan(asked)) {
                is Outcome.Ok -> navigator.close(Sheet.NewPlan)
                is Outcome.Err -> mutable.update { it.copy(creating = false, error = outcome.error) }
            }
        }
    }
}

private fun Set<String>.having(value: String, isIn: Boolean) = if (isIn) this + value else this - value
