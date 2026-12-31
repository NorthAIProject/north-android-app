package com.fernandocorreia.khepri.feature.crews.ui

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.crews.domain.CrewOutbox
import com.fernandocorreia.khepri.feature.crews.domain.model.ChannelPlace
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewLiveEvent
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewMessage
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewSpace
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageAuthor
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageKind
import com.fernandocorreia.khepri.feature.crews.domain.model.MessagePage
import com.fernandocorreia.khepri.feature.crews.domain.model.NewMessage
import com.fernandocorreia.khepri.feature.crews.domain.model.NotifyLevel
import com.fernandocorreia.khepri.feature.crews.domain.model.Reaction
import com.fernandocorreia.khepri.feature.crews.domain.model.ReactionCount
import com.fernandocorreia.khepri.feature.crews.domain.model.ReportReason
import com.fernandocorreia.khepri.feature.crews.domain.repository.CrewMessagesRepository
import com.fernandocorreia.khepri.feature.crews.domain.repository.CrewSpaceRepository
import com.fernandocorreia.khepri.feature.crews.domain.repository.PageCursor
import com.fernandocorreia.khepri.feature.crews.domain.usecase.BlockMember
import com.fernandocorreia.khepri.feature.crews.domain.usecase.ChangeMessage
import com.fernandocorreia.khepri.feature.crews.domain.usecase.ReadChannel
import com.fernandocorreia.khepri.feature.crews.ui.chat.ChannelStore
import com.fernandocorreia.khepri.feature.crews.ui.chat.ChannelWrites
import com.fernandocorreia.khepri.feature.crews.ui.components.previewSpace
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

/** iOS `FakeCrewChat`: a server that keeps messages and shows them to [ME] as the real one does. */
class FakeChat : CrewMessagesRepository {
    private val messages = mutableListOf<CrewMessage>()
    private val hidden = mutableSetOf<String>()
    private val byClient = mutableMapOf<String, CrewMessage>()

    /** Answers to the next reads or writes, before the server is itself again. */
    val refusals = ArrayDeque<AppError>()
    var readError: AppError? = null

    /** Each holds back one page, whose content is what the server had when it was asked. */
    val pageGates = ArrayDeque<CompletableDeferred<Unit>>()

    /** Holds back every write. */
    var gate: CompletableDeferred<Unit>? = null
    var pageSize = MessagePage.SIZE
    var rulesAccepted = true

    /** Everything asked, pages as `newest`, `before 3` or `after 7`. */
    val asked = mutableListOf<String>()

    fun seed(
        body: String,
        author: String = "leo",
        kind: MessageKind = MessageKind.Text,
        channel: String = GENERAL,
    ): CrewMessage {
        val seq = messages.size + 1L
        return CrewMessage("m$seq", seq, channel, kind, body, MessageAuthor(author, author)).also { messages += it }
    }

    fun change(id: String, how: (CrewMessage) -> CrewMessage) = messages.replaceAll { if (it.id == id) how(it) else it }

    fun hide(vararg ids: String) {
        hidden += ids
    }

    fun hideAuthor(author: String) = hide(*messages.filter { it.author?.id == author }.map { it.id }.toTypedArray())

    private val visible
        get() = messages.filterNot { it.id in hidden }

    /** The newest page on disk, by channel. */
    val kept = mutableMapOf<String, MessagePage>()

    override suspend fun stored(crewId: String, channelId: String) = kept[channelId]

    override suspend fun page(crewId: String, channelId: String, cursor: PageCursor): Outcome<MessagePage> {
        val all = visible.filter { it.channelId == channelId }
        val page =
            when (cursor) {
                PageCursor.Newest -> MessagePage(all.takeLast(pageSize), all.size > pageSize)
                is PageCursor.Before ->
                    all.filter { it.seq < cursor.seq }.let { MessagePage(it.takeLast(pageSize), it.size > pageSize) }
                is PageCursor.After -> MessagePage(all.filter { it.seq > cursor.seq }.take(pageSize), false)
            }
        asked +=
            when (cursor) {
                PageCursor.Newest -> "newest"
                is PageCursor.Before -> "before ${cursor.seq}"
                is PageCursor.After -> "after ${cursor.seq}"
            }
        pageGates.removeFirstOrNull()?.await()
        return readError?.let { Outcome.Err(it) } ?: Outcome.Ok(page)
    }

