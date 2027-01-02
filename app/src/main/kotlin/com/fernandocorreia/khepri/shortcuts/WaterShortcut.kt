package com.fernandocorreia.khepri.shortcuts

import com.fernandocorreia.khepri.core.common.DayAtAGlance
import com.fernandocorreia.khepri.core.common.SessionOutlook
import com.fernandocorreia.khepri.core.common.SessionReading
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.widgets.domain.model.TapState
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.LogGlass
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.settled
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/** Logs a glass without opening the app, and what there is to say about it (iOS `LogWaterIntent`). */
class WaterShortcut
@Inject
constructor(private val session: SessionReading, private val logGlass: LogGlass, private val day: DayAtAGlance) {
    /** Null when a glass was being logged already: that one is told about. */
    suspend operator fun invoke(): WaterSaid? =
        when (session.settled(SESSION_LIMIT)) {
            SessionOutlook.SignedOut,
            SessionOutlook.Onboarding -> WaterSaid.SignInFirst
            SessionOutlook.SignedIn -> log()
            SessionOutlook.Reading,
            SessionOutlook.Unavailable -> WaterSaid.NotSaved
        }

    private suspend fun log(): WaterSaid? =
        when (logGlass()) {
            TapState.Idle -> logged()
            TapState.Saving -> null
            TapState.GlassNotSaved,
            TapState.CheckInNotSaved -> WaterSaid.NotSaved
        }

    /**
     * A session that turned out to be over ends the same way as a glass that was saved: a widget then redraws itself.
     */
    private suspend fun logged(): WaterSaid {
        if (session.settled(SESSION_LIMIT) != SessionOutlook.SignedIn) return WaterSaid.SignInFirst
        return WaterSaid.Logged(LogGlass.GLASS_ML, (day.read() as? Outcome.Ok)?.value?.waterMl)
    }

    private companion object {
        val SESSION_LIMIT = 8.seconds
    }
}

sealed interface WaterSaid {
    /** [today] is null when the day could not be read again. */
    data class Logged(val ml: Int, val today: Int?) : WaterSaid

    data object NotSaved : WaterSaid

    data object SignInFirst : WaterSaid
}
