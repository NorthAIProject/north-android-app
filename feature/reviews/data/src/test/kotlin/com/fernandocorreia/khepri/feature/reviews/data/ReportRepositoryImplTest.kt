package com.fernandocorreia.khepri.feature.reviews.data

import com.fernandocorreia.khepri.core.api.endpoint.ReportsApi
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.reviews.data.repository.ReportRepositoryImpl
import com.fernandocorreia.khepri.feature.reviews.domain.model.Report
import com.fernandocorreia.khepri.feature.reviews.domain.model.ReportKind
import com.fernandocorreia.khepri.feature.reviews.domain.model.ReportStatus
import com.fernandocorreia.khepri.feature.reviews.domain.model.ReportSummary
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ReportRepositoryImplTest {
    private val server = ReviewsServer()
    private val repository = ReportRepositoryImpl(server.retrofit.create(ReportsApi::class.java))
    private val week =
        ReportSummary(
            id = "f6f6f6f6-f6f6-f6f6-f6f6-f6f6f6f6f6f6",
            kind = ReportKind.Weekly,
            title = "Week of 14 September",
            from = LocalDate.of(2026, 9, 14),
            until = LocalDate.of(2026, 9, 20),
            status = ReportStatus.Ready,
            writtenAt = Instant.parse("2026-09-21T07:00:00Z"),
            archived = false,
        )

    @AfterEach fun stop() = server.close()

    @Test
    fun `the list maps its golden`() = runTest {
        server.answer(golden("reports"))
        assertEquals(Outcome.Ok(listOf(week)), repository.reports(archived = true))
        assertEquals("GET /api/v1/reports?archived=true", server.sent())
    }

    @Test
    fun `a state or a kind added later does not lose the list`() = runTest {
        server.answer(golden("reports").replace("\"ready\"", "\"queued\"").replace("\"weekly\"", "\"monthly\""))
        val report = repository.reports(archived = false).value().single()
        assertEquals(ReportKind.Briefing to ReportStatus.Ready, report.kind to report.status)
    }

    @Test
    fun `a report maps its golden`() = runTest {
        server.answer(golden("report"))
        val report = Report(week, "## The week\n\nFour sessions, sleep steady at 7.2 h.", helpful = true)
        assertEquals(Outcome.Ok(report), repository.report("f6"))
        assertEquals("GET /api/v1/reports/f6", server.sent())
    }

    @Test
    fun `a rating is sent, and taken back with a null that is written out`() = runTest {
        server.answer(golden("report"))
        assertEquals(true, repository.rate("f6", helpful = true).value().helpful)
        assertEquals("""PUT /api/v1/reports/f6/helpful {"helpful":true}""", server.sent())
        server.answer(golden("report").replace("\"helpful\": true", "\"helpful\": null"))
        assertNull(repository.rate("f6", helpful = null).value().helpful)
        assertEquals("""PUT /api/v1/reports/f6/helpful {"helpful":null}""", server.sent())
    }

    @Test
    fun `archiving answers with nothing`() = runTest {
        server.answer("", code = 204)
        assertEquals(Outcome.Ok(Unit), repository.archive("f6"))
        assertEquals("POST /api/v1/reports/f6/archive", server.sent())
    }
}
