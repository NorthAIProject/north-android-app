package com.fernandocorreia.khepri.feature.crews.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.CrewsApi
import com.fernandocorreia.khepri.core.api.endpoint.ModerationApi
import com.fernandocorreia.khepri.core.api.model.CrewEditMessageDto
import com.fernandocorreia.khepri.core.api.model.CrewMessageDto
import com.fernandocorreia.khepri.core.api.model.CrewMessagePageDto
import com.fernandocorreia.khepri.core.api.model.CrewReadRequestDto
import com.fernandocorreia.khepri.core.api.model.CrewReportRequestDto
import com.fernandocorreia.khepri.core.api.model.CrewSendMessageDto
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.map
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
import retrofit2.Response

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
            is PageCursor.After -> {
                val mark = pages.mark()
                apiCall(map = { it to it.toPage() }) { crews.listCrewMessages(crewId, channelId, after = cursor.seq) }
                    .map { (more, page) ->
                        pages.revise(CrewPages.channel(crewId, channelId), mark) { it.followedBy(more, cursor.seq) }
                        page
                    }
            }
        }

    override suspend fun message(crewId: String, id: String): Outcome<CrewMessage> =
        keeping(crewId) { crews.getCrewMessage(crewId, id) }
            // Hidden from you now: the kept pages may still show it.
            .also { if ((it as? Outcome.Err)?.error is AppError.NotFound) pages.forgetMessages(crewId) }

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
        keeping(crewId) { crews.editCrewMessage(crewId, id, CrewEditMessageDto(body)) }

    /** The message [call] answers with, which takes its older self's place in the kept page. */
    private suspend fun keeping(crewId: String, call: suspend () -> Response<CrewMessageDto>): Outcome<CrewMessage> {
        val mark = pages.mark()
        return apiCall(map = { it to it.toMessage() }, call).map { (dto, message) ->
            dto.channelId?.let { channel -> pages.revise(CrewPages.channel(crewId, channel), mark) { it.with(dto) } }
            message
        }
    }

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

/** The newest page with [more] after it, from [after] on; null when nothing came or it would leave a gap. */
private fun CrewMessagePageDto.followedBy(more: CrewMessagePageDto, after: Long): CrewMessagePageDto? {
    val top = messages.maxOfOrNull { it.seq ?: 0 } ?: 0
    if (more.messages.isEmpty() || top < after) return null
    val all = (messages + more.messages).associateBy(CrewMessageDto::id).values.toList()
    return CrewMessagePageDto(all.takeLast(MessagePage.SIZE), hasMore == true || all.size > MessagePage.SIZE)
}

private fun CrewMessagePageDto.with(message: CrewMessageDto): CrewMessagePageDto? =
    if (messages.none { it.id == message.id }) null
    else copy(messages = messages.map { if (it.id == message.id) message else it })
