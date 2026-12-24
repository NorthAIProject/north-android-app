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
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.HabitArea
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.ChangeCare
import com.fernandocorreia.khepri.feature.wellbeing.ui.form.FormSave
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.DayOfWeek
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HabitUiState(
    val name: String = "",
    val area: HabitArea = HabitArea.Health,
    val days: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
    val choosingArea: Boolean = false,
    val saving: Boolean = false,
    val error: AppError? = null,
) {
    val save: FormSave
        get() = FormSave(name.isNotBlank() && days.isNotEmpty(), saving, error)
}

sealed interface HabitEvent {
    data class Name(val text: String) : HabitEvent

    data class AreaMenu(val open: Boolean) : HabitEvent

    data class Area(val area: HabitArea) : HabitEvent

    data class Day(val day: DayOfWeek) : HabitEvent

    data object Save : HabitEvent

    data object Cancel : HabitEvent
}

/** iOS `HabitSheet`. What was typed comes back after process death. */
@HiltViewModel
class HabitViewModel
@Inject
constructor(
    private val changeCare: ChangeCare,
    private val navigator: Navigator,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val mutable =
        MutableStateFlow(
            HabitUiState(
                name = saved[NAME] ?: "",
                area = saved.get<String>(AREA)?.let(HabitArea::valueOf) ?: HabitArea.Health,
                days = saved.days(DAYS),
            )
        )
    val state: StateFlow<HabitUiState> = mutable.asStateFlow()

    fun onEvent(event: HabitEvent) {
        if (mutable.value.saving) return
        when (event) {
            is HabitEvent.Name -> edit { copy(name = event.text) }
            is HabitEvent.AreaMenu -> edit { copy(choosingArea = event.open) }
            is HabitEvent.Area -> edit { copy(area = event.area, choosingArea = false) }
            is HabitEvent.Day -> edit { copy(days = days.toggled(event.day)) }
            HabitEvent.Save -> if (mutable.value.save.canSave) save(mutable.value)
            HabitEvent.Cancel -> navigator.close(Sheet.NewHabit)
        }
    }

    private fun edit(change: HabitUiState.() -> HabitUiState) {
        mutable.update { it.change() }
        val form = mutable.value
        saved[NAME] = form.name
        saved[AREA] = form.area.name
        saved.keepDays(DAYS, form.days)
    }

    private fun save(form: HabitUiState) {
        mutable.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            val habit = CareChange.AddHabit(form.name.trim(), form.area, form.days.map(::daysFromSunday).toSet())
            when (val answer = changeCare(habit)) {
                is Outcome.Ok -> navigator.close(Sheet.NewHabit)
                is Outcome.Err -> mutable.update { it.copy(saving = false, error = answer.error.shown()) }
            }
        }
    }

    private companion object {
        const val NAME = "habit-name"
        const val AREA = "habit-area"
        const val DAYS = "habit-days"
    }
}

/** The days kept under [key], or all seven when none were. */
internal fun SavedStateHandle.days(key: String): Set<DayOfWeek> =
    get<IntArray>(key)?.map(DayOfWeek::of)?.toSet() ?: DayOfWeek.entries.toSet()

internal fun SavedStateHandle.keepDays(key: String, days: Set<DayOfWeek>) {
    set(key, days.map { it.value }.toIntArray())
}
