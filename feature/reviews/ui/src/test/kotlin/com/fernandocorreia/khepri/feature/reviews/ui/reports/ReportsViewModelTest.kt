package com.fernandocorreia.khepri.feature.reviews.ui.reports

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.reviews.domain.usecase.LoadReports
import com.fernandocorreia.khepri.feature.reviews.ui.ReviewsModelTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test

class ReportsViewModelTest : ReviewsModelTest() {
    private val repository = FakeReports()
    private val saved = SavedStateHandle()
    private val model by lazy { ReportsViewModel(LoadReports(repository), navigator, clock, bus, saved) }

    private fun send(event: ReportsEvent) {
        model.onEvent(event)
        settle()
    }

    private val page
        get() = model.state.value.page

    @Test
    fun `the archived reports are a list of their own`() {
        repository.listed = previewReportList.map { it.copy(archived = it.id == "f") }
        watch(model.state)
        assertEquals(Loadable.Content(repository.listed.filterNot { it.archived }), page.content)
        send(ReportsEvent.ShowArchived(true))
        assertEquals(true, model.state.value.archived)
        assertEquals(Loadable.Content(repository.listed.filter { it.archived }), page.content)
        assertEquals(listOf("current", "archived"), repository.asked)
        val again = ReportsViewModel(LoadReports(repository), navigator, clock, bus, saved)
        assertEquals(true, again.state.value.archived)
    }

    @Test
    fun `a failure on one list says nothing of the other`() {
        repository.unread = offline
        watch(model.state)
        assertEquals(Loadable.Failed(offline), page.content)
        repository.unread = null
        send(ReportsEvent.ShowArchived(true))
        assertEquals(Loadable.Content(emptyList<Any>()), page.content)
    }

    @Test
    fun `a report put away leaves the list, and the archive nobody opened is not read`() {
        watch(model.state)
        repository.listed = previewReportList.drop(1)
        bus.changed(DataScope.Reports)
        settle()
        assertEquals(Loadable.Content(previewReportList.drop(1)), page.content)
        assertEquals(listOf("current", "current"), repository.asked)
    }

    @Test
    fun `a refresh that fails keeps the list and says so`() {
        watch(model.state)
        repository.unread = offline
        send(ReportsEvent.Refresh)
        assertEquals(Loadable.Content(previewReportList), page.content)
        assertNotNull(page.stale)
    }

    @Test
    fun `a row opens its report`() {
        send(ReportsEvent.Open("w"))
        assertEquals(listOf<Route>(Route.Report("w")), navigator.pushed)
    }
}
