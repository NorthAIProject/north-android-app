package com.fernandocorreia.khepri.feature.coach.ui

import com.fernandocorreia.khepri.core.common.BackgroundGrace
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.coach.domain.model.Attachment
import com.fernandocorreia.khepri.feature.coach.domain.model.ChatMessage
import com.fernandocorreia.khepri.feature.coach.domain.model.CoachEvent
import com.fernandocorreia.khepri.feature.coach.domain.model.CoachStreamException
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationDetail
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationKind
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationSummary
import com.fernandocorreia.khepri.feature.coach.domain.model.ExerciseSummary
import com.fernandocorreia.khepri.feature.coach.domain.model.PickedFile
import com.fernandocorreia.khepri.feature.coach.domain.model.Role
import com.fernandocorreia.khepri.feature.coach.domain.model.ToolApproval
import com.fernandocorreia.khepri.feature.coach.domain.repository.CoachRepository
import com.fernandocorreia.khepri.feature.coach.domain.repository.ExerciseCatalog
import com.fernandocorreia.khepri.feature.coach.domain.repository.PickedFiles
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow

/** A coach whose answers a test scripts; every call is recorded. */
internal class FakeCoachRepository(private val clock: Clock) : CoachRepository {
    /** Each fetch answers the next of these, the last one repeating. */
    val details = ArrayDeque<Outcome<ConversationDetail>>()
    var fetches = 0
        private set

    val cached = MutableStateFlow<Cached<ConversationDetail>?>(null)

    var reply: List<CoachEvent> = emptyList()
    var replyFailure: AppError? = null
    /** When set, the reply is this flow, for a test that times its events. */
    var replyEvents: Flow<CoachEvent>? = null

    /** The reply stays open after its events, as a stream that went quiet. */
    var replyHangs = false
    val sent = mutableListOf<String>()
    val sentMedia = mutableListOf<String?>()

    var resume: List<CoachEvent> = emptyList()
    var resumes = 0
        private set

    var decision: Outcome<Unit> = Outcome.Ok(Unit)
    var decisionGate: CompletableDeferred<Unit>? = null
    val decisions = mutableListOf<Boolean>()

    var rating: Outcome<ChatMessage>? = null
    val ratings = mutableListOf<Boolean?>()

    var upload: Outcome<Attachment> = Outcome.Ok(UPLOADED)
    var uploadGate: CompletableDeferred<Unit>? = null
    val uploads = mutableListOf<PickedFile>()

    override val conversations: Flow<Cached<List<ConversationSummary>>?> = emptyFlow()

    override suspend fun refreshConversations(): Outcome<Unit> = Outcome.Ok(Unit)

    override fun thread(id: String): Flow<Cached<ConversationDetail>?> = cached

    override suspend fun start(kind: ConversationKind): Outcome<ConversationSummary> = error("unused")

    override suspend fun conversation(id: String, before: String?): Outcome<ConversationDetail> {
        fetches++
        val next = if (details.size > 1) details.removeFirst() else details.firstOrNull()
        return next ?: Outcome.Ok(detail())
    }

    override suspend fun delete(id: String): Outcome<Unit> = Outcome.Ok(Unit)

    override fun reply(id: String, text: String, mediaId: String?): Flow<CoachEvent> = flow {
        sent += text
        sentMedia += mediaId
        replyEvents?.let { events -> events.collect { emit(it) } }
        reply.forEach { emit(it) }
        replyFailure?.let { throw CoachStreamException(it) }
        if (replyHangs) awaitCancellation()
    }

    override fun resume(id: String): Flow<CoachEvent> = flow {
        resumes++
        resume.forEach { emit(it) }
    }

    override suspend fun decide(id: String, messageId: String, approve: Boolean): Outcome<Unit> {
        decisions += approve
        decisionGate?.await()
        return decision
    }

    override suspend fun rate(id: String, messageId: String, helpful: Boolean?): Outcome<ChatMessage> {
        ratings += helpful
        return rating ?: Outcome.Ok(message(messageId, Role.Coach, "rated"))
    }

    override suspend fun upload(id: String, file: PickedFile): Outcome<Attachment> {
        uploads += file
        uploadGate?.await()
        return upload
    }

    fun message(id: String, role: Role, text: String, at: Instant = clock.instant()) =
        ChatMessage(id, role, text, emptyList(), emptyList(), helpful = null, createdAt = at)

    fun detail(
        vararg messages: ChatMessage,
        approval: ToolApproval? = null,
        awaitingResume: Boolean = false,
    ) =
        ConversationDetail(
            conversation =
                ConversationSummary("c1", "Test", ConversationKind.Chat, ended = false, updatedAt = clock.instant()),
            messages = messages.toList(),
            nextBefore = null,
            pendingApproval = approval,
            awaitingResume = awaitingResume,
        )

    companion object {
        val UPLOADED = Attachment("55555555-5555-5555-5555-555555555555", false, "application/pdf", "dieta.pdf")
    }
}

/** A clock in UTC whose [now] a test moves. */
internal class MovableClock(@Volatile var now: Instant) : Clock() {
    override fun getZone(): ZoneOffset = ZoneOffset.UTC

    override fun withZone(zone: ZoneId): Clock = this

    override fun instant(): Instant = now
}

/** A grace a test says was held, or not. */
internal class FakeGrace : BackgroundGrace {
    var heldFrom: Instant? = null

    override suspend fun <T> run(name: String, work: suspend () -> T): T = work()

    override fun heldSince(since: Instant): Boolean = heldFrom?.let { !it.isAfter(since) } == true
}

/** What the picker "returned", by uri; a uri not here cannot be read. */
internal class FakePickedFiles : PickedFiles {
    val files = mutableMapOf<String, PickedFile>()
    val released = mutableListOf<PickedFile>()

    /** When set, a read waits for it, as a large photo being prepared does. */
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun read(uri: String, photo: Boolean): PickedFile? {
        gate?.await()
        return files[uri]
    }

    override suspend fun release(file: PickedFile) {
        released += file
    }
}

/** Every exercise is a push-up; each lookup is recorded. */
internal class FakeExerciseCatalog : ExerciseCatalog {
    val lookups = mutableListOf<String>()

    override suspend fun exercise(slug: String): Outcome<ExerciseSummary> {
        lookups += slug
        return Outcome.Ok(ExerciseSummary(slug, "Push-Up", listOf("chest"), listOf("triceps")))
    }
}
