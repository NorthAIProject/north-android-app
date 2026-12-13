package com.fernandocorreia.khepri.feature.coach.ui.thread

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.coach.domain.model.CoachEvent
import com.fernandocorreia.khepri.feature.coach.domain.model.CoachStreamException
import com.fernandocorreia.khepri.feature.coach.domain.model.MAX_ATTACHMENT_BYTES
import com.fernandocorreia.khepri.feature.coach.domain.model.PickedFile
import com.fernandocorreia.khepri.feature.coach.domain.model.ReplyRecovery
import com.fernandocorreia.khepri.feature.coach.domain.model.Role
import com.fernandocorreia.khepri.feature.coach.domain.usecase.DecideApproval
import com.fernandocorreia.khepri.feature.coach.domain.usecase.LoadConversation
import com.fernandocorreia.khepri.feature.coach.domain.usecase.ObserveThread
import com.fernandocorreia.khepri.feature.coach.domain.usecase.RateMessage
import com.fernandocorreia.khepri.feature.coach.domain.usecase.ReplyToCoach
import com.fernandocorreia.khepri.feature.coach.domain.usecase.ResumeReply
import com.fernandocorreia.khepri.feature.coach.domain.usecase.UploadAttachment
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * One conversation, ported from iOS `ConversationStore`: history, sending, the streamed reply, approvals, ratings, and
 * the file the next message carries. A reply the app stopped hearing (the app frozen in the background, a lost signal)
 * is collected from the server rather than shown as a failure ([ReplyRecovery]).
 *
 * The thread's cached page only paints the first frame: nothing is sent or allowed from it, and it is never collected
 * after, since every fetch writes it again.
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
    private val clock: Clock,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val mutable = MutableStateFlow(ThreadUiState(composer = saved[COMPOSER] ?: ""))
    val state: StateFlow<ThreadUiState> = mutable.asStateFlow()

    private var replyJob: Job? = null
    private var pollJob: Job? = null

    /** The reply being written; its id changes once, from local to the server's, when `done` arrives. */
    private var replyId: String? = null
    private var lastEventAt: Instant = Instant.EPOCH
    private var stoppedByPerson = false
    private var cutByApp = false
    private var inBackground = false

    /** Bumped by every attach and remove: an upload answering for an older one is dropped. */
    private var uploadToken = 0
    private var localIds = 0

    init {
        load()
    }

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
            is ThreadEvent.Attach -> attach(event.file)
            ThreadEvent.AttachFailed -> mutable.update { it.copy(attachmentError = AttachmentProblem.Unreadable) }
            ThreadEvent.RemoveAttachment -> {
                uploadToken++
                mutable.update { it.withoutAttachment() }
            }
            ThreadEvent.Refresh -> if (state.value.phase is ThreadPhase.Failed) load() else refresh()
            ThreadEvent.Foreground -> foreground()
            ThreadEvent.Background -> {
                inBackground = true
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
                mutable.update { if (it.messages.isEmpty()) it.showing(cached.value) else it }
            }
            val outcome = loadConversation(conversationId)
            firstPaint.cancel()
            when (outcome) {
                is Outcome.Ok -> {
                    val detail = outcome.value
                    mutable.update { it.showing(detail).copy(phase = ThreadPhase.Ready, loadError = null) }
                    // Answered on another device, reply still owed: collect it.
                    if (detail.awaitingResume) {
                        stream(resumeReply(conversationId, afterApproval = true))
                        return@launch
                    }
                    val inFlight = ReplyRecovery.replyInFlight(detail, clock.instant())
                    if (state.value.owed == null && replyJob == null && inFlight) {
                        mutable.update { it.copy(owed = Owed.Reply) }
                    }
                }
                is Outcome.Err ->
                    if (outcome.error != AppError.SignedOut) {
                        mutable.update {
                            if (it.messages.isEmpty()) it.copy(phase = ThreadPhase.Failed(outcome.error))
                            else it.copy(phase = ThreadPhase.Ready, loadError = outcome.error)
                        }
                    }
            }
            recoverIfNeeded()
        }
    }

    /** Pull to refresh: the stored conversation, once, without waiting on a reply that is not there yet. */
    private fun refresh() {
        val current = state.value
        if (current.phase != ThreadPhase.Ready || pollJob != null || current.deciding) return
        mutable.update { it.copy(replyNote = false) }
        viewModelScope.launch {
            val detail =
                when (val outcome = loadConversation(conversationId)) {
                    is Outcome.Ok -> outcome.value
                    is Outcome.Err -> {
                        if (outcome.error != AppError.SignedOut) mutable.update { it.copy(loadError = outcome.error) }
                        return@launch
                    }
                }
            mutable.update { it.showing(detail).copy(loadError = null) }
            val owed = state.value.owed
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
        val current = state.value
        val owed = current.owed != null && current.phase == ThreadPhase.Ready
        if (!owed || pollJob != null || inBackground) return null
        return viewModelScope
            .launch {
                repeat(ReplyRecovery.ATTEMPTS) { attempt ->
                    if (attempt > 0) delay(ReplyRecovery.POLL_MS)
                    val detail = (loadConversation(conversationId) as? Outcome.Ok)?.value ?: return@repeat
                    mutable.update { it.showing(detail) }
                    val owed = state.value.owed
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
     * Back from the background. A stream silent for [ReplyRecovery.IDLE_AT_FOREGROUND_MS] was most likely cut while the
     * app was frozen, on a socket that will not fail for minutes: it is treated as cut and collected.
     */
    private fun foreground() {
        inBackground = false
        val silent = Duration.between(lastEventAt, clock.instant()).toMillis()
        if (replyJob?.isActive == true && silent >= ReplyRecovery.IDLE_AT_FOREGROUND_MS) {
            cutByApp = true
            replyJob?.cancel()
        } else {
            recoverIfNeeded()
        }
    }

    private fun send() {
        val current = state.value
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
    private fun attach(file: PickedFile) {
        val token = ++uploadToken
        mutable.update { it.withoutAttachment() }
        if (file.size > MAX_ATTACHMENT_BYTES) {
            mutable.update { it.copy(attachmentError = AttachmentProblem.TooLarge) }
            return
        }
        mutable.update { it.copy(uploadingName = file.name) }
        viewModelScope.launch {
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
        val current = state.value
        val approval = current.pendingApproval ?: return
        if (current.deciding || current.owed != null || current.phase != ThreadPhase.Ready) return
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
        val message = state.value.messages.firstOrNull { it.id == messageId && it.stored } ?: return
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
                    if (event is CoachEvent.Done) event.messageId?.let { replyId = it }
                }
                finished = true
            } catch (e: CoachStreamException) {
                if (ReplyRecovery.isInterruption(e.error, stoppedByPerson)) {
                    cutOff = true
                } else if (e.error != AppError.SignedOut) {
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
                // The stored page gains the exchange, for the next open; the screen keeps what it shows.
                if (finished) viewModelScope.launch { loadConversation(conversationId) }
            }
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(conversationId: String): ThreadViewModel
    }

    private companion object {
        const val COMPOSER = "composer"
    }
}
