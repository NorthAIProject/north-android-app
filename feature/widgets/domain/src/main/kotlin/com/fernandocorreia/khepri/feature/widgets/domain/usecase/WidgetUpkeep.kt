package com.fernandocorreia.khepri.feature.widgets.domain.usecase

import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.SessionOutlook
import com.fernandocorreia.khepri.core.common.SessionReading
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.DataScope
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

/** The widgets on the home screen. */
interface WidgetBoard {
    fun isEmpty(): Boolean

    /** Draws them from what is stored. */
    suspend fun redraw()

    /** Reads everything again, also when this process ends first, and draws them. Takes the place of one waiting. */
    fun refreshSoon(after: Duration = Duration.ZERO)

    /** Goes back to the mood question [at] that moment or a little later. */
    fun lapseMood(at: Instant)

    /** Takes the day off the home screen [at] its end or a little later: nothing else draws at midnight. */
    fun endDay(at: Instant)
}

/** Keeps the widgets in step with the app, while there are any (iOS `WidgetCenter.reloadAllTimelines`). */
class WidgetUpkeep
@Inject
constructor(
    private val session: SessionReading,
    private val bus: DataChangeBus,
    private val board: WidgetBoard,
) {
    /**
     * Runs for as long as the process. The first thing said about the session counts as a change: a process that ended
     * in the middle of a sign-out left the account's numbers on the home screen.
     */
    suspend fun follow(): Unit = coroutineScope {
        launch {
            session.outlook.filter { it != SessionOutlook.Reading }.collect { if (!board.isEmpty()) board.redraw() }
        }
        launch { bus.reloads(DataScope.Day, DataScope.Training).collect { refresh() } }
    }

    /** The app was left: what was done in it may have changed the day in ways it does not announce. */
    fun refresh() {
        if (!board.isEmpty()) board.refreshSoon()
    }
}
