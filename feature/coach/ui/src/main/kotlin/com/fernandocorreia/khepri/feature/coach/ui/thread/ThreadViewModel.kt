package com.fernandocorreia.khepri.feature.coach.ui.thread

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * One conversation, ported from iOS `ConversationStore`: history, sending, the streamed reply, approvals, ratings, and
 * the file the next message carries. A reply the app stopped hearing (the app frozen in the background, a lost signal)
 * is collected from the server rather than shown as a failure ([ReplyRecovery]).
 *
 * The thread's cached page only paints the first frame: nothing is sent or allowed from it while the server's answer is
 * awaited, and it is never collected after, since every fetch writes it again. If that answer fails, the page stays to
 * read and write to (the server decides), but its approval is dropped: only a live one can be answered.
 */
@HiltViewModel(assistedFactory = ThreadViewModel.Factory::class)
class ThreadViewModel
@AssistedInject
constructor(
    @Assisted private val conversationId: String,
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
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val mutable = MutableStateFlow(ThreadUiState(composer = saved[COMPOSER] ?: ""))
    private var opened = false

    /** The first subscriber opens the conversation; a later one (back after a while) refreshes it. */
    val state: StateFlow<ThreadUiState> =
        mutable
            .onStart {
                // Only the first subscriber opens the thread. A later one (back after a while) does nothing:
                // Foreground recovers what is owed, and a refresh would drop an unsent question or a stopped reply.
                if (!opened) {
                    opened = true
                    load()
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), mutable.value)

    private val effectChannel = Channel<ThreadEffect>(Channel.BUFFERED)
    val effects: Flow<ThreadEffect> = effectChannel.receiveAsFlow()

    /** Slugs already asked for, so each exercise card is looked up once. */
    private val lookedUp = mutableSetOf<String>()

    init {
        // Each exercise a reply names is looked up once, for its card; a failed lookup leaves the plain card.
        viewModelScope.launch {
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

    /** Bumped by every reply, decision and recovery: a refresh answer asked for before one of them is stale. */
    private var generation = 0

    /** The reply being written; its id changes once, from local to the server's, when `done` arrives. */
    private var replyId: String? = null
    private var lastEventAt: Instant = Instant.EPOCH
    private var backgroundAt: Instant = Instant.EPOCH
    private var stoppedByPerson = false
    private var cutByApp = false
    private var inBackground = false

    /** Bumped by every attach and remove: an upload answering for an older one is dropped. */
    private var uploadToken = 0
    private var localIds = 0

    fun onEvent(event: ThreadEvent) {
        when (event) {
            is ThreadEvent.ComposerChanged -> {
                saved[COMPOSER] = event.text
                mutable.update { it.copy(composer = event.text) }
            }
            ThreadEvent.Send -> send()
            ThreadEvent.Stop -> {
                stoppedByPerson = true
                replyJob?.cancel()
            }
            is ThreadEvent.Decide -> decide(event.approve)
            is ThreadEvent.Rate -> rate(event.messageId, event.helpful)
            is ThreadEvent.Attach -> attach(event.uri, event.photo)
            ThreadEvent.AttachFailed -> mutable.update { it.copy(attachmentError = AttachmentProblem.Unreadable) }
            ThreadEvent.RemoveAttachment -> {
                uploadToken++
                mutable.update { it.withoutAttachment() }
            }
            is ThreadEvent.New ->
                viewModelScope.launch {
                    mutable.startNew(event.reflection, startConversation)?.let {
                        effectChannel.trySend(ThreadEffect.Open(it))
                    }
                }
            ThreadEvent.DismissNewChatError -> mutable.update { it.copy(newChatError = null) }
            ThreadEvent.Refresh ->
                if (mutable.value.phase is ThreadPhase.Failed) {
                    load()
                } else {
                    refresh()
                }
            ThreadEvent.Foreground -> foreground()
            ThreadEvent.Background -> {
                inBackground = true
                backgroundAt = clock.instant()
                pollJob?.cancel()
            }
        }
    }

    /**
     * Opens the conversation: the cached page first, if any, then the server's. A reply still owed (answered elsewhere,
     * or a message sent moments ago with no answer yet) is collected.
     */
    private fun load() {
        mutable.update { it.copy(phase = ThreadPhase.Loading) }
        viewModelScope.launch {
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
                        stream(resumeReply(conversationId, afterApproval = true))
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
        viewModelScope.launch {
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
                stream(resumeReply(conversationId, afterApproval = true))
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
        if (!owed || pollJob != null || inBackground) return null
        generation++
        return viewModelScope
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
                        mutable.update { it.copy(owed = null) }
                        pollJob = null
                        stream(resumeReply(conversationId, afterApproval = true))
                        return@launch
                    }
                    if (!ReplyRecovery.stillOwed(detail, waitingOnTools = owed == Owed.Decision)) {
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
        val frozen = silent && away && !grace.heldSince(backgroundAt)
        if (replyJob?.isActive == true && frozen) {
            cutByApp = true
            replyJob?.cancel()
        } else {
            recoverIfNeeded()
        }
    }

    private fun send() {
        val current = mutable.value
        if (!current.canSendMessage) return
        val text = current.composer.trim()
        val carried = current.attachment
        saved[COMPOSER] = ""
        mutable.update {
            it.copy(
                composer = "",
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
        viewModelScope.launch {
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
        mutable.update { it.copy(deciding = true, replyError = null, replyNote = false) }
        viewModelScope.launch {
            val outcome = decideApproval(conversationId, approval.messageId, approve)
            val error = (outcome as? Outcome.Err)?.error
            when {
                error == null -> {
                    mutable.update { it.copy(pendingApproval = null, deciding = false) }
                    stream(resumeReply(conversationId, afterApproval = approve))
                }
                error is AppError.Conflict || ReplyRecovery.isInterruption(error, stoppedByPerson = false) -> {
                    mutable.update { it.interrupted(Owed.Decision) }
                    // The buttons keep their progress while the tools finish.
                    recoverIfNeeded()?.join()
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

    /** Rates a stored reply; tapping the current answer clears it, and a failed rating puts the old one back. */
    private fun rate(messageId: String, helpful: Boolean) {
        val message = mutable.value.messages.firstOrNull { it.id == messageId && it.stored } ?: return
        fun show(answer: Boolean?) = mutable.update { current ->
            current.copy(messages = current.messages.map { if (it.id == messageId) it.copy(helpful = answer) else it })
        }
        val answer = if (message.helpful == helpful) null else helpful
        show(answer)
        viewModelScope.launch {
            if (rateMessage(conversationId, messageId, answer) is Outcome.Err) show(message.helpful)
        }
    }

    /** Streams a reply in. A cut connection is collected from the server; the person's Stop never is. */
    private fun stream(events: Flow<CoachEvent>) {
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
        replyJob = viewModelScope.launch {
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
                if (ReplyRecovery.isInterruption(e.error, stoppedByPerson)) {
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
        storeJob = viewModelScope.launch { loadConversation(conversationId) }
        if (mutable.value.earnsDone && !inBackground) effectChannel.trySend(ThreadEffect.ReplyDone)
    }

    @AssistedFactory
    interface Factory {
        fun create(conversationId: String): ThreadViewModel
    }

    private companion object {
        const val COMPOSER = "composer"
        const val STOP_TIMEOUT_MS = 5_000L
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
