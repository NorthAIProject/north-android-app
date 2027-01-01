package com.fernandocorreia.khepri.feature.crews.ui.list

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.common.UnreadCounts
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.crews.domain.usecase.CreateCrew
import com.fernandocorreia.khepri.feature.crews.domain.usecase.LoadCrews
import com.fernandocorreia.khepri.feature.crews.ui.CrewsModelTest
import com.fernandocorreia.khepri.feature.crews.ui.FakeUnread
import com.fernandocorreia.khepri.feature.crews.ui.components.previewCrew
import kotlinx.coroutines.CompletableDeferred
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class CrewsViewModelTest : CrewsModelTest() {
    private val saved = SavedStateHandle()
    private val unread = FakeUnread()

    private fun model(handle: SavedStateHandle = saved) =
        CrewsViewModel(LoadCrews(server), unread, CreateCrew(server, writes), navigator, handle, clock, bus).also {
            watch(it.state)
        }

    private fun CrewsViewModel.send(vararg events: CrewsEvent) {
        events.forEach(::onEvent)
        settle()
    }

    private val CrewsViewModel.naming
        get() = state.value.naming

    @Test
    fun `the crews are listed, and one opens under its name`() {
        val model = model()
        assertEquals(listOf(previewCrew), (model.state.value.page.content as Loadable.Content).value)
        model.send(CrewsEvent.Open(previewCrew))
        assertEquals(listOf(AppDestination.CrewChannel("c1", null, "Morning runners")), navigator.opened)
        model.send(CrewsEvent.Back)
        assertEquals(listOf<Route>(Route.Section("crews")), navigator.closed)
    }

    @Test
    fun `each read asks what is unread too, and a crew shows its own`() {
        val model = model()
        assertEquals(1, unread.asked)
        model.send(CrewsEvent.Refresh)
        assertEquals(2, unread.asked)
        unread.counts.value = UnreadCounts(3, mapOf("c1" to 3))
        settle()
        assertEquals(3, model.state.value.unread.of("C1"))
    }

    @Test
    fun `without a network the list on disk is there, and says that it is old`() {
        server.kept.value = Cached(listOf(previewCrew), clock.instant())
        server.crews = Outcome.Err(offline)
        val page = model().state.value.page
        assertEquals(listOf(previewCrew), (page.content as Loadable.Content).value)
        assertNotNull(page.stale)
    }

    @Test
    fun `a new crew is made once, closes the dialog and opens`() {
        val model = model()
        server.gate = CompletableDeferred()
        model.send(CrewsEvent.New, CrewsEvent.Create)
        assertEquals(emptyList<String>(), server.asked)
        model.send(CrewsEvent.Name("Leg day"), CrewsEvent.Create, CrewsEvent.Create)
        // What is being made cannot be renamed or dropped.
        model.send(CrewsEvent.Name("Other"), CrewsEvent.CloseNew)
        assertEquals(NewCrew("Leg day", creating = true, crewsBefore = setOf("c1")), model.naming)
        server.gate?.complete(Unit)
        settle()
        assertEquals(listOf("create Leg day"), server.asked)
        assertNull(model.naming)
        assertEquals(listOf(AppDestination.CrewChannel("c1", null, "Leg day")), navigator.opened)
        assertEquals(listOf(DataScope.Crews), bus.emitted)
        assertEquals(2, server.reads)
    }

    @Test
    fun `a refused crew keeps its name and says why, and the list is read in case it was made`() {
        val model = model()
        server.refusal = AppError.FieldValidation("Check it.", mapOf("name" to "Give the crew a name."))
        model.send(CrewsEvent.New, CrewsEvent.Name("Leg day"), CrewsEvent.Create)
        assertEquals("Leg day", model.naming?.name)
        assertFalse(model.naming?.creating ?: true)
        assertEquals("Give the crew a name.", (model.naming?.error as AppError.FieldValidation).message)
        assertEquals(2, server.reads)
        model.send(CrewsEvent.Name("Leg days"))
        assertNull(model.naming?.error)
    }

    @Test
    fun `a crew made although its answer was lost opens, and is not made twice`() {
        val model = model()
        server.refusal = offline
        server.makesAnyway = true
        model.send(CrewsEvent.New, CrewsEvent.Name("Morning runners"), CrewsEvent.Create)
        assertNull(model.naming)
        assertEquals(listOf(AppDestination.CrewChannel("c9", null, "Morning runners")), navigator.opened)
        assertEquals(1, server.asked.size)
    }

    @Test
    fun `sent again after a lost answer, or by a new process, it looks for the crew first`() {
        val model = model()
        server.refusal = offline
        model.send(CrewsEvent.New, CrewsEvent.Name("Leg day"))
        server.crews = Outcome.Err(offline)
        model.send(CrewsEvent.Create)
        assertEquals(offline, model.naming?.error)
        val saved = SavedStateHandle(saved.keys().associateWith { saved[it] })
        // Still no way to know.
        model.send(CrewsEvent.Create)
        assertEquals(listOf("create Leg day"), server.asked)
        server.refusal = null
        server.crews = Outcome.Ok(listOf(previewCrew, previewCrew.copy(id = "c9", name = "Leg day")))
        model(saved).send(CrewsEvent.Create)
        assertEquals(listOf("create Leg day"), server.asked)
        assertEquals(listOf(AppDestination.CrewChannel("c9", null, "Leg day")), navigator.opened)
        // It was not made: now it is.
        server.crews = Outcome.Ok(listOf(previewCrew))
        model.send(CrewsEvent.Create)
        assertEquals(listOf("create Leg day", "create Leg day"), server.asked)
        assertNull(model.naming)
    }

    @Test
    fun `an older crew of the same name is not taken for the new one when the list never loaded`() {
        server.crews = Outcome.Err(offline)
        val model = model()
        server.crews = Outcome.Ok(listOf(previewCrew))
        server.refusal = offline
        model.send(CrewsEvent.New, CrewsEvent.Name("Morning runners"), CrewsEvent.Create)
        assertEquals(emptyList<AppDestination>(), navigator.opened)
        assertEquals(offline, model.naming?.error)
    }

    @Test
    fun `a name is at most forty characters, and outlives the process`() {
        model().send(CrewsEvent.New, CrewsEvent.Name("a".repeat(50)))
        assertEquals("a".repeat(40), model(SavedStateHandle(saved.keys().associateWith { saved[it] })).naming?.name)
        model().send(CrewsEvent.CloseNew)
        assertNull(model().naming)
    }

    @Test
    fun `a crew changed elsewhere is read again`() {
        val model = model()
        server.crews = Outcome.Ok(emptyList())
        bus.changed(DataScope.Crews)
        settle()
        assertEquals(emptyList<Any>(), (model.state.value.page.content as Loadable.Content).value)
    }
}
