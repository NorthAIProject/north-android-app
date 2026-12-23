package com.fernandocorreia.khepri.feature.training.ui.activity

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.feature.training.domain.model.ActivityLog
import com.fernandocorreia.khepri.feature.training.domain.usecase.LogActivity
import com.fernandocorreia.khepri.feature.training.domain.usecase.ObserveActivity
import com.fernandocorreia.khepri.feature.training.domain.usecase.RefreshActivity
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** iOS `LogActivitySheet`: what, when, how long and how far. The form comes back after process death. */
@HiltViewModel
class LogActivityViewModel
@Inject
constructor(
    private val observe: ObserveActivity,
    private val refresh: RefreshActivity,
    private val log: LogActivity,
    private val navigator: Navigator,
    private val clock: Clock,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val mutable = MutableStateFlow(restored())
    val state: StateFlow<LogActivityUiState> = mutable.asStateFlow()

    init {
        viewModelScope.launch { loadKinds() }
    }

    fun onEvent(event: LogActivityEvent) {
        if (mutable.value.saving) return
        when (event) {
            is LogActivityEvent.Kind -> edit(CODE, event.code) { copy(code = event.code) }
            is LogActivityEvent.Date -> start { event.date.atTime(toLocalTime()) }
            is LogActivityEvent.Time -> start { toLocalDate().atTime(event.time) }
            is LogActivityEvent.Minutes -> edit(MINUTES, event.count) { copy(minutes = event.count) }
            is LogActivityEvent.Distance -> edit(DISTANCE, event.text) { copy(distance = event.text) }
            LogActivityEvent.Save -> if (mutable.value.canSave) save()
            LogActivityEvent.Cancel -> navigator.close(Sheet.LogActivity)
        }
    }

    private fun restored(): LogActivityUiState {
        val now = LocalDateTime.now(clock)
        val empty = LogActivityUiState(startedAt = now.minusHours(1), now = now)
        return empty.copy(
            startedAt = saved.get<String>(STARTED)?.let(LocalDateTime::parse) ?: empty.startedAt,
            code = saved[CODE],
            minutes = saved[MINUTES] ?: empty.minutes,
            distance = saved[DISTANCE] ?: empty.distance,
        )
    }

    /** The history under the sheet has them already; after process death they are read again. */
    private suspend fun loadKinds() {
        val failed = if (observe().first() == null) refresh() as? Outcome.Err else null
        val kinds = observe().first()?.value?.kinds.orEmpty()
        mutable.update { it.copy(kinds = kinds, error = failed?.error) }
    }

    private fun edit(key: String, value: Any, change: LogActivityUiState.() -> LogActivityUiState) {
        saved[key] = value
        mutable.update { it.change() }
    }

    /** A start that is still to come becomes now. */
    private fun start(pick: LocalDateTime.() -> LocalDateTime) {
        val now = LocalDateTime.now(clock)
        val picked = minOf(mutable.value.startedAt.pick(), now)
        edit(STARTED, picked.toString()) { copy(startedAt = picked, now = now) }
    }

    private fun save() {
        val form = mutable.value
        val started: Instant = form.startedAt.atZone(clock.zone).toInstant()
        val activity = ActivityLog(form.code ?: return, started, form.minutes, kilometres(form.distance))
        mutable.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            when (val outcome = log(activity)) {
                is Outcome.Ok -> navigator.close(Sheet.LogActivity)
                is Outcome.Err -> mutable.update { it.copy(saving = false, error = outcome.error.shown()) }
            }
        }
    }

    private fun AppError.shown() = takeUnless { it is AppError.SignedOut }

    private companion object {
        const val CODE = "code"
        const val STARTED = "started"
        const val MINUTES = "minutes"
        const val DISTANCE = "distance"
    }
}
