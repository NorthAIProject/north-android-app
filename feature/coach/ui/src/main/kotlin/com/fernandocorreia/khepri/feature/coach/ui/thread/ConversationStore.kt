package com.fernandocorreia.khepri.feature.coach.ui.thread

import com.fernandocorreia.khepri.core.common.BackgroundGrace
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.coach.domain.model.CoachEvent
import com.fernandocorreia.khepri.feature.coach.domain.model.CoachStreamException
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationKind
import com.fernandocorreia.khepri.feature.coach.domain.model.MAX_ATTACHMENT_BYTES
import com.fernandocorreia.khepri.feature.coach.domain.model.ReplyRecovery
import com.fernandocorreia.khepri.feature.coach.domain.model.Role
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
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import java.time.Clock
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * One conversation, ported from iOS `ConversationStore`, for whoever shows it (a thread, the quick coach) as long as
 * its scope lives: history, sending, the streamed reply, approvals, ratings, and the file the next message carries. A
 * reply the app stopped hearing (the app frozen in the background, a lost signal) is collected from the server rather
 * than shown as a failure ([ReplyRecovery]).
 *
 * The thread's cached page only paints the first frame: nothing is sent or allowed from it while the server's answer is
 * awaited, and it is never collected after, since every fetch writes it again. If that answer fails, the page stays to
 * read and write to (the server decides), but its approval is dropped: only a live one can be answered.
 *
 * Many functions on purpose: one conversation's whole life, as iOS's single store that the thread and the quick coach
 * share. Split, its jobs and flags would have to be shared across types.
 */
