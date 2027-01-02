package com.fernandocorreia.khepri.feature.wellbeing.data

import com.fernandocorreia.khepri.core.api.endpoint.KnowledgeApi
import com.fernandocorreia.khepri.core.common.BackgroundGrace
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.wellbeing.data.remote.KnowledgeUploadApi
import com.fernandocorreia.khepri.feature.wellbeing.data.repository.KnowledgeNotesImpl
import com.fernandocorreia.khepri.feature.wellbeing.data.repository.KnowledgeRepositoryImpl
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.AddNote
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.LibraryWrites
import java.time.Instant
import kotlinx.coroutines.runBlocking
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class KnowledgeNotesImplTest {
    private val server = StubServer()
    private val bus = FakeDataChangeBus()
    private val noGrace =
        object : BackgroundGrace {
            override suspend fun <T> run(name: String, work: suspend () -> T): T = work()

            override fun heldSince(since: Instant) = false
        }
    private val repository =
        KnowledgeRepositoryImpl(
            server.retrofit.create(KnowledgeApi::class.java),
            server.retrofit.create(KnowledgeUploadApi::class.java),
            { _, type -> "".toRequestBody(type) },
            noGrace,
        )
    private val notes = KnowledgeNotesImpl(AddNote(repository, LibraryWrites(bus, immediateAccountWrites())))

    @AfterEach fun stop() = server.close()

    @Test
    fun `a note kept from outside reaches the library, and an open one reloads`() = runBlocking {
        server.answer(server.golden("knowledge-document"), code = 201)
        assertEquals(Outcome.Ok(Unit), notes.add("Squats", "https://example.com/squat"))
        assertEquals("""POST knowledge/notes {"title":"Squats","body":"https://example.com/squat"}""", server.sent())
        assertEquals(listOf(DataScope.Knowledge), bus.emitted)
    }

    @Test
    fun `one that was not kept is not tried again, and nothing reloads`() = runBlocking {
        server.answer("""{"error":{"message":"Try again"}}""", code = 500)
        assertTrue(notes.add("Squats", "a") is Outcome.Err)
        assertEquals(1, server.requests)
        assertEquals(emptyList<DataScope>(), bus.emitted)
    }
}
