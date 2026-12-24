package com.fernandocorreia.khepri.feature.wellbeing.data

import com.fernandocorreia.khepri.core.api.endpoint.KnowledgeApi
import com.fernandocorreia.khepri.core.common.BackgroundGrace
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.feature.wellbeing.data.remote.KnowledgeUploadApi
import com.fernandocorreia.khepri.feature.wellbeing.data.remote.documentKind
import com.fernandocorreia.khepri.feature.wellbeing.data.repository.KnowledgeRepositoryImpl
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DocumentKind
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DocumentStatus
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DocumentText
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.HitRun
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Library
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.LibraryCounts
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.LibraryDocument
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.SearchHit
import java.time.Instant
import kotlinx.coroutines.runBlocking
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class KnowledgeRepositoryImplTest {
    private val server = StubServer()
    private val graces = mutableListOf<String>()
    private val grace =
        object : BackgroundGrace {
            override suspend fun <T> run(name: String, work: suspend () -> T): T {
                graces += name
                return work()
            }

            override fun heldSince(since: Instant) = false
        }
    private val repository =
        KnowledgeRepositoryImpl(
            server.retrofit.create(KnowledgeApi::class.java),
            server.retrofit.create(KnowledgeUploadApi::class.java),
            { _, type -> "# Plan".toRequestBody(type) },
            grace,
        )

    @AfterEach fun stop() = server.close()

    private val plan =
        LibraryDocument(
            "c9c9c9c9-c9c9-c9c9-c9c9-c9c9c9c9c9c9",
            "Marathon plan.md",
            DocumentKind.Markdown,
            bytes = 4210,
            DocumentStatus.Ready,
            createdAt = Instant.parse("2026-09-20T09:59:00Z"),
            readAt = Instant.parse("2026-09-20T10:00:00Z"),
        )

    @Test
    fun `the library, a search and a document are read as the contract has them`() = runBlocking {
        server.answer(server.golden("knowledge"))
        assertEquals(Outcome.Ok(Library(listOf(plan), LibraryCounts(1, 0, 0))), repository.library())
        assertEquals("GET knowledge", server.sent())

        server.answer(server.golden("knowledge-search"))
        val runs = listOf(HitRun("Week 1: three ", false), HitRun("easy runs", true), HitRun(".", false))
        val hit = SearchHit(plan.id, "Marathon plan.md", listOf("Marathon plan"), runs)
        assertEquals(Outcome.Ok(listOf(hit)), repository.search("easy runs"))
        assertEquals("GET knowledge/search?q=easy%20runs&limit=20", server.sent())

        server.answer(server.golden("knowledge-document"))
        val text = DocumentText(plan, "# Marathon plan\nWeek 1: three easy runs.")
        assertEquals(Outcome.Ok(text), repository.document(plan.id))
        assertEquals("GET knowledge/${plan.id}", server.sent())
    }

    @Test
    fun `a status this build does not know reads as ready`() = runBlocking {
        server.answer(server.golden("knowledge").replace("\"status\": \"ready\"", "\"status\": \"archived\""))
        assertEquals(DocumentStatus.Ready, (repository.library() as Outcome.Ok).value.documents.single().status)
    }

    @Test
    fun `a file goes up under its own name, and finishes though the person looks away`() = runBlocking {
        val answer = server.golden("knowledge-document")
        server.answer(answer, code = 201)
        val file = PickedFile("content://files/1", "Plan.md", "application/octet-stream", size = 6)
        assertEquals(Outcome.Ok(Unit), repository.upload(file))
        val sent = server.sent()
        assertTrue(sent.startsWith("POST knowledge/uploads --"), sent)
        assertTrue("name=\"file\"; filename=\"Plan.md\"" in sent, sent)
        assertTrue("Content-Type: text/markdown" in sent, sent)
        assertEquals(listOf("Knowledge upload"), graces)
    }

    @Test
    fun `notes, deletes and re-reads`() = runBlocking {
        server.answer(server.golden("knowledge-document"), code = 201)
        assertEquals(Outcome.Ok(Unit), repository.addNote("Knee", "Wall sits"))
        assertEquals("""POST knowledge/notes {"title":"Knee","body":"Wall sits"}""", server.sent())
        server.answerNothing(204)
        assertEquals(Outcome.Ok(Unit), repository.delete("d1"))
        assertEquals("DELETE knowledge/d1", server.sent())
        server.answerNothing(202)
        assertEquals(Outcome.Ok(Unit), repository.readAgain("d1"))
        assertEquals("POST knowledge/d1/reindex", server.sent())
        server.answerNothing(202)
        assertEquals(Outcome.Ok(Unit), repository.readAllAgain())
        assertEquals("POST knowledge/reindex", server.sent())
    }

    @Test
    fun `a document is named as the web names it`() {
        assertEquals(DocumentKind.Note, documentKind("note", "text/markdown"))
        assertEquals(DocumentKind.Pdf, documentKind("upload", "application/PDF"))
        assertEquals(DocumentKind.Csv, documentKind("upload", "text/csv"))
        assertEquals(DocumentKind.Text, documentKind("upload", "text/plain"))
    }
}
