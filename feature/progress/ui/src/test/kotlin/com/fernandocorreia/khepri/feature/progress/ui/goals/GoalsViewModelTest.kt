package com.fernandocorreia.khepri.feature.progress.ui.goals

import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadGoals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class GoalsViewModelTest : GoalModelTest() {
    private val model by lazy { GoalsViewModel(LoadGoals(repository), navigator, clock, bus) }

    private val page
        get() = model.state.value.page

    private fun send(event: GoalsEvent) {
        model.onEvent(event)
        settle()
    }

    @Test
    fun `a goal changed anywhere is read again`() {
        watch(model.state)
        assertEquals(Loadable.Content(previewGoals), page.content)
        repository.goals = previewGoals.take(1)
        bus.changed(DataScope.Goals)
        settle()
        assertEquals(Loadable.Content(previewGoals.take(1)), page.content)
    }

    @Test
    fun `a refresh that fails keeps the list and says so`() {
        watch(model.state)
        repository.unread = offline
        send(GoalsEvent.Refresh)
        assertEquals(Loadable.Content(previewGoals), page.content)
        assertNotNull(page.stale)
        repository.unread = null
        send(GoalsEvent.Refresh)
        assertNull(page.stale)
    }

    @Test
    fun `a first read that fails can be tried again`() {
        repository.unread = offline
        watch(model.state)
        assertEquals(Loadable.Failed(offline), page.content)
        repository.unread = null
        send(GoalsEvent.Refresh)
        assertEquals(Loadable.Content(previewGoals), page.content)
    }

    @Test
    fun `a row opens its goal, and New an empty form`() {
        send(GoalsEvent.Open("half"))
        send(GoalsEvent.New)
        assertEquals(listOf(Route.Goal("half"), Sheet.GoalForm()), navigator.pushed)
    }
}
