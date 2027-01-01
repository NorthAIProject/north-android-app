package com.fernandocorreia.khepri.feature.crews.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.crews.domain.model.ChannelPlace
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewLiveEvent
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewMessage
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewSpace
import com.fernandocorreia.khepri.feature.crews.domain.model.MessagePage
import com.fernandocorreia.khepri.feature.crews.domain.model.NotifyLevel
import com.fernandocorreia.khepri.feature.crews.domain.model.Reaction
import com.fernandocorreia.khepri.feature.crews.domain.model.ReportReason
import com.fernandocorreia.khepri.feature.crews.domain.repository.CrewMessagesRepository
import com.fernandocorreia.khepri.feature.crews.domain.repository.CrewSpaceRepository
import com.fernandocorreia.khepri.feature.crews.domain.repository.PageCursor
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class LoadCrewSpace @Inject constructor(private val repository: CrewSpaceRepository) {
    suspend operator fun invoke(crewId: String): Outcome<CrewSpace> = repository.space(crewId)

    suspend fun stored(crewId: String): CrewSpace? = repository.stored(crewId)
}

/** What happens in a crew while it is collected. */
class FollowCrew @Inject constructor(private val repository: CrewSpaceRepository) {
    operator fun invoke(crewId: String): Flow<CrewLiveEvent> = repository.live(crewId)
}

class SetCrewNotify
@Inject
constructor(private val repository: CrewSpaceRepository, private val writes: AccountWrites) {
    suspend operator fun invoke(crewId: String, notify: NotifyLevel, mutedUntil: Instant?): Outcome<Unit> = writes.run {
        repository.setNotify(crewId, notify, mutedUntil)
    }
}

/** Reads a channel. */
class ReadChannel @Inject constructor(private val repository: CrewMessagesRepository) {
    suspend fun stored(place: ChannelPlace): MessagePage? = repository.stored(place.crewId, place.channelId)

    suspend fun page(place: ChannelPlace, cursor: PageCursor): Outcome<MessagePage> =
        repository.page(place.crewId, place.channelId, cursor)

    suspend fun message(place: ChannelPlace, id: String): Outcome<CrewMessage> = repository.message(place.crewId, id)

    suspend fun pins(place: ChannelPlace): Outcome<List<CrewMessage>> = repository.pins(place.crewId, place.channelId)
}

/** Changes messages. Each change outlives the screen. */
class ChangeMessage
@Inject
constructor(private val repository: CrewMessagesRepository, private val writes: AccountWrites) {
    suspend fun edit(crewId: String, id: String, body: String): Outcome<CrewMessage> = writes.run {
        repository.edit(crewId, id, body)
    }

    suspend fun delete(crewId: String, id: String): Outcome<Unit> = writes.run { repository.delete(crewId, id) }

    suspend fun react(crewId: String, id: String, reaction: Reaction, on: Boolean): Outcome<Unit> = writes.run {
        repository.react(crewId, id, reaction, on)
    }

    suspend fun pin(crewId: String, id: String, on: Boolean): Outcome<Unit> = writes.run {
        repository.pin(crewId, id, on)
    }

    suspend fun report(crewId: String, id: String, reason: ReportReason, note: String?): Outcome<Unit> = writes.run {
        repository.report(crewId, id, reason, note?.trim()?.takeIf(String::isNotEmpty))
    }

    suspend fun markRead(place: ChannelPlace, seq: Long): Outcome<Unit> = writes.run {
        repository.markRead(place.crewId, place.channelId, seq)
    }
}
