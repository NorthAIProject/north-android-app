package com.fernandocorreia.khepri.feature.wellbeing.data

import com.fernandocorreia.khepri.core.api.endpoint.MindApi
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.wellbeing.data.repository.JournalRepositoryImpl
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Journal
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.JournalEntry
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.MoodTrend
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class JournalRepositoryImplTest {
    private val server = StubServer()
    private val repository = JournalRepositoryImpl(server.retrofit.create(MindApi::class.java))

    @AfterEach fun stop() = server.close()

    @Test
    fun `the entries come with the averages beside them`() = runBlocking {
        server.answer(server.golden("journal"))
        val entry =
            JournalEntry(
                "b4b4b4b4-b4b4-b4b4-b4b4-b4b4b4b4b4b4",
                "Hard week, but the long run felt good.",
                mood = 4,
                Instant.parse("2026-09-24T21:00:00Z"),
            )
        val journal = Journal(listOf(entry), MoodTrend(mood = 3.6, energy = 3.2, checkIns = 9))
        assertEquals(Outcome.Ok(journal), repository.journal())
        assertEquals("GET mind/journal", server.sent())
    }

    @Test
    fun `an entry goes with its mood, or without one`() = runBlocking {
        val written =
            """{"id":"b4b4b4b4-b4b4-b4b4-b4b4-b4b4b4b4b4b4","content":"x","createdAt":"2026-09-24T21:00:00Z"}"""
        server.answer(written, code = 201)
        server.answer(written, code = 201)
        assertEquals(Outcome.Ok(Unit), repository.write("Good run", mood = 5))
        assertEquals(Outcome.Ok(Unit), repository.write("Good run", mood = null))
        assertEquals("""POST mind/journal {"content":"Good run","mood":5}""", server.sent())
        assertEquals("""POST mind/journal {"content":"Good run"}""", server.sent())
    }
}
