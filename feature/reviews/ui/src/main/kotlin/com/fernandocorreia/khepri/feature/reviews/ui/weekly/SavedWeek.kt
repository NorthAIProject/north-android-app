package com.fernandocorreia.khepri.feature.reviews.ui.weekly

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeekDraft
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeekVolume
import java.time.LocalDate

private const val STEP = "week-step"
private const val PRIORITIES = "week-priorities"
private const val ORDER = "week-order"
private const val VOLUME = "week-volume"
private const val PLANNING = "week-planning"

internal var SavedStateHandle.step: WeekStep
    get() = get<String>(STEP)?.let(WeekStep::valueOf) ?: WeekStep.Week
    set(value) = set(STEP, value.name)

/** What was chosen and not saved before the process ended; null when nothing was. */
internal var SavedStateHandle.draft: WeekDraft?
    get() =
        get<String>(PLANNING)?.let { planning ->
            WeekDraft(
                LocalDate.parse(planning),
                get<ArrayList<String>>(PRIORITIES).orEmpty(),
                get<ArrayList<String>>(ORDER).orEmpty(),
                WeekVolume.valueOf(checkNotNull(get<String>(VOLUME))),
            )
        }
    set(value) {
        set(PLANNING, value?.planning?.toString())
        set(PRIORITIES, value?.let { ArrayList(it.priorities) })
        set(ORDER, value?.let { ArrayList(it.goalOrder) })
        set(VOLUME, value?.volume?.name)
    }
