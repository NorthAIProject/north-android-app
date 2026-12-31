package com.fernandocorreia.khepri.feature.crews.ui.join

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.feature.crews.domain.usecase.JoinCrew
import com.fernandocorreia.khepri.feature.crews.domain.usecase.LookBehindLink
import com.fernandocorreia.khepri.feature.crews.ui.CrewsModelTest
import com.fernandocorreia.khepri.feature.crews.ui.FakeLinks
import com.fernandocorreia.khepri.feature.crews.ui.components.previewCrew
import kotlinx.coroutines.CompletableDeferred
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class JoinCrewViewModelTest : CrewsModelTest() {
    private val route = Sheet.JoinCrew("q8w3n5k2ht")
    private val link = AppDestination.CrewJoin("q8w3n5k2ht")
    private val links = FakeLinks(link)
    private val space = AppDestination.CrewChannel("c1", null, "Morning runners")

    init {
        server.crews = Outcome.Ok(emptyList())
    }

    private val model by lazy {
        JoinCrewViewModel(route, LookBehindLink(server), JoinCrew(server, writes), links, navigator).also {
            watch(it.state)
        }
    }

    private fun send(vararg events: JoinCrewEvent) {
        events.forEach(model::onEvent)
        settle()
    }

    @Test
    fun `it asks, and joins nothing until the answer`() {
        assertEquals(JoinCrewUiState(previewCrew), model.state.value)
        assertEquals(emptyList<String>(), server.asked)
        assertTrue(link in links.kept)
    }

    @Test
    fun `join joins once, uses the link up and opens the crew in place of the question`() {
        model
        server.gate = CompletableDeferred()
        send(JoinCrewEvent.Join, JoinCrewEvent.Join, JoinCrewEvent.Close)
        assertTrue(model.state.value.joining)
        assertEquals(emptyList<Route>(), navigator.closed)
        server.gate?.complete(Unit)
        settle()
        assertEquals(listOf("join q8w3n5k2ht"), server.asked)
        assertFalse(link in links.kept)
        assertEquals(listOf<Route>(route), navigator.closed)
        assertEquals(listOf<AppDestination>(space), navigator.opened)
    }

    @Test
    fun `cancel uses the link up and joins nothing`() {
        send(JoinCrewEvent.Close)
        assertFalse(link in links.kept)
        assertEquals(listOf<Route>(route), navigator.closed)
        assertEquals(emptyList<String>(), server.asked)
        assertEquals(emptyList<AppDestination>(), navigator.opened)
    }

    @Test
    fun `a crew you are in opens without a question`() {
        server.crews = Outcome.Ok(listOf(previewCrew))
        model
        assertEquals(emptyList<String>(), server.asked)
        assertEquals(listOf<AppDestination>(space), navigator.opened)
        assertEquals(listOf<Route>(route), navigator.closed)
        assertFalse(link in links.kept)
    }

    @Test
    fun `cancel before the crew is known opens nothing when it comes`() {
        server.crews = Outcome.Ok(listOf(previewCrew))
        server.readGate = CompletableDeferred()
        send(JoinCrewEvent.Close)
        server.readGate?.complete(Unit)
        settle()
        assertEquals(listOf<Route>(route), navigator.closed)
        assertEquals(emptyList<AppDestination>(), navigator.opened)
    }

    @Test
    fun `a link that leads nowhere says so and is not asked about again`() {
        server.behind = Outcome.Err(AppError.NotFound(null))
        assertEquals(JoinCrewUiState(error = AppError.NotFound(null), isOver = true), model.state.value)
        assertFalse(link in links.kept)
    }

    @Test
    fun `without a connection the link waits, and can be tried again`() {
        server.behind = Outcome.Err(offline)
        assertEquals(JoinCrewUiState(error = offline), model.state.value)
        assertTrue(link in links.kept)
        server.behind = Outcome.Ok(previewCrew)
        send(JoinCrewEvent.TryAgain)
        assertEquals(JoinCrewUiState(previewCrew), model.state.value)
        server.refusal = offline
        send(JoinCrewEvent.Join)
        assertEquals(JoinCrewUiState(previewCrew, error = offline), model.state.value)
        assertTrue(link in links.kept)
    }

    @Test
    fun `a full crew says so in the server's words, and there is no joining it`() {
        server.refusal = AppError.FieldValidation("Check it.", mapOf("crew" to "This crew is full."))
        send(JoinCrewEvent.Join)
        val state = model.state.value
        assertEquals("This crew is full.", (state.error as AppError.FieldValidation).message)
        assertTrue(state.isOver)
        assertFalse(link in links.kept)
        send(JoinCrewEvent.Join)
        assertEquals(1, server.asked.size)
    }
}
