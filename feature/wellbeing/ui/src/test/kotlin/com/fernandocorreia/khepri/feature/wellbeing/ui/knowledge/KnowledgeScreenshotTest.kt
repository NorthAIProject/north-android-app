package com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge

import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DocumentKind
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DocumentStatus
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DocumentText
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Library
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.LibraryCounts
import com.fernandocorreia.khepri.feature.wellbeing.ui.WellbeingShots
import com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge.document.DocumentContent
import com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge.document.DocumentEvent
import com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge.document.DocumentUiState
import com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge.document.ReadableDocument
import com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge.document.pieces
import com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge.document.previewPage
import com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge.document.previewReadable
import com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge.note.NoteContent
import com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge.note.NoteUiState
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class KnowledgeScreenshotTest : WellbeingShots() {
    private val full = KnowledgeUiState(PageState(Loadable.Content(previewLibrary)), now = previewNow)
    private var state by mutableStateOf(full)
    private var document by mutableStateOf(DocumentUiState("Knee plan from the physio", previewPage, now = previewNow))
    private val events = mutableListOf<KnowledgeEvent>()
    private var picks = 0

    private fun showLibrary() = show { KnowledgeContent(state, { events += it }, { picks++ }) }

    private fun showDocument(onEvent: (DocumentEvent) -> Unit = {}) = show { DocumentContent(document, onEvent) }

    @Test
    fun `a library`() {
        showLibrary()
        everyVariant("knowledge")
        tap("document-plan")
        assertEquals(listOf<KnowledgeEvent>(KnowledgeEvent.Open("plan", "Knee plan from the physio")), events)
    }

    @Test
    fun `an empty library, with both ways to start one`() {
        state = full.copy(page = PageState(Loadable.Content(Library(emptyList(), LibraryCounts(0, 0, 0)))))
        showLibrary()
        shots.capture("knowledge_empty")
        tap("empty-add-file")
        tap("empty-write-note")
        assertEquals(1, picks)
        assertEquals(listOf<KnowledgeEvent>(KnowledgeEvent.WriteNote), events)
        large("knowledge_empty_2x_pt_pt")
    }

    @Test
    fun `waiting, failed, uploading and refused`() {
        state = KnowledgeUiState(PageState(Loadable.Loading))
        showLibrary()
        shots.capture("knowledge_loading")
        state = KnowledgeUiState(PageState(Loadable.Failed(offline)))
        shots.capture("knowledge_failed")
        state = full.copy(uploading = true)
        shots.capture("knowledge_uploading")
        state = full.copy(problem = KnowledgeProblem.TooLarge, removing = setOf("plan"))
        shots.capture("knowledge_refused")
    }

    @Test
    fun `what a search finds`() {
        state = full.copy(search = LibrarySearch("knee", previewHits))
        showLibrary()
        everyVariant("knowledge_matches")
        state = full.copy(search = LibrarySearch("swimming", emptyList()))
        shots.capture("knowledge_no_matches")
        state = full.copy(search = LibrarySearch("swimming", error = offline))
        shots.capture("knowledge_search_failed")
        tap("knowledge-search-error-retry")
        assertEquals(listOf<KnowledgeEvent>(KnowledgeEvent.SearchAgain), events)
    }

    @Test
    fun `the menu, once everything is queued`() {
        state = full.copy(queued = true)
        showLibrary()
        tap("knowledge-add")
        compose.onNodeWithTag("menu-read-again").assertIsNotEnabled()
        shots.captureScreen("knowledge_menu")
    }

    @Test
    @Config(qualifiers = "w360dp-h1300dp-xhdpi")
    fun `a document`() {
        showDocument()
        shots.capture("document")
        shots.appearance = Appearance.Dark
        shots.capture("document_dark")
    }

    @Test
    @Config(qualifiers = "w360dp-h2400dp-xhdpi")
    fun `a document in large Portuguese text`() {
        showDocument()
        large("document_2x_pt_pt")
    }

    /** Its rows are in two parts, which look and scroll as one. */
    @Test
    @Config(qualifiers = "w360dp-h1300dp-xhdpi")
    fun `a long table`() {
        val rows = List(48) { "2026-10-14,squat,3x${it + 1},40.0 kg,rest 2:00,left knee fine" + ",slow".repeat(it % 3) }
        val csv = previewReadable.document.copy(kind = DocumentKind.Csv)
        val table = ReadableDocument(csv, DocumentText(csv, rows.joinToString("\n")).pieces())
        assertEquals(2, table.pieces.size)
        document = document.copy(page = PageState(Loadable.Content(table)))
        showDocument()
        compose.onNodeWithTag("block-1").performTouchInput { swipeLeft() }
        compose.waitForIdle()
        shots.capture("document_long_table")
    }

    @Test
    fun `a heading in the contents brings its text into view`() {
        showDocument()
        val last = previewReadable.contents.last()
        tap("contents-${last.index}")
        compose.waitForIdle()
        compose.onNodeWithTag("block-${last.index}").assertIsDisplayed()
    }

    @Test
    fun `one that failed, one still being read`() {
        val failed = previewLibrary.documents.first { it.status == DocumentStatus.Failed }
        val pending = previewLibrary.documents.first { it.status == DocumentStatus.Pending }
        document =
            DocumentUiState(
                failed.title,
                PageState(Loadable.Content(ReadableDocument(failed, emptyList()))),
                now = previewNow,
            )
        val asked = mutableListOf<DocumentEvent>()
        showDocument { asked += it }
        tap("document-read-again")
        assertEquals(listOf<DocumentEvent>(DocumentEvent.ReadAgain), asked)
        document = document.copy(queued = true)
        shots.capture("document_failed")
        document =
            DocumentUiState(
                pending.title,
                PageState(Loadable.Content(ReadableDocument(pending, emptyList()))),
                now = previewNow,
            )
        shots.capture("document_being_read")
    }

    @Test
    fun `the note sheet`() {
        show {
            Surface(color = KhepriTheme.colors.background) {
                NoteContent(NoteUiState("What hurts", "The left knee, on stairs.", error = offline), onEvent = {})
            }
        }
        shots.capture("note")
        large("note_2x_pt_pt")
    }
}
