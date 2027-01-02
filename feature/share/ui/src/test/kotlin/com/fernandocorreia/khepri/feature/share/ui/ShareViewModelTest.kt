package com.fernandocorreia.khepri.feature.share.ui

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.common.KnowledgeNotes
import com.fernandocorreia.khepri.core.common.SessionOutlook
import com.fernandocorreia.khepri.core.common.SessionReading
import com.fernandocorreia.khepri.core.common.SharedToInbox
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.CaptureItem
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.FakeCapture
import com.fernandocorreia.khepri.core.testing.FakeReading
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.ui.capture.CaptureEvent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class ShareViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val offline = AppError.Network(interrupted = false)
    private val outlook = MutableStateFlow(SessionOutlook.SignedIn)
    private val saved = SavedStateHandle()
    private val capture = FakeCapture(FakeReading(listOf(CaptureItem("water", "drank 500 ml"))))
    private val kept = mutableListOf<String>()
    private var answer: Outcome<Unit> = Outcome.Ok(Unit)
    private var gate: CompletableDeferred<Unit>? = null

    private suspend fun keep(what: String): Outcome<Unit> {
        kept += what
        gate?.await()
        return answer
    }

    private fun model(text: String? = "https://example.com/squat", subject: String? = "How to squat") =
        ShareViewModel(
                object : SessionReading {
                    override val outlook = this@ShareViewModelTest.outlook
                },
                KnowledgeNotes { title, body -> keep("knowledge|$title|$body") },
                SharedToInbox { keep("inbox|$it") },
                capture,
                saved,
            )
            .also {
                it.take(text, subject, UNNAMED)
                advance()
            }

    private fun advance(ms: Long = 0) {
        main.dispatcher.scheduler.advanceTimeBy(ms)
        main.dispatcher.scheduler.runCurrent()
    }

    @Test
    fun `it is called by its title, else by its site, else a shared note`() {
        assertEquals("How to squat", model().state.value.title)
        assertEquals("example.com", model(subject = null).state.value.title)
        assertEquals(UNNAMED, model("Breathe out on the way up", null).state.value.title)
    }

    @Test
    fun `a page is kept as a note, with why it matters`() {
        val model = model()
        model.onEvent(ShareEvent.Title("Squats"))
        model.onEvent(ShareEvent.Save(ShareTo.Knowledge, "Why it matters: my knee"))
        advance()
        assertEquals(listOf("knowledge|Squats|https://example.com/squat\n\nWhy it matters: my knee"), kept)
        assertEquals(ShareEnd.Saved(ShareTo.Knowledge), model.state.value.end)
    }

    @Test
    fun `the inbox gets it as one text`() {
        val model = model()
        model.onEvent(ShareEvent.Save(ShareTo.Inbox, why = null))
        advance()
        assertEquals(listOf("inbox|How to squat\n\nhttps://example.com/squat"), kept)
        assertEquals(ShareEnd.Saved(ShareTo.Inbox), model.state.value.end)
    }

    @Test
    fun `a note needs a title, and the inbox does not`() {
        val model = model()
        model.onEvent(ShareEvent.Title(" "))
        assertFalse(model.state.value.canSaveToKnowledge)
        model.onEvent(ShareEvent.Save(ShareTo.Knowledge, why = null))
        advance()
        assertEquals(emptyList<String>(), kept)
        model.onEvent(ShareEvent.Save(ShareTo.Inbox, why = null))
        advance()
        assertEquals(listOf("inbox|https://example.com/squat"), kept)
    }

    @Test
    fun `two taps save once, and a save that failed can be made again`() {
        gate = CompletableDeferred()
        answer = Outcome.Err(offline)
        val model = model()
        repeat(2) { model.onEvent(ShareEvent.Save(ShareTo.Knowledge, why = null)) }
        advance()
        assertEquals(ShareTo.Knowledge, model.state.value.saving)
        assertEquals(1, kept.size)
        gate?.complete(Unit)
        advance()
        assertEquals(offline, model.state.value.error)
        assertNull(model.state.value.end)

        answer = Outcome.Ok(Unit)
        model.onEvent(ShareEvent.Save(ShareTo.Knowledge, why = null))
        advance()
        assertEquals(2, kept.size)
        assertEquals(ShareEnd.Saved(ShareTo.Knowledge), model.state.value.end)
        model.onEvent(ShareEvent.Save(ShareTo.Inbox, why = null))
        advance()
        assertEquals(2, kept.size)
    }

    @Test
    fun `what was typed survives process death`() {
        model().apply {
            onEvent(ShareEvent.Title("Squats"))
            onEvent(ShareEvent.Why("my knee"))
        }
        val again = model().state.value
        assertEquals("Squats", again.title)
        assertEquals("my knee", again.why)
    }

    @Test
    fun `a session that is not read in time is said, and one that comes later opens the form`() {
        outlook.value = SessionOutlook.Reading
        val model = model()
        advance(7_900)
        assertEquals(SessionOutlook.Reading, model.state.value.outlook)
        advance(200)
        assertEquals(SessionOutlook.Unavailable, model.state.value.outlook)
        outlook.value = SessionOutlook.SignedIn
        advance()
        assertEquals(SessionOutlook.SignedIn, model.state.value.outlook)
    }

    @Test
    fun `a short text is read when that is asked for, and logged once it is confirmed`() {
        val model = model("drank 500 ml", null)
        assertEquals(emptyList<String>(), capture.texts)
        model.onEvent(ShareEvent.LogInstead)
        advance()
        assertEquals(listOf("drank 500 ml"), capture.texts)
        assertEquals(0, capture.commits.size)
        model.onEvent(ShareEvent.Capture(CaptureEvent.Log))
        advance()
        assertEquals(1, capture.commits.size)
        assertEquals(ShareEnd.Logged(count = 1, failed = 0), model.state.value.end)
        assertEquals(emptyList<String>(), kept)
    }

    @Test
    fun `a link is never read as a sentence`() {
        val model = model()
        model.onEvent(ShareEvent.LogInstead)
        advance()
        assertNull(model.state.value.capture)
        assertEquals(emptyList<String>(), capture.texts)
    }

    @Test
    fun `without AI data sharing the window asks for it, and keeping the text still works`() {
        capture.parsed = Outcome.Err(AppError.Refused("ai_consent_required", "Allow AI data sharing first."))
        val model = model("drank 500 ml", null)
        model.onEvent(ShareEvent.LogInstead)
        advance()
        assertTrue(model.state.value.asksConsent)
        model.onEvent(ShareEvent.KeepInstead)
        advance()
        assertNull(model.state.value.capture)
        model.onEvent(ShareEvent.Save(ShareTo.Inbox, why = null))
        advance()
        assertEquals(listOf("inbox|$UNNAMED\n\ndrank 500 ml"), kept)
    }

    private companion object {
        const val UNNAMED = "Shared note"
    }
}
