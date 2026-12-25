package com.fernandocorreia.khepri.feature.reviews.data

import com.fernandocorreia.khepri.core.api.endpoint.WeeklyApi
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.reviews.data.repository.WeeklyReviewRepositoryImpl
import com.fernandocorreia.khepri.feature.reviews.domain.model.RankedGoal
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeekDraft
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeekFocus
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeekVolume
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeeklyReview
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class WeeklyReviewRepositoryImplTest {
    private val server = ReviewsServer()
    private val repository = WeeklyReviewRepositoryImpl(server.retrofit.create(WeeklyApi::class.java))
    private val golden = golden("weekly-review")

    @AfterEach fun stop() = server.close()

    private suspend fun read(change: (String) -> String = { it }): WeeklyReview {
        server.answer(change(golden))
        return repository.review().value()
    }

    private fun suggesting(volume: String, reason: String?) = { body: String ->
        val given = reason?.let { ""","suggestedReason":"$it"""" }.orEmpty()
        body.replaceFirst("{", """{"suggestedVolume":"$volume"$given,""")
    }

    @Test
    fun `a review maps its golden`() = runTest {
        assertEquals(
            WeeklyReview(
                planning = LocalDate.of(2026, 10, 5),
                report = "## What moved\n\nFour check-ins.",
                last = WeekFocus(listOf("Sleep by 23:00"), WeekVolume.Hold),
                current = null,
                goals =
                    listOf(
                        RankedGoal("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa", "Run a half marathon"),
                        RankedGoal("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb", "Ship the portfolio"),
                    ),
                lighterWeekReason = null,
            ),
            read(),
        )
        assertEquals("GET /api/v1/weekly/review", server.sent())
    }

    @Test
    fun `a report still being written is not shown`() = runTest {
        assertNull(read { it.replace("\"ready\": true", "\"ready\": false") }.report)
    }

    @Test
    fun `only a lighter week is suggested, and only with its reason`() = runTest {
        val reason = "Two lifts have stalled."
        assertEquals(reason, read(suggesting("deload", reason)).lighterWeekReason)
        assertNull(read(suggesting("deload", null)).lighterWeekReason)
        assertNull(read(suggesting("deload", "")).lighterWeekReason)
        assertNull(read(suggesting("build", "You are fresh.")).lighterWeekReason)
    }

    @Test
    fun `the week is saved without the blank priorities`() = runTest {
        server.answer(golden("weekly-focus"))
        val draft =
            WeekDraft(
                LocalDate.of(2026, 10, 5),
                listOf(" Three runs ", "", "Finish the deck"),
                listOf("b", "a"),
                WeekVolume.Deload,
            )
        assertEquals(Outcome.Ok(Unit), repository.save(draft))
        assertEquals(
            "PUT /api/v1/weekly/focus " +
                """{"priorities":["Three runs","Finish the deck"],"goalOrder":["b","a"],"volume":"deload"}""",
            server.sent(),
        )
    }
}
