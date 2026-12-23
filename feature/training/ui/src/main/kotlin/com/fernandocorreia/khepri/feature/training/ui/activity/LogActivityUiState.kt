package com.fernandocorreia.khepri.feature.training.ui.activity

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.feature.training.domain.model.ActivityKind
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** [startedAt] is in the phone's zone, as iOS's date picker, and never after [now]. */
data class LogActivityUiState(
    val startedAt: LocalDateTime,
    val now: LocalDateTime,
    val kinds: List<ActivityKind> = emptyList(),
    val code: String? = null,
    val minutes: Int = 30,
    val distance: String = "",
    val saving: Boolean = false,
    val error: AppError? = null,
) {
    val isDistanceValid: Boolean
        get() = distance.isBlank() || kilometres(distance) != null

    /** The kinds could not be read, and there is nothing to choose from without them. */
    val canRetry: Boolean
        get() = kinds.isEmpty() && error != null

    val canSave: Boolean
        get() = code != null && isDistanceValid && !saving

    companion object {
        val MINUTES = 1..600
        const val MINUTES_STEP = 5
    }
}

sealed interface LogActivityEvent {
    data class Kind(val code: String) : LogActivityEvent

    data class Date(val date: LocalDate) : LogActivityEvent

    data class Time(val time: LocalTime) : LogActivityEvent

    data class Minutes(val count: Int) : LogActivityEvent

    data class Distance(val text: String) : LogActivityEvent

    /** Reads the kinds again. */
    data object Retry : LogActivityEvent

    data object Save : LogActivityEvent

    data object Cancel : LogActivityEvent
}

/** What was typed as a distance above zero, "5,2" or "5.2"; null when it is not one. */
internal fun kilometres(typed: String): Double? =
    typed.trim().takeIf(DECIMAL::matches)?.replace(',', '.')?.toDoubleOrNull()?.takeIf { it > 0 }

private val DECIMAL = Regex("""\d+([.,]\d*)?|[.,]\d+""")
