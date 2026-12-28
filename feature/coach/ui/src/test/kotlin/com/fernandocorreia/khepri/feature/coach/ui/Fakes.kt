package com.fernandocorreia.khepri.feature.coach.ui

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.AiSharing
import com.fernandocorreia.khepri.core.common.BackgroundGrace
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.ExerciseCatalog
import com.fernandocorreia.khepri.core.common.PhotoCaptures
import com.fernandocorreia.khepri.core.common.PickedFiles
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.ExerciseDetail
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.feature.coach.domain.model.Attachment
import com.fernandocorreia.khepri.feature.coach.domain.model.ChatMessage
import com.fernandocorreia.khepri.feature.coach.domain.model.CoachEvent
import com.fernandocorreia.khepri.feature.coach.domain.model.CoachStreamException
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationDetail
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationKind
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationSummary
import com.fernandocorreia.khepri.feature.coach.domain.model.Role
import com.fernandocorreia.khepri.feature.coach.domain.model.ToolApproval
import com.fernandocorreia.khepri.feature.coach.domain.repository.CoachRepository
import com.fernandocorreia.khepri.feature.coach.domain.usecase.DecideApproval
import com.fernandocorreia.khepri.feature.coach.domain.usecase.LoadConversation
import com.fernandocorreia.khepri.feature.coach.domain.usecase.LookUpExercise
import com.fernandocorreia.khepri.feature.coach.domain.usecase.ObserveThread
import com.fernandocorreia.khepri.feature.coach.domain.usecase.RateMessage
import com.fernandocorreia.khepri.feature.coach.domain.usecase.ReadPickedFile
import com.fernandocorreia.khepri.feature.coach.domain.usecase.ReplyToCoach
import com.fernandocorreia.khepri.feature.coach.domain.usecase.ResumeReply
import com.fernandocorreia.khepri.feature.coach.domain.usecase.StartConversation
import com.fernandocorreia.khepri.feature.coach.domain.usecase.UploadAttachment
import com.fernandocorreia.khepri.feature.coach.ui.thread.ConversationStore
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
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

    var resumeFailure: AppError? = null

    var decision: Outcome<Unit> = Outcome.Ok(Unit)
    var decisionGate: CompletableDeferred<Unit>? = null
    val decisions = mutableListOf<Boolean>()

    var rating: Outcome<ChatMessage>? = null
    val ratings = mutableListOf<Boolean?>()

    var upload: Outcome<Attachment> = Outcome.Ok(UPLOADED)
    var uploadGate: CompletableDeferred<Unit>? = null
    val uploads = mutableListOf<PickedFile>()

    /** What is stored; a [delete] or a refresh changes it only if the test does. */
    val stored = MutableStateFlow<Cached<List<ConversationSummary>>?>(null)
    override val conversations: Flow<Cached<List<ConversationSummary>>?> = stored
    var refresh: Outcome<Unit> = Outcome.Ok(Unit)
    var refreshGate: CompletableDeferred<Unit>? = null
    var refreshes = 0
        private set

    override suspend fun refreshConversations(): Outcome<Unit> {
        refreshes++
        refreshGate?.await()
        return refresh
    }

    override fun thread(id: String): Flow<Cached<ConversationDetail>?> = cached

    var startFailure: AppError? = null
    var startGate: CompletableDeferred<Unit>? = null
    val starts = mutableListOf<ConversationKind>()

    /** A conversation "new1", then "new2". */
    override suspend fun start(kind: ConversationKind): Outcome<ConversationSummary> {
        starts += kind
        startGate?.await()
        return startFailure?.let { Outcome.Err(it) } ?: Outcome.Ok(summary("new${starts.size}", kind = kind))
    }

    override suspend fun conversation(id: String, before: String?): Outcome<ConversationDetail> {
        fetches++
        val next = if (details.size > 1) details.removeFirst() else details.firstOrNull()
        return next ?: Outcome.Ok(detail())
    }

    var deletion: Outcome<Unit> = Outcome.Ok(Unit)
    var deleteGate: CompletableDeferred<Unit>? = null
    val deletes = mutableListOf<String>()

    override suspend fun delete(id: String): Outcome<Unit> {
        deletes += id
        deleteGate?.await()
        return deletion
    }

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
        resumeFailure?.let { throw CoachStreamException(it) }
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

    fun summary(id: String, title: String = "Chat $id", kind: ConversationKind = ConversationKind.Chat) =
        ConversationSummary(id, title, kind, ended = false, updatedAt = clock.instant())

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

internal class FakeAiSharing(declined: Boolean = false) : AiSharing {
    override val declined = MutableStateFlow(declined)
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

/** Gives out `capture-1`, `capture-2` and so on until [isFull]; [here] are the ones there are now. */
internal class FakeCaptures : PhotoCaptures {
    val here = mutableSetOf<String>()
    var isFull = false
    private var made = 0

    override suspend fun create(): String? = if (isFull) null else "capture-${++made}".also { here += it }

    override suspend fun discard(uri: String) {
        here -= uri
    }
}

/** Every exercise is a push-up; each lookup is recorded. */
internal class FakeExerciseCatalog : ExerciseCatalog {
    val lookups = mutableListOf<String>()

    override suspend fun exercise(slug: String): Outcome<ExerciseDetail> {
        lookups += slug
        return Outcome.Ok(ExerciseDetail(slug, "Push-Up", listOf("chest"), listOf("triceps")))
    }
}

/** Conversations over fakes, for whatever shows one. */
fun conversationStores(
    coach: CoachRepository,
    clock: Clock,
    bus: DataChangeBus,
    writes: AccountWrites,
    picked: PickedFiles = FakePickedFiles(),
    catalog: ExerciseCatalog = FakeExerciseCatalog(),
    grace: BackgroundGrace = FakeGrace(),
    captures: PhotoCaptures = FakeCaptures(),
) = ConversationStore.Factory { id, scope ->
    ConversationStore(
        id,
        scope,
        ObserveThread(coach),
        LoadConversation(coach),
        ReplyToCoach(coach),
        ResumeReply(coach, bus),
        DecideApproval(coach, bus, writes),
        RateMessage(coach, writes),
        UploadAttachment(coach, picked, writes),
        ReadPickedFile(picked, captures),
        LookUpExercise(catalog),
        StartConversation(coach, writes),
        grace,
        clock,
    )
}
