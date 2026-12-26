package com.fernandocorreia.khepri.feature.reviews.data

import com.fernandocorreia.khepri.core.api.endpoint.RecapApi
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.reviews.data.repository.RecapRepositoryImpl
import com.fernandocorreia.khepri.feature.reviews.domain.model.RecapAudience
import com.fernandocorreia.khepri.feature.reviews.domain.model.RecapHighlight
import com.fernandocorreia.khepri.feature.reviews.domain.model.RecapRange
import com.fernandocorreia.khepri.feature.reviews.domain.model.RecapTotals
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class RecapRepositoryImplTest {
    private val server = ReviewsServer()
    private val repository = RecapRepositoryImpl(server.retrofit.create(RecapApi::class.java))

    @AfterEach fun stop() = server.close()

    @Test
    fun `a week maps its golden`() = runTest {
        server.answer(golden("recap"))
        val recap = repository.recap(RecapRange.Week).value()
        assertEquals("GET /api/v1/recap?range=week", server.sent())
        assertEquals(LocalDate.of(2026, 10, 9) to LocalDate.of(2026, 10, 15), recap.since to recap.until)
        assertEquals(RecapTotals(activeDays = 3, workouts = 1, sets = 3, foodLogs = 2, checkIns = 1), recap.totals)
        assertEquals(RecapTotals(activeDays = 1, workouts = 1, sets = 0, foodLogs = 0, checkIns = 0), recap.before)
        assertEquals(4, recap.checkInStreak)
        // Sets without a finished workout are training too, and the last day had a workout and a check-in.
        assertEquals(listOf(0, 1, 0, 1, 0, 0, 2), recap.days.map { it.areas })
        assertEquals(listOf(1, 6), recap.days.indices.filter { recap.days[it].trained })
        assertEquals(
            listOf(RecapHighlight("Finished Legs", Instant.parse("2026-10-14T23:30:00Z"))),
            recap.highlights,
        )
    }

    @Test
    fun `a month asks for one`() = runTest {
        server.answer(golden("recap"))
        repository.recap(RecapRange.Month)
        assertEquals("GET /api/v1/recap?range=month", server.sent())
    }

    @Test
    fun `a post says who sees it`() = runTest {
        server.answer(golden("recap-shared").replace("true", "false"))
        assertEquals(Outcome.Ok(RecapAudience.OnlyYou), repository.post(RecapRange.Month, shareTraining = false))
        assertEquals("""POST /api/v1/recap/share {"range":"month","shareTraining":false}""", server.sent())
        server.answer(golden("recap-shared"))
        assertEquals(Outcome.Ok(RecapAudience.Friends), repository.post(RecapRange.Week, shareTraining = true))
        assertEquals("""POST /api/v1/recap/share {"range":"week","shareTraining":true}""", server.sent())
    }

    @Test
    fun `an answer that is no recap is an error, not a crash`() = runTest {
        server.answer("{}")
        assertEquals(Outcome.Err(AppError.InvalidResponse), repository.recap(RecapRange.Week))
    }
}
