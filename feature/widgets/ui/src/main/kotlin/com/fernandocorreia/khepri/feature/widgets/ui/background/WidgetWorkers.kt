package com.fernandocorreia.khepri.feature.widgets.ui.background

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.fernandocorreia.khepri.core.common.SessionOutlook
import com.fernandocorreia.khepri.core.common.SessionReading
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.LetGoOfMood
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.RefreshGlance
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.WidgetBoard
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.settled
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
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
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        if (session.settled(SESSION_LIMIT) == SessionOutlook.SignedIn) refresh()
        board.redraw()
        return Result.success()
    }

    private companion object {
        val SESSION_LIMIT = 30.seconds
    }
}

/** Glance has no timeline: this is what takes a half-made check-in back to the mood. */
@HiltWorker
internal class MoodLapseWorker
@AssistedInject
constructor(
    @Assisted context: Context,
    @Assisted parameters: WorkerParameters,
    private val letGo: LetGoOfMood,
    private val board: WidgetBoard,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        letGo()
        board.redraw()
        return Result.success()
    }
}
