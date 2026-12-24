package com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge.document

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.testing.TestDispatcherProvider
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.core.ui.Staleness
import com.fernandocorreia.khepri.core.ui.markdown.MarkdownBlock.Code
import com.fernandocorreia.khepri.core.ui.markdown.MarkdownBlock.Heading
import com.fernandocorreia.khepri.core.ui.markdown.MarkdownBlock.Paragraph
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DocumentKind
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DocumentStatus
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DocumentText
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.LibraryWrites
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.LoadDocument
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.ReadDocumentAgain
import com.fernandocorreia.khepri.feature.wellbeing.ui.FakeKnowledge
import com.fernandocorreia.khepri.feature.wellbeing.ui.ModelTest
import com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge.previewLibrary
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DocumentViewModelTest : ModelTest() {
    private val repository = FakeKnowledge()
    private val record = previewLibrary.documents.first()

    private fun shown() =
        DocumentViewModel(
                Route.KnowledgeDocument("plan", "Plan"),
                LoadDocument(repository),
                ReadDocumentAgain(repository, LibraryWrites(bus, immediateAccountWrites())),
                navigator,
                clock,
                TestDispatcherProvider(main.dispatcher),
            )
            .also { watch(it.state) }

    private val DocumentViewModel.readable: ReadableDocument
        get() = (state.value.page.content as Loadable.Content).value

    @Test
    fun `a failed document is asked to be read again once, and its text shows when it has been`() {
        repository.document = DocumentText(record.copy(status = DocumentStatus.Failed), "")
        val model = shown()
        assertEquals(1, repository.reads)
        model.onEvent(DocumentEvent.ReadAgain)
        model.onEvent(DocumentEvent.ReadAgain)
        advance()
        assertEquals(listOf("read plan"), repository.asked)
        assertTrue(model.state.value.queued)

        repository.document = DocumentText(record, "Read at last.")
        advance(PERIOD)
        assertEquals(listOf(Paragraph("Read at last.")), model.readable.pieces.map { it.block })
        advance(TEN_MINUTES)
        assertEquals(2, repository.reads)
    }

    @Test
    fun `one that fails again says so as soon as the server has tried`() {
        repository.document = DocumentText(record.copy(status = DocumentStatus.Failed), "")
        val model = shown()
        model.onEvent(DocumentEvent.ReadAgain)
        advance()
        val tried = record.copy(status = DocumentStatus.Failed, readAt = clock.instant())
        repository.document = DocumentText(tried, "")
        advance(PERIOD)
        assertFalse(model.state.value.queued)
        advance(TEN_MINUTES)
        assertEquals(2, repository.reads)
    }

    @Test
    fun `one that is gone says so`() {
        repository.unread = AppError.NotFound(null)
        assertEquals(Loadable.Failed(AppError.NotFound(null)), shown().state.value.page.content)
    }

    @Test
    fun `one that fails again can be asked for again`() {
        repository.document = DocumentText(record.copy(status = DocumentStatus.Failed), "")
        val model = shown()
        model.onEvent(DocumentEvent.ReadAgain)
        advance()
        advance(TEN_MINUTES)
        assertFalse(model.state.value.queued)

        repository.refusal = offline
        model.onEvent(DocumentEvent.ReadAgain)
        advance()
        assertFalse(model.state.value.queued)
        assertEquals(offline, model.state.value.error)
    }

    @Test
    fun `a heading's row counts what stands over the text`() {
        val text = DocumentText(record, "# Plan\n\nIntro\n\n## Weeks")
        val readable = ReadableDocument(record, text.pieces())
        val page = PageState(Loadable.Content(readable))
        val plain = DocumentUiState("Plan", page)
        assertEquals(listOf(Lead.Header, Lead.Contents), plain.leads(readable))
        assertEquals(listOf(0, 2), readable.contents.map { it.index })

        val stale = Staleness(true, clock.instant(), LocalDate.EPOCH, ZoneOffset.UTC)
        val failed = ReadableDocument(record.copy(status = DocumentStatus.Failed), emptyList())
        val worst = plain.copy(page = page.copy(stale = stale), error = AppError.Storage)
        assertEquals(
            listOf(Lead.Stale, Lead.Header, Lead.ReadAgain, Lead.Error, Lead.NoText),
            worst.leads(failed),
        )
    }

    @Test
    fun `one heading has no contents`() {
        val blocks = DocumentText(record, "# Plan\n\nIntro").pieces()
        assertEquals(Heading(1, "Plan"), blocks.first().block)
        assertTrue(ReadableDocument(record, blocks).contents.isEmpty())
    }

    @Test
    fun `a text without a blank line is cut into pieces that lose nothing`() {
        val words = List(3_000) { "word$it" }.joinToString(" ")
        val pieces = DocumentText(record, words).pieces().map { (it.block as Paragraph).text }
        assertTrue(pieces.size > 1 && pieces.all { it.length <= LONGEST })
        assertEquals(words, pieces.joinToString(" "))

        val unbroken = "x".repeat(LONGEST * 2 + 1)
        val cut = DocumentText(record, unbroken).pieces().map { (it.block as Paragraph).text }
        assertEquals(listOf(LONGEST, LONGEST, 1), cut.map { it.length })
    }

    @Test
    fun `a long paragraph is cut after a sentence, and its pieces know they belong together`() {
        val sentence = "The left knee is warm by the fifth flight of stairs. "
        val pieces = DocumentText(record, sentence.repeat(60).trim()).pieces()
        assertEquals(listOf(false, true), pieces.map { it.continues })
        assertEquals(listOf(true, false), pieces.map { it.goesOn })
        assertTrue(pieces.all { (it.block as Paragraph).text.run { startsWith("The left") && endsWith("stairs.") } })
    }

    @Test
    fun `the parts of a long CSV scroll as far as its longest row`() {
        val rows = List(300) { "2026-10-14,$it,80.5" } + "2026-10-14,longest of all,80.5"
        val pieces = DocumentText(record.copy(kind = DocumentKind.Csv), rows.joinToString("\n")).pieces()
        assertTrue(pieces.size > 1)
        assertEquals(setOf(rows.last()), pieces.map { it.widest }.toSet())
        assertEquals(rows, pieces.flatMap { (it.block as Code).text.lines() })
    }

    @Test
    fun `a CSV keeps its rows`() {
        val csv = record.copy(kind = DocumentKind.Csv)
        assertEquals(listOf(TextPiece(Code("day,kg\n# 1,80"))), DocumentText(csv, "day,kg\n# 1,80\n").pieces())
        assertEquals(emptyList<Any>(), DocumentText(csv, " \n").pieces())
    }

    private companion object {
        const val PERIOD = 5_001L
        const val TEN_MINUTES = 600_000L
    }
}
