package com.fernandocorreia.khepri.feature.wellbeing.ui.care

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.LoadedPage
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Care
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.CareChange
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.ChangeCare
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.LoadCare
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * iOS `CareScreen`. Every change answers with the whole page, so what shows is always the server's. The amount being
 * typed survives process death.
 */
@HiltViewModel
class CareViewModel
@Inject
constructor(
    private val load: LoadCare,
    private val changeCare: ChangeCare,
    private val navigator: Navigator,
    private val clock: Clock,
    bus: DataChangeBus,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val held = MutableStateFlow<Cached<Care>?>(null)
    /** Grows with each change's answer: a read that began before one is out of date. */
    private var answers = 0
    private val page = LoadedPage(held, ::read, clock, viewModelScope)
    private val own = MutableStateFlow(CareUiState(amount = saved[AMOUNT] ?: "", zone = clock.zone))
    val state: StateFlow<CareUiState> =
        combine(own, page.state) { own, page -> own.copy(page = page) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), own.value)

    init {
        viewModelScope.launch { bus.reloads(DataScope.Day).collect { page.reload() } }
    }

    fun onEvent(event: CareEvent) {
        when (event) {
            is CareEvent.Drink -> drink(event.ml)
            is CareEvent.Amount -> type(event.text)
            CareEvent.DrinkAmount -> own.value.amountMl?.let { drink(it, typed = own.value.amount) }
            is CareEvent.UndoDrink -> change(CareChange.UndoDrink(event.id), event.id, CarePart.Water)
            CareEvent.LogNight -> navigator.push(held.value.toSheet(clock))
            is CareEvent.MarkHabit -> change(CareChange.MarkHabit(event.id, event.done), event.id, CarePart.Habits)
            is CareEvent.DeleteHabit -> change(CareChange.DeleteHabit(event.id), event.id, CarePart.Habits)
            CareEvent.AddHabit -> navigator.push(Sheet.NewHabit)
            is CareEvent.SwitchReminder ->
                change(CareChange.SwitchReminder(event.id, event.on), event.id, CarePart.Reminders)
            is CareEvent.DeleteReminder -> change(CareChange.DeleteReminder(event.id), event.id, CarePart.Reminders)
            CareEvent.AddReminder -> navigator.push(Sheet.NewReminder)
            CareEvent.Refresh -> {
                own.update { it.copy(refusal = null) }
                page.refresh()
            }
            CareEvent.Back -> navigator.pop()
        }
    }

    private suspend fun read(): Outcome<Unit> {
        val before = answers
        return when (val answer = load()) {
            is Outcome.Ok -> {
                if (before == answers) show(answer.value)
                Outcome.Ok(Unit)
            }
            is Outcome.Err -> answer
        }
    }

    private fun show(care: Care) {
        held.value = Cached(care, clock.instant())
    }

    private fun type(text: String) {
        saved[AMOUNT] = text
        own.update { it.copy(amount = text) }
    }

    /** What was [typed] goes once it is in, unless something else was typed meanwhile. */
    private fun drink(ml: Int, typed: String? = null) =
        change(CareChange.AddDrink(ml), CareUiState.WATER, CarePart.Water) {
            if (typed != null && own.value.amount == typed) type("")
        }

    /** Makes [change] unless the same [key] is still being changed. A refusal keeps the page, and has it read again. */
    private fun change(change: CareChange, key: String, part: CarePart, onDone: () -> Unit = {}) {
        if (key in own.value.pending) return
        own.update { it.copy(pending = it.pending + key, refusal = null) }
        viewModelScope.launch {
            val answer = changeCare(change)
            if (answer is Outcome.Ok) {
                answers++
                show(answer.value)
                onDone()
            }
            val error = (answer as? Outcome.Err)?.error
            if (error != null && error !is AppError.Network) page.reload()
            val refusal = error?.shown()?.takeUnless { change.isRemoval() && it is AppError.NotFound }
            own.update { it.copy(pending = it.pending - key, refusal = refusal?.let { CareRefusal(part, it) }) }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val AMOUNT = "care-amount"
    }
}

/** What is gone already is what a removal asked for. */
private fun CareChange.isRemoval() =
    this is CareChange.UndoDrink || this is CareChange.DeleteHabit || this is CareChange.DeleteReminder

private fun Cached<Care>?.toSheet(clock: Clock): Sheet.LogSleep {
    val night = this?.value?.lastNight ?: return Sheet.LogSleep()
    val readOn = LocalDate.ofInstant(fetchedAt, clock.zone).toString()
    return Sheet.LogSleep(night.minutes, night.quality, night.bedtime, night.wakeTime, night.notes, readOn)
}
