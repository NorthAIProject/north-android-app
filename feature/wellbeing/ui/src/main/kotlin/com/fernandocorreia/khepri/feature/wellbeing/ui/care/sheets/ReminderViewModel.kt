package com.fernandocorreia.khepri.feature.wellbeing.ui.care.sheets

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.daysFromSunday
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.CareChange
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.ChangeCare
import com.fernandocorreia.khepri.feature.wellbeing.ui.form.FormSave
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.DayOfWeek
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A reminder needs a day: the server takes one with none as every day. */
data class ReminderUiState(
    val label: String = "",
    val time: LocalTime = LocalTime.of(EVENING, 0),
    val days: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
    val pickingTime: Boolean = false,
    val saving: Boolean = false,
    val error: AppError? = null,
) {
    val save: FormSave
        get() = FormSave(label.isNotBlank() && days.isNotEmpty(), saving, error)

    private companion object {
        const val EVENING = 19
    }
}

sealed interface ReminderEvent {
    data class Label(val text: String) : ReminderEvent

    data class TimePicker(val open: Boolean) : ReminderEvent

    data class Time(val time: LocalTime) : ReminderEvent

    data class Day(val day: DayOfWeek) : ReminderEvent

    data object Save : ReminderEvent

    data object Cancel : ReminderEvent
}

/** iOS `ReminderSheet`. What was typed comes back after process death. */
@HiltViewModel
class ReminderViewModel
@Inject
constructor(
    private val changeCare: ChangeCare,
    private val navigator: Navigator,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val mutable =
        MutableStateFlow(
            ReminderUiState().let {
                it.copy(
                    label = saved[LABEL] ?: "",
                    time = saved.get<Int>(TIME)?.let { at -> LocalTime.ofSecondOfDay(at.toLong()) } ?: it.time,
                    days = saved.days(DAYS),
                )
            }
        )
    val state: StateFlow<ReminderUiState> = mutable.asStateFlow()

    fun onEvent(event: ReminderEvent) {
        if (mutable.value.saving) return
        when (event) {
            is ReminderEvent.Label -> edit { copy(label = event.text) }
            is ReminderEvent.TimePicker -> edit { copy(pickingTime = event.open) }
            is ReminderEvent.Time -> edit { copy(time = event.time, pickingTime = false) }
            is ReminderEvent.Day -> edit { copy(days = days.toggled(event.day)) }
            ReminderEvent.Save -> if (mutable.value.save.canSave) save(mutable.value)
            ReminderEvent.Cancel -> navigator.close(Sheet.NewReminder)
        }
    }

    private fun edit(change: ReminderUiState.() -> ReminderUiState) {
        mutable.update { it.change() }
        val form = mutable.value
        saved[LABEL] = form.label
        saved[TIME] = form.time.toSecondOfDay()
        saved.keepDays(DAYS, form.days)
    }

    private fun save(form: ReminderUiState) {
        mutable.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            val days = form.days.map(::daysFromSunday).toSet()
            when (val answer = changeCare(CareChange.AddReminder(form.label.trim(), form.time, days))) {
                is Outcome.Ok -> navigator.close(Sheet.NewReminder)
                is Outcome.Err -> mutable.update { it.copy(saving = false, error = answer.error.shown()) }
            }
        }
    }

    private companion object {
        const val LABEL = "reminder-label"
        const val TIME = "reminder-time"
        const val DAYS = "reminder-days"
    }
}
