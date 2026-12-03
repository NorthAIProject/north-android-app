package com.fernandocorreia.khepri.feature.today.ui.today

import com.fernandocorreia.khepri.core.ui.ActionState
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.today.domain.model.Day
import com.fernandocorreia.khepri.feature.today.domain.model.DayTrends
import com.fernandocorreia.khepri.feature.today.domain.model.Today
import com.fernandocorreia.khepri.feature.today.ui.myday.DaySheet
import java.time.Instant
import java.time.LocalDate

/**
 * The Today tab: Today's snapshot, the day My Day shows ([date], today unless stepped back), and [stale] while Today
 * shows what was stored after a failed refresh, or from an earlier day. [stale] is the screen's one staleness signal;
 * `Content.staleSince` stays unset here.
 */
data class TodayUiState(
    val today: Loadable<Today> = Loadable.Loading,
    val day: Loadable<Day> = Loadable.Loading,
    /**
     * iOS `DayStore.trends`: not tied to [date]; a failed refresh keeps what loaded, and one with nothing shows none.
     */
    val trends: Loadable<DayTrends> = Loadable.Loading,
    val date: LocalDate,
    /** The calendar day now, from the app clock: the header's date. */
    val calendarDay: LocalDate = date,
    val isToday: Boolean = true,
    val stale: Staleness? = null,
    /**
     * The open My Day sheet (it survives a configuration change and process death) and the fast write: Running until
     * the day has reloaded after it, [ActionState.Failed] shown inside the fast sheet until it closes or another write
     * starts. The day stays on screen either way.
     */
    val sheet: DaySheet = DaySheet(),
)

/**
 * Today on screen was fetched at [fetchedAt]: shown after a failed refresh ([offline]), and also while a refresh runs
 * when it is from an earlier day, so yesterday's numbers never read as today's.
 */
data class Staleness(val fetchedAt: Instant, val offline: Boolean)
