package com.fernandocorreia.khepri.feature.progress.ui.goals.form

import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.ui.DateDialog
import com.fernandocorreia.khepri.core.ui.DateRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SwitchRow
import java.time.LocalDate

/** A day that can be left out: [date] counts only when it is [on]. [isPicking] while its calendar is open. */
data class DayChoice(val on: Boolean, val date: LocalDate, val isPicking: Boolean = false) {
    val chosen: LocalDate?
        get() = date.takeIf { on }

    fun after(event: DayEvent): DayChoice =
        when (event) {
            is DayEvent.Switch -> copy(on = event.on)
            DayEvent.Open -> copy(isPicking = true)
            DayEvent.Dismiss -> copy(isPicking = false)
            is DayEvent.Pick -> copy(date = event.date, isPicking = false)
        }
}

sealed interface DayEvent {
    data class Switch(val on: Boolean) : DayEvent

    data object Open : DayEvent

    data object Dismiss : DayEvent

    data class Pick(val date: LocalDate) : DayEvent
}

/** The day kept under [key], or the [given] one (as ISO writes it), or [otherwise] switched off. */
internal fun SavedStateHandle.day(key: String, given: String?, otherwise: LocalDate): DayChoice {
    val date = get<String>(key) ?: given
    return DayChoice(get<Boolean>("$key-on") ?: (given != null), date?.let(LocalDate::parse) ?: otherwise)
}

internal fun SavedStateHandle.keep(key: String, day: DayChoice) {
    set(key, day.date.toString())
    set("$key-on", day.on)
}

/** A switch called [label], and the day under it once it is on. */
@Composable
internal fun DaySection(
    label: String,
    day: DayChoice,
    onEvent: (DayEvent) -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    GroupedSection(modifier) {
        SwitchRow(label, day.on, { onEvent(DayEvent.Switch(it)) }, Modifier.testTag("$tag-on"))
        if (day.on) DateRow(stringResource(R.string.by), day.date, onOpen = { onEvent(DayEvent.Open) }, tag = tag)
    }
}

/** The calendar of [day] while it is open, from [earliest] on; any day when there is none. */
@Composable
internal fun DayDialog(day: DayChoice, onEvent: (DayEvent) -> Unit, earliest: LocalDate? = null) {
    if (!day.isPicking) return
    DateDialog(
        day.date,
        latest = maxOf(day.date, earliest ?: day.date).plusYears(YEARS_AHEAD),
        onDismiss = { onEvent(DayEvent.Dismiss) },
        onPick = { onEvent(DayEvent.Pick(it)) },
        earliest = earliest ?: day.date.minusYears(YEARS_AHEAD),
    )
}

private const val YEARS_AHEAD = 20L
