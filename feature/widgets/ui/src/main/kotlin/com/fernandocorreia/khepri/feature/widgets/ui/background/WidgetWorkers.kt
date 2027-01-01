package com.fernandocorreia.khepri.feature.widgets.ui.background

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.fernandocorreia.khepri.core.common.AccountClock
import com.fernandocorreia.khepri.core.common.SessionOutlook
import com.fernandocorreia.khepri.core.common.SessionReading
import com.fernandocorreia.khepri.feature.widgets.domain.model.nextMidnight
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.LapseShown
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.RefreshGlance
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.WidgetBoard
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.settled
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.time.Clock
import kotlin.time.Duration.Companion.seconds

/** Reads what the widgets show. Never a failure or a retry: the next half hour is one. */
@HiltWorker
internal class WidgetRefreshWorker
@AssistedInject
constructor(
    @Assisted context: Context,
    @Assisted parameters: WorkerParameters,
    private val session: SessionReading,
    private val refresh: RefreshGlance,
    private val board: WidgetBoard,
    @AccountClock private val clock: Clock,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        if (session.settled(SESSION_LIMIT) == SessionOutlook.SignedIn) {
            refresh()
            board.endDay(clock.instant().nextMidnight(clock.zone))
        }
        board.redraw()
        return Result.success()
    }
}

/** Glance has no timeline: this takes a half-made check-in back to the mood, and a day that is over off the screen. */
@HiltWorker
internal class LapseWorker
@AssistedInject
constructor(
    @Assisted context: Context,
    @Assisted parameters: WorkerParameters,
    private val session: SessionReading,
    private val lapse: LapseShown,
    private val board: WidgetBoard,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val isDayOver = session.settled(SESSION_LIMIT) == SessionOutlook.SignedIn && lapse()
        board.redraw()
        if (isDayOver && !board.isEmpty()) board.refreshSoon()
        return Result.success()
    }
}

private val SESSION_LIMIT = 30.seconds
