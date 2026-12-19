package com.fernandocorreia.khepri.feature.settings.ui.edit

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class EditableCardTest {
    private val page = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val writes = immediateAccountWrites()
    private val offline = AppError.Network(interrupted = false)

    @AfterEach fun stop() = page.cancel()

    private fun waitFor(done: () -> Boolean) = runBlocking { withTimeout(TIMEOUT_MS) { while (!done()) delay(1) } }

    @Test
    fun `changes queued behind a save are still sent after the page goes away`() {
        val gate = CompletableDeferred<Unit>()
        val sent = mutableListOf<Set<String>>()
        val send: suspend (Set<String>) -> Outcome<Set<String>> = {
            sent += it
            gate.await()
            Outcome.Ok(it)
        }
        val card = EditableCard(page, { Outcome.Ok(emptySet<String>()) })
        card.load()
        card.change(writes, send) { it + "vegetarian" }
        card.change(writes, send) { it + "halal" }
        page.cancel()
        gate.complete(Unit)
        waitFor { sent.size == 2 }
        assertEquals(listOf(setOf("vegetarian"), setOf("vegetarian", "halal")), sent)
    }

    @Test
    fun `a refused change puts back the server's copy, and what was queued behind it sends nothing`() {
        val gate = CompletableDeferred<Unit>()
        val sent = mutableListOf<Set<String>>()
        val card = EditableCard(page, { Outcome.Ok(emptySet<String>()) })
        card.load()
        val refuse: suspend (Set<String>) -> Outcome<Set<String>> = {
            sent += it
            gate.await()
            Outcome.Err(offline)
        }
        card.change(writes, refuse) { it + "vegetarian" }
        card.change(writes, refuse) { it + "halal" }
        gate.complete(Unit)
        waitFor { !card.state.value.saving && card.state.value.error != null }
        assertEquals(listOf(setOf("vegetarian")), sent)
        assertEquals(emptySet<String>(), card.state.value.value)
        assertEquals(offline, card.state.value.error)
    }

    @Test
    fun `a load that started before a change never puts back what the change replaced`() {
        var server = emptySet<String>()
        var slow: CompletableDeferred<Unit>? = null
        val card =
            EditableCard(
                page,
                {
                    val copy = server
                    slow?.await()
                    Outcome.Ok(copy)
                },
            )
        card.load()
        slow = CompletableDeferred()
        card.load()
        card.change(
            writes,
            {
                server = it
                Outcome.Ok(it)
            },
        ) {
            it + "vegetarian"
        }
        slow?.complete(Unit)
        assertEquals(setOf("vegetarian"), card.state.value.value)
    }

    @Test
    fun `Try Again shows the spinner, and a second tap does not start another load`() {
        var calls = 0
        var failing = true
        val gate = CompletableDeferred<Unit>()
        val card =
            EditableCard(
                page,
                {
                    calls++
                    if (failing) Outcome.Err(offline) else gate.await().let { Outcome.Ok("Ana") }
                },
            )
        card.load()
        assertEquals(offline, card.state.value.error)
        failing = false
        card.load()
        assertNull(card.state.value.error)
        assertNull(card.state.value.value)
        card.load()
        assertEquals(2, calls)
        gate.complete(Unit)
        assertEquals("Ana", card.state.value.value)
    }

    @Test
    fun `text typed while a save runs stays on screen, still to save`() {
        val gate = CompletableDeferred<Unit>()
        val card = EditableCard(page, { Outcome.Ok("Ana") })
        card.load()
        card.edit { "Ana M" }
        var stored: Pair<String, String>? = null
        card.save({
            gate.await()
            Outcome.Ok(it)
        }) { sent, kept ->
            stored = sent to kept
        }
        card.edit { "Ana Moreira" }
        gate.complete(Unit)
        assertEquals("Ana M" to "Ana M", stored)
        assertEquals("Ana Moreira", card.state.value.value)
        assertEquals("Ana M", card.state.value.saved)
        assertTrue(card.state.value.hasChanges)
    }

    private companion object {
        const val TIMEOUT_MS = 2_000L
    }
}
