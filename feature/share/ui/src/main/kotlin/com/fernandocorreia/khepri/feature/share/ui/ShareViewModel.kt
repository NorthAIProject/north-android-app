package com.fernandocorreia.khepri.feature.share.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.CaptureGateway
import com.fernandocorreia.khepri.core.common.KnowledgeNotes
import com.fernandocorreia.khepri.core.common.SessionOutlook
import com.fernandocorreia.khepri.core.common.SessionReading
import com.fernandocorreia.khepri.core.common.SharedToInbox
import com.fernandocorreia.khepri.core.model.CaptureOutcome
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.ui.capture.CaptureDraft
import com.fernandocorreia.khepri.core.ui.capture.CaptureEvent
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.share.domain.model.SharedItem
import com.fernandocorreia.khepri.feature.share.domain.model.SharedNote
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * iOS `ShareView`: keeps what was shared, or, for a short text, logs it the way Quick Add does. What was typed comes
 * back after process death; what was shared comes back with the window's intent.
 */
@HiltViewModel
class ShareViewModel
@Inject
constructor(
    session: SessionReading,
    private val notes: KnowledgeNotes,
    private val inbox: SharedToInbox,
    private val capture: CaptureGateway,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val mutable = MutableStateFlow(ShareUiState(title = saved[TITLE] ?: "", why = saved[WHY] ?: ""))
    val state: StateFlow<ShareUiState> = mutable.asStateFlow()

    private var sentence: CaptureDraft? = null
    private var following: Job? = null

    init {
        viewModelScope.launch {
            session.outlook.collectLatest { now ->
                mutable.update { it.copy(outlook = now) }
                if (now == SessionOutlook.Reading) {
                    delay(PATIENCE)
                    mutable.update { it.copy(outlook = SessionOutlook.Unavailable) }
                }
            }
        }
    }

    /**
     * What the window was opened with, called [unnamed] when nothing else names it. Only the first counts: a window
     * that is made again is told the same.
     */
    fun take(text: String?, subject: String?, unnamed: String) {
        if (mutable.value.item != null) return
        val item = SharedItem.of(text, subject)
        val name = item.title.ifEmpty { item.host ?: unnamed }
        mutable.update { it.copy(item = item, title = saved[TITLE] ?: name) }
    }

    fun onEvent(event: ShareEvent) {
        if (mutable.value.isBusy || mutable.value.end != null) return
        when (event) {
            is ShareEvent.Title -> {
                saved[TITLE] = event.text
                mutable.update { it.copy(title = event.text) }
            }
            is ShareEvent.Why -> {
                saved[WHY] = event.text
                mutable.update { it.copy(why = event.text) }
            }
            is ShareEvent.Save -> save(event)
            ShareEvent.LogInstead -> logInstead()
            ShareEvent.KeepInstead -> {
                following?.cancel()
                sentence = null
                mutable.update { it.copy(capture = null) }
            }
            is ShareEvent.Capture -> sentence?.onEvent(event.event)
        }
    }

    private fun save(event: ShareEvent.Save) {
        val asked = mutable.value
        val item = asked.item ?: return
        if (event.to == ShareTo.Knowledge && !asked.canSaveToKnowledge) return
        val note = SharedNote(item, asked.title, event.why)
        mutable.update { it.copy(saving = event.to, error = null) }
        viewModelScope.launch {
            val answer =
                when (event.to) {
                    ShareTo.Knowledge -> notes.add(asked.title, note.body)
                    ShareTo.Inbox -> inbox.add(note.inboxText)
                }
            mutable.update {
                when (answer) {
                    is Outcome.Ok -> it.copy(saving = null, end = ShareEnd.Saved(event.to))
                    is Outcome.Err -> it.copy(saving = null, error = answer.error.shown())
                }
            }
        }
    }

    /** Has the text read at once: that is what was asked for. Nothing is saved until Log. */
    private fun logInstead() {
        val item = mutable.value.item?.takeIf { it.isLoggable } ?: return
        val draft = CaptureDraft(capture, viewModelScope, typed = item.text, onLogged = ::logged)
        sentence = draft
        mutable.update { it.copy(error = null, capture = draft.state.value) }
        following = viewModelScope.launch {
            draft.state.collect { now -> mutable.update { it.copy(capture = now) } }
        }
        draft.onEvent(CaptureEvent.Review)
    }

    private fun logged(outcome: CaptureOutcome) {
        mutable.update { it.copy(end = ShareEnd.Logged(outcome.written, outcome.failed)) }
    }

    private companion object {
        const val TITLE = "share-title"
        const val WHY = "share-why"

        /** How long a session may take to be read before the window says so. It still opens when one comes later. */
        val PATIENCE = 8.seconds
    }
}