@Suppress("TooManyFunctions")
class ConversationStore
@AssistedInject
constructor(
    @Assisted private val conversationId: String,
    @Assisted private val scope: CoroutineScope,
    private val observeThread: ObserveThread,
    private val loadConversation: LoadConversation,
    private val replyToCoach: ReplyToCoach,
    private val resumeReply: ResumeReply,
    private val decideApproval: DecideApproval,
    private val rateMessage: RateMessage,
    private val uploadAttachment: UploadAttachment,
    private val readPickedFile: ReadPickedFile,
    private val lookUpExercise: LookUpExercise,
    private val startConversation: StartConversation,
    private val grace: BackgroundGrace,
    private val clock: Clock,
) {
    private val mutable = MutableStateFlow(ThreadUiState())
    val state: StateFlow<ThreadUiState> = mutable.asStateFlow()

    private val effectChannel = Channel<ThreadEffect>(Channel.BUFFERED)
    val effects: Flow<ThreadEffect> = effectChannel.receiveAsFlow()

    /** Slugs already asked for, so each exercise card is looked up once. */
    private val lookedUp = mutableSetOf<String>()

    init {
        // Each exercise a reply names is looked up once, for its card; a failed lookup leaves the plain card.
        scope.launch {
            mutable.collect { current ->
                current.messages
                    .flatMap { it.exercises }
                    .filter { lookedUp.add(it) }
                    .forEach { slug ->
                        launch {
                            val found = (lookUpExercise(slug) as? Outcome.Ok)?.value
                            mutable.update {
                                it.copy(
                                    exercises =
                                        it.exercises + (slug to (found?.let(ExerciseCard::Found) ?: ExerciseCard.Plain))
                                )
                            }
                        }
                    }
            }
        }
    }

    private var replyJob: Job? = null
    private var pollJob: Job? = null
    private var storeJob: Job? = null

    /** An approval being answered; when it ends, the reply it led to has begun. */
    var decision: Job? = null
        private set

    /** Bumped by every reply, decision and recovery: a refresh answer asked for before one of them is stale. */
    private var generation = 0

    /** The reply being written; its id changes once, from local to the server's, when `done` arrives. */
    private var replyId: String? = null
    private var lastEventAt: Instant = Instant.EPOCH
    private var backgroundAt: Instant = Instant.EPOCH
    private var stoppedByPerson = false
    private var cutByApp = false
    private var inBackground = false

    /** Nobody shows it any more ([finishUnseen]): it goes on whatever the app's state, and flashes nothing. */
    private var unseen = false

    /** The approval's answer was given up on at a return ([cutDecision]) and the server is asked instead. */
    private var decisionCut = false

    /** Bumped by every attach and remove: an upload answering for an older one is dropped. */
    private var uploadToken = 0
    private var localIds = 0

    fun onEvent(event: ThreadEvent) {
        when (event) {
            is ThreadEvent.ComposerChanged -> mutable.update { it.copy(composer = event.text) }
            ThreadEvent.Send -> send()
            ThreadEvent.Stop -> {
                stoppedByPerson = true
                replyJob?.cancel()
            }
            is ThreadEvent.Decide -> decide(event.approve)
            is ThreadEvent.Rate -> rate(event.messageId, event.helpful)
            is ThreadEvent.Attach -> attach(event.uri, event.photo)
            // The screen's own: the store gets the photo as an Attach.
            ThreadEvent.TakePhoto,
            is ThreadEvent.CameraClosed -> Unit
            ThreadEvent.AttachFailed -> mutable.update { it.copy(attachmentError = AttachmentProblem.Unreadable) }
            ThreadEvent.RemoveAttachment -> {
                uploadToken++
                mutable.update { it.withoutAttachment() }
            }
            is ThreadEvent.New ->
                scope.launch {
                    mutable.startNew(event.reflection, startConversation)?.let {
                        effectChannel.trySend(ThreadEffect.Open(it))
                    }
                }
            ThreadEvent.DismissNewChatError -> mutable.update { it.copy(newChatError = null) }
            ThreadEvent.Refresh ->
                if (mutable.value.phase is ThreadPhase.Failed) {
                    open()
                } else {
                    refresh()
                }
            ThreadEvent.Foreground -> foreground()
            ThreadEvent.Background -> {
                // Unseen, it goes on as if on screen; the time away still tells a frozen socket on return.
                backgroundAt = clock.instant()
                if (!unseen) {
                    inBackground = true
                    pollJob?.cancel()
                }
            }
        }
    }

    /**
     * Something the server needs this store for is under way: an approval being answered, a reply being sent or
     * written, or tools whose reply the server will wait to be asked for.
     */
    val busy: Boolean
        get() = decision?.isActive == true || replyJob != null || mutable.value.owed == Owed.Decision

    /**
     * Lets what is [busy] finish with nobody watching, as iOS does: the reply is written and an approval's reply is
     * asked for. A cut is collected from the server as on screen, whatever the app's state, and gives up as it does.
     * The stored page is fetched again at the end, so the next open paints the exchange.
     */
    suspend fun finishUnseen() {
        unseen = true
        inBackground = false
        recoverIfNeeded()
        decision?.join()
        mutable.first { it.phase != ThreadPhase.Replying && it.owed == null }
        loadConversation(conversationId)
    }

    /**
     * Opens the conversation: the cached page first, if any, then the server's. A reply still owed (answered elsewhere,
     * or a message sent moments ago with no answer yet) is collected.
     */
    fun open() {
        mutable.update { it.copy(phase = ThreadPhase.Loading) }
        scope.launch {
            val firstPaint = launch {
                val cached = observeThread(conversationId).filterNotNull().first()
                if (mutable.value.messages.isEmpty()) {
                    mutable.update { it.showing(cached.value).copy(shownAt = cached.fetchedAt) }
                }
            }
            val outcome = loadConversation(conversationId)
            firstPaint.cancel()
            when (outcome) {
                is Outcome.Ok -> {
                    val detail = outcome.value
                    mutable.update { it.fresh(detail, clock).copy(phase = ThreadPhase.Ready) }
                    // Answered on another device, reply still owed: collect it.
                    if (detail.awaitingResume) {
                        stream(resumeReply(conversationId, afterApproval = true), resuming = true)
                        return@launch
                    }
                    val inFlight = ReplyRecovery.replyInFlight(detail, clock.instant())
                    if (mutable.value.owed == null && replyJob == null && inFlight) {
                        mutable.update { it.copy(owed = Owed.Reply) }
                    }
                }
                is Outcome.Err -> {
                    if (outcome.error == AppError.SignedOut) return@launch
                    // A failure faster than the first paint still shows the stored page.
                    val stored = if (mutable.value.messages.isEmpty()) observeThread(conversationId).first() else null
                    mutable.update { current ->
                        val page = stored?.let { current.showing(it.value).copy(shownAt = it.fetchedAt) } ?: current
                        // The stored page stays to read; its approval is not live, so it cannot be answered.
                        if (page.messages.isEmpty()) page.copy(phase = ThreadPhase.Failed(outcome.error))
                        else
                            page
                                .staleAfter(outcome.error, clock)
                                .copy(phase = ThreadPhase.Ready, pendingApproval = null)
                    }
                }
            }
            recoverIfNeeded()
        }
    }

    /** Nothing is being written, collected or decided: a fetched page may replace what the thread shows. */
    private val idle: Boolean
        get() {
            val quiet = replyJob == null && pollJob == null
            return quiet && mutable.value.phase == ThreadPhase.Ready && !mutable.value.deciding
        }

    /**
     * Pull to refresh: the stored conversation, once, without waiting on a reply that is not there yet. An answer asked
     * for before a reply, decision or recovery began is dropped, even if that one has ended: it would put back what the
     * thread has moved past. It clears the gentle note.
     */
    private fun refresh() {
        if (!idle) return
        mutable.update { it.copy(replyNote = false, refreshing = true) }
        val asked = generation
        scope.launch {
            val outcome = loadConversation(conversationId)
            mutable.update { it.copy(refreshing = false) }
            val detail =
                when (outcome) {
                    is Outcome.Ok -> outcome.value
                    is Outcome.Err -> {
                        if (outcome.error != AppError.SignedOut) mutable.update { it.staleAfter(outcome.error, clock) }
                        return@launch
                    }
                }
            if (!idle || asked != generation) return@launch
            mutable.update { it.fresh(detail, clock) }
            val owed = mutable.value.owed
            if (detail.awaitingResume) {
                mutable.update { it.copy(owed = null) }
                stream(resumeReply(conversationId, afterApproval = true), resuming = true)
            } else if (owed != null && !ReplyRecovery.stillOwed(detail, waitingOnTools = owed == Owed.Decision)) {
                mutable.update { it.copy(owed = null) }
            }
        }
    }

    /**
     * Collects a reply the app stopped hearing: asks for the conversation every [ReplyRecovery.POLL_MS] until the reply
     * is stored, resuming it if the server waits for that, or gives up gently. In the background it waits for the
     * return; leaving cancels it and the debt stays for next time.
     */
    private fun recoverIfNeeded(): Job? {
        val current = mutable.value
        val owed = current.owed != null && current.phase == ThreadPhase.Ready
        // A poll cancelled by leaving for the background is no longer null until it has unwound.
        if (!owed || pollJob?.isActive == true || inBackground) return null
        generation++
        return scope
            .launch {
                repeat(ReplyRecovery.ATTEMPTS) { attempt ->
                    if (attempt > 0) delay(ReplyRecovery.POLL_MS)
                    val detail =
                        when (val outcome = loadConversation(conversationId)) {
                            is Outcome.Ok -> outcome.value
                            // Signed out: nothing is owed to this account any more.
                            is Outcome.Err -> if (outcome.error == AppError.SignedOut) return@launch else return@repeat
                        }
                    mutable.update { it.fresh(detail, clock) }
                    val owed = mutable.value.owed
                    if (detail.awaitingResume) {
                        dropCutWait()
                        mutable.update { it.copy(owed = null) }
                        pollJob = null
                        stream(resumeReply(conversationId, afterApproval = true), resuming = true)
                        return@launch
                    }
                    if (!ReplyRecovery.stillOwed(detail, waitingOnTools = owed == Owed.Decision)) {
                        dropCutWait()
                        mutable.update { it.copy(owed = null) }
                        return@launch
                    }
                }
                mutable.update { it.copy(owed = null, replyNote = true) }
            }
            .also { job ->
                pollJob = job
                job.invokeOnCompletion { if (pollJob === job) pollJob = null }
            }
    }

    /**
     * Back from the background. A stream silent for [ReplyRecovery.IDLE_AT_FOREGROUND_MS], after at least as long away,
     * was most likely cut while the app was frozen, on a socket that will not fail for minutes: it is treated as cut
     * and collected. A rotation or a picker is a stop too, but too short to count; a quiet tool round goes on. A grace
     * held through the whole absence kept the process running, so the stream is alive and left to finish.
     */
    private fun foreground() {
        inBackground = false
        val now = clock.instant()
        val silent = Duration.between(lastEventAt, now).toMillis() >= ReplyRecovery.IDLE_AT_FOREGROUND_MS
        val away = Duration.between(backgroundAt, now).toMillis() >= ReplyRecovery.IDLE_AT_FOREGROUND_MS
        val held = grace.heldSince(backgroundAt)
        when {
            replyJob?.isActive == true && silent && away && !held -> {
                cutByApp = true
                replyJob?.cancel()
            }
            // An approval's answer can take minutes, so it is not silence that tells: the time away is. The tools run
            // on, so their reply is collected from the server rather than waited for on a socket that may be dead.
            decision?.isActive == true && away && !held -> cutDecision()
            else -> recoverIfNeeded()
        }
    }

    /**
     * Asks the server for what an approval led to, alongside the answer still awaited on a socket that may be dead:
     * whichever comes first is used. Once the server has answered, the wait is dropped ([dropCutWait]); a poll paused
     * by the background or given up on leaves it, since the socket may yet answer (to its 300 s read timeout). The
     * buttons keep their progress meanwhile.
     */
    private fun cutDecision() {
        decisionCut = true
        mutable.update { it.interrupted(Owed.Decision) }
        recoverIfNeeded()
    }

    /** The server answered what a cut approval led to: the answer still awaited on the old socket is not needed. */
    private fun dropCutWait() {
        if (!decisionCut || decision?.isActive != true) return
        decision?.cancel()
        mutable.update { it.copy(deciding = false) }
    }

    private fun send() {
        val current = mutable.value
        if (!current.canSendMessage) return
        val text = current.composer.trim()
        val carried = current.attachment
        mutable.update {
            it.copy(
                composer = "",
                pendingApproval = null,
                attachment = null,
                attachmentError = null,
                replyNote = false,
                messages =
                    it.messages +
                        DisplayMessage(
                            "local-${++localIds}",
                            Role.User,
                            text,
                            attachments = listOfNotNull(carried),
                            stored = false,
                        ),
            )
        }
        stream(replyToCoach(conversationId, text, carried?.mediaId))
    }

    /** Uploads a file for the next message, replacing any pending one; sending does not wait on it. */
    private fun attach(uri: String, photo: Boolean) {
        val token = ++uploadToken
        mutable.update { it.withoutAttachment().copy(preparing = true) }
        scope.launch {
            val file = readPickedFile(uri, photo)
            // Removed or replaced while it was read: a prepared photo is let go, not left in the cache.
            if (token != uploadToken) {
                file?.let { readPickedFile.release(it) }
                return@launch
            }
            mutable.update { it.copy(preparing = false) }
            when {
                file == null -> {
                    mutable.update { it.copy(attachmentError = AttachmentProblem.Unreadable) }
                    return@launch
                }
                file.size > MAX_ATTACHMENT_BYTES -> {
                    readPickedFile.release(file)
                    mutable.update { it.copy(attachmentError = AttachmentProblem.TooLarge) }
                    return@launch
                }
            }
            mutable.update { it.copy(uploadingName = file.name) }
            val outcome = uploadAttachment(conversationId, file)
            // Removed or replaced while uploading: the person no longer wants it.
            if (token != uploadToken) return@launch
            mutable.update {
                when (outcome) {
                    is Outcome.Ok -> it.copy(attachment = outcome.value, uploadingName = null)
                    is Outcome.Err ->
                        if (outcome.error == AppError.SignedOut) it.copy(uploadingName = null)
                        else it.copy(attachmentError = outcome.error.toAttachmentProblem(), uploadingName = null)
                }
            }
        }
    }

    /**
     * Allows or refuses what the coach asked to do, then collects the reply. A new plan runs for minutes before this
     * answers, so a second tap meanwhile sends nothing. The tools run even if the app stops listening, and the server
     * answers 409 while they run, so a cut connection or a 409 waits for them.
     */
    private fun decide(approve: Boolean) {
        val current = mutable.value
        val approval = current.pendingApproval ?: return
        if (current.deciding || current.owed != null || current.phase != ThreadPhase.Ready) return
        generation++
        decisionCut = false
        mutable.update { it.copy(deciding = true, replyError = null, replyNote = false) }
        decision = scope.launch {
            val outcome = decideApproval(conversationId, approval.messageId, approve)
            val error = (outcome as? Outcome.Err)?.error
            when {
                error == null && answeredByServer() -> mutable.update { it.copy(deciding = false) }
                error == null -> {
                    pollJob?.cancel()
                    mutable.update { it.copy(pendingApproval = null, deciding = false, owed = null, replyNote = false) }
                    stream(resumeReply(conversationId, afterApproval = approve), resuming = true)
                }
                error is AppError.Conflict || ReplyRecovery.isInterruption(error, stoppedByPerson = false) -> {
                    mutable.update { it.interrupted(Owed.Decision) }
                    // The buttons keep their progress while the tools finish, also on a poll a return already began.
                    (recoverIfNeeded() ?: pollJob)?.join()
                    mutable.update { it.copy(deciding = false) }
                }
                else ->
                    mutable.update {
                        val problem = ReplyProblem.Failed(error).takeIf { error != AppError.SignedOut }
                        it.copy(deciding = false, replyError = problem ?: it.replyError)
                    }
            }
        }
    }

    /**
     * Cut at a return ([cutDecision]), and the server already answered: what the approval led to is being collected.
     */
    private fun answeredByServer(): Boolean {
        val current = mutable.value
        return decisionCut && (replyJob != null || current.owed == null) && !current.replyNote
    }

    /** Rates a stored reply; tapping the current answer clears it, and a failed rating puts the old one back. */
    private fun rate(messageId: String, helpful: Boolean) {
        val message = mutable.value.messages.firstOrNull { it.id == messageId && it.stored } ?: return
        fun show(answer: Boolean?) = mutable.update { current ->
            current.copy(messages = current.messages.map { if (it.id == messageId) it.copy(helpful = answer) else it })
        }
        val answer = if (message.helpful == helpful) null else helpful
        show(answer)
        scope.launch {
            if (rateMessage(conversationId, messageId, answer) is Outcome.Err) show(message.helpful)
        }
    }

    /**
     * Streams a reply in. A cut connection is collected from the server; the person's Stop never is. A resume refused
     * with 409 is being written by another asker, or is not owed, so it is collected too; a send refused with 409 is
     * not (a reflection that has ended), and fails.
     */
    private fun stream(events: Flow<CoachEvent>, resuming: Boolean = false) {
        val id = "local-${++localIds}"
        replyId = id
        generation++
        lastEventAt = clock.instant()
        stoppedByPerson = false
        cutByApp = false
        mutable.update {
            it.copy(
                replyError = null,
                phase = ThreadPhase.Replying,
                messages = it.messages + DisplayMessage(id, Role.Coach, "", streaming = true, stored = false),
            )
        }
        replyJob = scope.launch {
            var cutOff = false
            var finished = false
            try {
                events.collect { event ->
                    lastEventAt = clock.instant()
                    mutable.update { it.applying(event, replyId ?: id) }
                    if (event is CoachEvent.Done) {
                        finished = true
                        event.messageId?.let { replyId = it }
                    }
                }
                // Closed without `done`: the server was cut off mid-reply, and stores what it has.
                cutOff = !finished && !stoppedByPerson
            } catch (e: CoachStreamException) {
                if (collectable(e.error, stoppedByPerson, resuming)) {
                    cutOff = true
                } else if (!stoppedByPerson && e.error != AppError.SignedOut) {
                    mutable.update { it.copy(replyError = ReplyProblem.Failed(e.error)) }
                }
            } finally {
                cutOff = cutOff || cutByApp
                // Marked before the phase changes, so the end earns no "done".
                if (cutOff) mutable.update { it.interrupted(Owed.Reply) }
                mutable.update { it.finishingReply(replyId) }
                replyJob = null
                replyId = null
                if (cutOff) recoverIfNeeded()
                if (finished) finishedReply()
            }
        }
    }

    /**
     * The stored page gains the exchange, for the next open; the screen keeps what it shows. A reply that reached
     * `done` (a Stop never does) with nothing asked and nothing wrong earns the header's "is done", if the thread is on
     * screen: iOS flashes only a visible header, and a buffered flash would show on return.
     */
    private fun finishedReply() {
        storeJob?.cancel()
        storeJob = scope.launch { loadConversation(conversationId) }
        if (mutable.value.earnsDone && !inBackground && !unseen) effectChannel.trySend(ThreadEffect.ReplyDone)
    }

    @AssistedFactory
    fun interface Factory {
        fun create(conversationId: String, scope: CoroutineScope): ConversationStore
    }
}

