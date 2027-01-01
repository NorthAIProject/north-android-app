package com.fernandocorreia.khepri.feature.crews.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewLiveEvent
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewSpace
import com.fernandocorreia.khepri.feature.crews.domain.model.NotifyLevel
import java.time.Instant
import kotlinx.coroutines.flow.Flow

/** The place a crew talks in. A crew you are not in does not exist. */
interface CrewSpaceRepository {
    /** The crew as it was last read; null when it never was. */
    suspend fun stored(crewId: String): CrewSpace?

    suspend fun space(crewId: String): Outcome<CrewSpace>

    /** A null [mutedUntil] lifts the mute. */
    suspend fun setNotify(crewId: String, notify: NotifyLevel, mutedUntil: Instant?): Outcome<Unit>

    /**
     * What happens in the crew while it is collected, connecting again for as long as it takes. Never fails. Ends after
     * [CrewLiveEvent.Removed] with nobody named, when the server refuses the stream.
     */
    fun live(crewId: String): Flow<CrewLiveEvent>
}