    override suspend fun message(crewId: String, id: String): Outcome<CrewMessage> {
        asked += "message $id"
        return visible.firstOrNull { it.id == id }?.let { Outcome.Ok(it) } ?: Outcome.Err(AppError.NotFound(null))
    }

    override suspend fun pins(crewId: String, channelId: String) =
        Outcome.Ok(visible.filter { it.isPinned && it.channelId == channelId }.reversed())

    override suspend fun send(crewId: String, channelId: String, message: NewMessage): Outcome<CrewMessage> {
        val refused = write("send ${message.body} ${message.replyToId ?: "-"}")
        return when {
            refused != null -> Outcome.Err(refused)
            !rulesAccepted -> Outcome.Err(AppError.Refused(CrewMessagesRepository.TERMS_REQUIRED, "Accept the rules."))
            else -> Outcome.Ok(byClient.getOrPut(message.clientId) { seed(message.body, ME, channel = channelId) })
        }
    }

    override suspend fun edit(crewId: String, id: String, body: String): Outcome<CrewMessage> =
        write("edit $id $body")?.let { Outcome.Err(it) }
            ?: run {
                change(id) { it.copy(body = body, isEdited = true) }
                message(crewId, id)
            }

    override suspend fun delete(crewId: String, id: String) =
        unless(write("delete $id")) { change(id) { it.copy(body = "", isDeleted = true) } }

    override suspend fun react(crewId: String, id: String, reaction: Reaction, on: Boolean) =
        unless(write("react $id ${reaction.key} $on")) {
            change(id) { it.copy(reactions = if (on) listOf(ReactionCount(reaction, 1, true)) else emptyList()) }
        }

    override suspend fun pin(crewId: String, id: String, on: Boolean) =
        unless(write("pin $id $on")) { change(id) { it.copy(isPinned = on) } }

    override suspend fun report(crewId: String, id: String, reason: ReportReason, note: String?) =
        unless(write("report $id ${reason.key} $note")) { hide(id) }

    override suspend fun markRead(crewId: String, channelId: String, seq: Long) = unless(write("read $seq")) {}

    override suspend fun acceptTerms() = unless(write("accept")) { rulesAccepted = true }

    private suspend fun write(what: String): AppError? {
        asked += what
        gate?.await()
        return refusals.removeFirstOrNull()
    }

    private fun unless(refused: AppError?, change: () -> Unit): Outcome<Unit> =
        refused?.let { Outcome.Err(it) } ?: Outcome.Ok(change())

    companion object {
        const val ME = "u1"
        const val GENERAL = "general"
    }
}

/** A crew with two channels, and a stream the test speaks through. */
class FakeSpace(var answer: Outcome<CrewSpace> = Outcome.Ok(previewSpace)) : CrewSpaceRepository {
    val asked = mutableListOf<String>()
    var refusal: AppError? = null

    /** Each holds back one read, whose content is what the server had when it was asked. */
    val gates = ArrayDeque<CompletableDeferred<Unit>>()
    private val stream = MutableSharedFlow<CrewLiveEvent>(extraBufferCapacity = 64)
    val followers
        get() = stream.subscriptionCount.value

    fun say(event: CrewLiveEvent) = check(stream.tryEmit(event))

    var kept: CrewSpace? = null

    override suspend fun stored(crewId: String): CrewSpace? = kept

    override suspend fun space(crewId: String): Outcome<CrewSpace> {
        asked += "space"
        return answer.also { gates.removeFirstOrNull()?.await() }
    }

    override suspend fun setNotify(crewId: String, notify: NotifyLevel, mutedUntil: Instant?): Outcome<Unit> {
        asked += "notify $notify $mutedUntil"
        return refusal?.let { Outcome.Err(it) } ?: Outcome.Ok(Unit)
    }

    override fun live(crewId: String): Flow<CrewLiveEvent> = stream
}

fun channelStores(chat: FakeChat, block: BlockMember, outbox: CrewOutbox) =
    object : ChannelStore.Factory {
        override fun create(place: ChannelPlace, draft: String, scope: CoroutineScope) =
            ChannelStore(
                place,
                draft,
                scope,
                ReadChannel(chat),
                ChannelWrites(ChangeMessage(chat, immediateAccountWrites()), block),
                outbox,
            )
    }
