package com.fernandocorreia.khepri.feature.widgets.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountClock
import com.fernandocorreia.khepri.core.common.SessionOutlook
import com.fernandocorreia.khepri.core.common.SessionReading
import com.fernandocorreia.khepri.feature.widgets.domain.model.Glance
import com.fernandocorreia.khepri.feature.widgets.domain.model.HeldMood
import com.fernandocorreia.khepri.feature.widgets.domain.model.TapState
import com.fernandocorreia.khepri.feature.widgets.domain.model.WidgetFace
import com.fernandocorreia.khepri.feature.widgets.domain.repository.WidgetRepository
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/** What the widgets show, from what is stored alone; nothing is asked of the server here. */
class WidgetFaces
@Inject
constructor(
    private val session: SessionReading,
    private val repository: WidgetRepository,
    private val taps: WidgetTaps,
    @AccountClock private val clock: Clock,
) {
    /** Null while the session is still being read: what was drawn last stays. */
    fun observe(): Flow<WidgetFace?> =
        combine(session.outlook, repository.glance(), repository.mood(), taps.state, ::face).distinctUntilChanged()

    private fun face(outlook: SessionOutlook, glance: Glance?, mood: HeldMood?, tap: TapState): WidgetFace? =
        when (outlook) {
            SessionOutlook.Reading -> null
            SessionOutlook.SignedOut,
            SessionOutlook.Onboarding -> WidgetFace.SignIn
            SessionOutlook.SignedIn,
            SessionOutlook.Unavailable ->
                if (glance?.date == LocalDate.now(clock)) WidgetFace.Day(glance, mood?.stillHeld(), tap)
                else WidgetFace.Unreachable
        }

    private fun HeldMood.stillHeld(): Int? = mood.takeIf { isHeld(clock.instant(), clock.zone) }
}
