package com.fernandocorreia.khepri.feature.crews.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.CrewsApi
import com.fernandocorreia.khepri.core.api.endpoint.ModerationApi
import com.fernandocorreia.khepri.core.api.model.CrewEditMessageDto
import com.fernandocorreia.khepri.core.api.model.CrewReadRequestDto
import com.fernandocorreia.khepri.core.api.model.CrewReportRequestDto
import com.fernandocorreia.khepri.core.api.model.CrewSendMessageDto
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.core.network.apiCallUnit
import com.fernandocorreia.khepri.feature.crews.data.remote.toMessage
import com.fernandocorreia.khepri.feature.crews.data.remote.toPage
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewMessage
import com.fernandocorreia.khepri.feature.crews.domain.model.MessagePage
import com.fernandocorreia.khepri.feature.crews.domain.model.NewMessage
import com.fernandocorreia.khepri.feature.crews.domain.model.Reaction
import com.fernandocorreia.khepri.feature.crews.domain.model.ReportReason
import com.fernandocorreia.khepri.feature.crews.domain.repository.CrewMessagesRepository
import com.fernandocorreia.khepri.feature.crews.domain.repository.PageCursor
import javax.inject.Inject

/** The messages of iOS `CrewChatService`. */
@Suppress("TooManyFunctions") // One for each call.
internal class CrewMessagesRepositoryImpl
@Inject
constructor(
    private val crews: CrewsApi,
    private val moderation: ModerationApi,
    private val pages: CrewPages,
    private val unread: CrewUnreadCounts,
) : CrewMessagesRepository {
    override suspend fun stored(crewId: String, channelId: String): MessagePage? =
        pages.stored(CrewPages.channel(crewId, channelId))

    override suspend fun page(crewId: String, channelId: String, cursor: PageCursor): Outcome<MessagePage> =
        when (cursor) {
            PageCursor.Newest ->
                pages.ask(CrewPages.channel(crewId, channelId)) { crews.listCrewMessages(crewId, channelId) }
            is PageCursor.Before ->
                apiCall(map = { it.toPage() }) { crews.listCrewMessages(crewId, channelId, before = cursor.seq) }
            is PageCursor.After ->
                apiCall(map = { it.toPage() }) { crews.listCrewMessages(crewId, channelId, after = cursor.seq) }
        }

    override suspend fun message(crewId: String, id: String): Outcome<CrewMessage> =
        apiCall(map = { it.toMessage() }) { crews.getCrewMessage(crewId, id) }

    override suspend fun pins(crewId: String, channelId: String): Outcome<List<CrewMessage>> =
        apiCall(map = { list -> list.messages.map { it.toMessage() } }) { crews.listCrewPins(crewId, channelId) }

    override suspend fun send(crewId: String, channelId: String, message: NewMessage): Outcome<CrewMessage> =
        apiCall(map = { it.toMessage() }) {
            crews.sendCrewMessage(
                crewId,
                channelId,
                CrewSendMessageDto(message.body, replyToId = message.replyToId, clientId = message.clientId),
            )
        }

    override suspend fun edit(crewId: String, id: String, body: String): Outcome<CrewMessage> =
        apiCall(map = { it.toMessage() }) { crews.editCrewMessage(crewId, id, CrewEditMessageDto(body)) }

    override suspend fun delete(crewId: String, id: String): Outcome<Unit> = apiCallUnit {
        crews.deleteCrewMessage(crewId, id)
    }
        .also { if (it is Outcome.Ok) pages.forgetMessages(crewId) }

    override suspend fun react(crewId: String, id: String, reaction: Reaction, on: Boolean): Outcome<Unit> =
        apiCallUnit {
            if (on) crews.addCrewReaction(crewId, id, reaction.key)
            else crews.removeCrewReaction(crewId, id, reaction.key)
        }

    override suspend fun pin(crewId: String, id: String, on: Boolean): Outcome<Unit> = apiCallUnit {
        if (on) crews.pinCrewMessage(crewId, id) else crews.unpinCrewMessage(crewId, id)
    }

    override suspend fun report(crewId: String, id: String, reason: ReportReason, note: String?): Outcome<Unit> =
        apiCallUnit {
            crews.reportCrewMessage(crewId, id, CrewReportRequestDto(reason.key, note))
        }
        .also { if (it is Outcome.Ok) pages.forgetAll() }

    override suspend fun markRead(crewId: String, channelId: String, seq: Long): Outcome<Unit> = unread.marking {
        apiCallUnit { crews.markCrewChannelRead(crewId, channelId, CrewReadRequestDto(seq)) }
    }

    override suspend fun acceptTerms(): Outcome<Unit> = apiCallUnit { moderation.acceptModerationTerms() }
}
