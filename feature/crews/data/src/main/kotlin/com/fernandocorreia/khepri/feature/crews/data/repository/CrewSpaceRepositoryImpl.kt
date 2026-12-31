package com.fernandocorreia.khepri.feature.crews.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.CrewsApi
import com.fernandocorreia.khepri.core.api.model.CrewNotifyRequestDto
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.core.network.apiCallUnit
import com.fernandocorreia.khepri.feature.crews.data.remote.CrewLiveStream
import com.fernandocorreia.khepri.feature.crews.data.remote.key
import com.fernandocorreia.khepri.feature.crews.data.remote.toSpace
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewLiveEvent
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewSpace
import com.fernandocorreia.khepri.feature.crews.domain.model.NotifyLevel
import com.fernandocorreia.khepri.feature.crews.domain.repository.CrewSpaceRepository
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

/** The space and the stream of iOS `CrewChatService`. */
internal class CrewSpaceRepositoryImpl
@Inject
constructor(private val crews: CrewsApi, private val stream: CrewLiveStream) : CrewSpaceRepository {
    override suspend fun space(crewId: String): Outcome<CrewSpace> =
        apiCall(map = { it.toSpace() }) { crews.getCrewSpace(crewId) }

    override suspend fun setNotify(crewId: String, notify: NotifyLevel, mutedUntil: Instant?): Outcome<Unit> =
        apiCallUnit {
            crews.setCrewNotifications(crewId, CrewNotifyRequestDto(notify.key, mutedUntil))
        }

    override fun live(crewId: String): Flow<CrewLiveEvent> = stream.events(crewId)
}
