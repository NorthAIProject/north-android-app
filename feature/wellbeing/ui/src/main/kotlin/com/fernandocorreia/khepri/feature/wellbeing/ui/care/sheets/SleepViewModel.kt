package com.fernandocorreia.khepri.feature.wellbeing.ui.care.sheets

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.CareChange
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Night
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.ChangeCare
import com.fernandocorreia.khepri.feature.wellbeing.ui.form.FormSave
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [total] minutes slept, kept as it was logged until a stepper is touched, and up to [maxHours]. */
data class SleepUiState(
    val total: Int = NEW_NIGHT,
    val quality: Int? = MIDDLE_QUALITY,
    val maxHours: Int = MAX_HOURS,
    val saving: Boolean = false,
    val error: AppError? = null,
) {
    val hours: Int
        get() = total / HOUR

    val minutes: Int
        get() = total % HOUR

    val save: FormSave
        get() = FormSave(total in 1..DAY, saving, error)

    fun withHours(hours: Int): SleepUiState = copy(total = hours * HOUR + minutes)

    /** A step from a length off the grid goes to the nearest one on it, in the direction of the step. */
    fun withMinutes(asked: Int): SleepUiState {
        val over = asked % MINUTE_STEP
        val snapped = if (asked > minutes || over == 0) asked - over else asked - over + MINUTE_STEP
        return copy(total = hours * HOUR + snapped)
    }

    companion object {
        const val HOUR = 60
        const val MINUTE_STEP = 5
        const val LAST_STEP = 55
        const val MAX_QUALITY = 5
        const val MIDDLE_QUALITY = 3
        const val NEW_NIGHT = 7 * HOUR + 30
        const val MAX_HOURS = 16
        private const val DAY = 24 * HOUR

        /** The night a sheet was opened on, or a new one. */
        fun of(route: Sheet.LogSleep): SleepUiState {
            val logged = route.minutes ?: return SleepUiState()
            return SleepUiState(logged, route.quality, maxOf(MAX_HOURS, logged / HOUR))
        }
    }
}

sealed interface SleepEvent {
    data class Hours(val hours: Int) : SleepEvent

    data class Minutes(val minutes: Int) : SleepEvent

    data class Quality(val quality: Int) : SleepEvent

    data object Save : SleepEvent

    data object Cancel : SleepEvent
}

/**
 * iOS `SleepSheet`, which starts from the night that was logged. The server replaces the whole night, so the bed time,
 * wake time and notes that the form does not show go back as they came. A sheet left open past midnight, or brought
 * back the next day, is about a new night: nothing of the old one goes with it.
 */
@HiltViewModel(assistedFactory = SleepViewModel.Factory::class)
class SleepViewModel
@AssistedInject
constructor(
    @Assisted private val route: Sheet.LogSleep,
    private val changeCare: ChangeCare,
    private val navigator: Navigator,
    private val clock: Clock,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val mutable =
        MutableStateFlow(
            if (isPast()) SleepUiState()
            else
                SleepUiState.of(route).let {
                    it.copy(total = saved[TOTAL] ?: it.total, quality = saved[QUALITY] ?: it.quality)
                }
        )
    val state: StateFlow<SleepUiState> = mutable.asStateFlow()

    fun onEvent(event: SleepEvent) {
        if (mutable.value.saving) return
        when (event) {
            is SleepEvent.Hours -> edit { withHours(event.hours) }
            is SleepEvent.Minutes -> edit { withMinutes(event.minutes) }
            is SleepEvent.Quality -> edit { copy(quality = event.quality) }
            SleepEvent.Save -> if (mutable.value.save.canSave) save(mutable.value)
            SleepEvent.Cancel -> navigator.close(route)
        }
    }

    private fun edit(change: SleepUiState.() -> SleepUiState) {
        mutable.update { it.change() }
        saved[TOTAL] = mutable.value.total
        saved[QUALITY] = mutable.value.quality
    }

    private fun isPast(): Boolean = route.readOn != null && route.readOn != LocalDate.now(clock).toString()

    private fun save(form: SleepUiState) {
        val night =
            if (isPast()) Night(form.total, form.quality)
            else Night(form.total, form.quality, route.bedtime, route.wakeTime, route.notes)
        mutable.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            when (val answer = changeCare(CareChange.LogNight(night))) {
                is Outcome.Ok -> navigator.close(route)
                is Outcome.Err -> mutable.update { it.copy(saving = false, error = answer.error.shown()) }
            }
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(route: Sheet.LogSleep): SleepViewModel
    }

    private companion object {
        const val TOTAL = "sleep-total"
        const val QUALITY = "sleep-quality"
    }
}