/**
 * A reply the server still writes or stores, so it is collected rather than failed: an interruption, or a resume
 * answered 409 (the reply is already being written, or none is owed). A message answered 409 is a real refusal.
 */
private fun collectable(error: AppError, stoppedByPerson: Boolean, resuming: Boolean): Boolean =
    ReplyRecovery.isInterruption(error, stoppedByPerson) || (resuming && error is AppError.Conflict)

/**
 * Ends [scope], this store's, when whoever showed the conversation goes. What is [ConversationStore.busy] finishes
 * first, unseen; the returned job ends with the scope. Null when the scope ends at once.
 */
fun ConversationStore.leave(scope: CoroutineScope): Job? {
    if (!busy) {
        scope.cancel()
        return null
    }
    return scope.launch {
        try {
            finishUnseen()
        } finally {
            scope.cancel()
        }
    }
}

/** One conversation however often it is asked for: its id, or null. The thread on screen stays until it is there. */
private suspend fun MutableStateFlow<ThreadUiState>.startNew(reflection: Boolean, start: StartConversation): String? {
    if (value.startingChat) return null
    update { it.copy(startingChat = true) }
    val outcome = start(if (reflection) ConversationKind.Reflection else ConversationKind.Chat)
    val error = (outcome as? Outcome.Err)?.error?.takeIf { it != AppError.SignedOut }
    update { it.copy(startingChat = false, newChatError = error) }
    return (outcome as? Outcome.Ok)?.value?.id
}
