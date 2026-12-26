package com.fernandocorreia.khepri.feature.reviews.ui.reports.detail

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.reviews.domain.model.ReportStatus
import com.fernandocorreia.khepri.feature.reviews.domain.usecase.ArchiveReport
import com.fernandocorreia.khepri.feature.reviews.domain.usecase.LoadReport
import com.fernandocorreia.khepri.feature.reviews.domain.usecase.RateReport
import com.fernandocorreia.khepri.feature.reviews.ui.ReviewsModelTest
import com.fernandocorreia.khepri.feature.reviews.ui.reports.FakeReports
import com.fernandocorreia.khepri.feature.reviews.ui.reports.previewWeeklyReport
import kotlinx.coroutines.CompletableDeferred
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ReportViewModelTest : ReviewsModelTest() {
    private val route = Route.Report("w")
    private val repository = FakeReports()
    private val model by lazy {
        ReportViewModel(
            route,
            LoadReport(repository),
            RateReport(repository, writes),
            ArchiveReport(repository, bus, writes),
            navigator,
            clock,
        )
    }

    private val state
        get() = model.state.value

    private fun send(event: ReportEvent) {
        model.onEvent(event)
        settle()
    }

    @Test
    fun `the text is split into its opening and sections`() {
        watch(model.state)
        val text = (state.page.content as Loadable.Content).value.text
        assertEquals(1, text.lead.size)
        assertEquals(listOf("What moved", "What stalled", "Next week"), text.sections.map { it.heading })
        assertTrue(state.canRate && state.canArchive)
    }

    @Test
    fun `an answer shows at once, and tapped again it is taken back`() {
        repository.report = previewWeeklyReport.copy(helpful = null)
        watch(model.state)
        repository.gate = CompletableDeferred()
        send(ReportEvent.Rate(helpful = false))
        assertEquals(false, state.helpful)
        // A second tap waits for the first to be answered.
        send(ReportEvent.Rate(helpful = true))
        repository.gate?.complete(Unit)
        settle()
        assertEquals(false, state.helpful)
        send(ReportEvent.Rate(helpful = false))
        assertNull(state.helpful)
        assertEquals(listOf("w", "rate false", "rate null"), repository.asked)
    }

    @Test
    fun `a refused rating goes back to what it was`() {
        watch(model.state)
        repository.refusal = offline
        send(ReportEvent.Rate(helpful = false))
        assertEquals(true, state.helpful)
        assertEquals(offline, state.error)
        repository.refusal = null
        send(ReportEvent.Rate(helpful = false))
        assertNull(state.error)
    }

    @Test
    fun `a read that began before a rating does not undo it`() {
        watch(model.state)
        repository.readGate = CompletableDeferred()
        send(ReportEvent.Refresh)
        send(ReportEvent.Rate(helpful = false))
        repository.readGate?.complete(Unit)
        settle()
        assertEquals(false, state.helpful)
    }

    @Test
    fun `putting it away closes the page and tells the list`() {
        watch(model.state)
        send(ReportEvent.Archive)
        assertEquals(listOf<Route>(route), navigator.closed)
        assertEquals(listOf(DataScope.Reports), bus.emitted)
    }

    @Test
    fun `one that could not be put away stays, with the reason`() {
        watch(model.state)
        repository.refusal = AppError.Server(500, null, null)
        send(ReportEvent.Archive)
        assertEquals(emptyList<Route>(), navigator.closed)
        assertEquals(repository.refusal, state.error)
        assertFalse(state.archiving)
    }

    @Test
    fun `one still being written has nothing to rate`() {
        repository.report =
            previewWeeklyReport.copy(
                summary = previewWeeklyReport.summary.copy(status = ReportStatus.BeingWritten),
                body = "",
            )
        watch(model.state)
        assertFalse(state.canRate)
    }
}
