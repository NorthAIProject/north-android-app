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
    fun `a reload after a change elsewhere replaces a load still running, and says so when it fails`() {
        val before = CompletableDeferred<Unit>()
        var calls = 0
        val answers: List<suspend () -> Outcome<String>> =
            listOf(
                { Outcome.Ok("Ana") },
                { before.await().let { Outcome.Ok("old") } },
                { Outcome.Ok("new") },
                { Outcome.Err(offline) },
            )
        val card = EditableCard(page, { answers[calls++].invoke() })
        card.load()
        card.load()
        card.load(announce = true)
        before.complete(Unit)
        assertEquals("new", card.state.value.value)
        card.load(announce = true)
        assertEquals("new", card.state.value.value)
        assertEquals(offline, card.state.value.error)
    }

    @Test
    fun `text typed while a save runs stays on screen, still to save`() {
        val gate = CompletableDeferred<Unit>()
        val card = EditableCard(page, { Outcome.Ok("Ana") })
        card.load()
        card.edit { "Ana M" }
        var stored: String? = null
        card.save({
            gate.await()
            Outcome.Ok(it)
        }) { sent ->
            stored = sent
        }
        card.edit { "Ana Moreira" }
        gate.complete(Unit)
        assertEquals("Ana M", stored)
        assertEquals("Ana Moreira", card.state.value.value)
        assertEquals("Ana M", card.state.value.saved)
        assertTrue(card.state.value.hasChanges)
    }

    @Test
    fun `a reload leaves an unsaved edit on screen and refreshes only the server's copy under it`() {
        var server = "Ana"
        val card = EditableCard(page, { Outcome.Ok(server) })
        card.load()
        card.edit { "Ana M" }
        server = "Ana Moreira"
        card.load()
        assertEquals("Ana M", card.state.value.value)
        assertEquals("Ana Moreira", card.state.value.saved)
    }

    @Test
    fun `no load starts while a queued change is sending`() {
        val gate = CompletableDeferred<Unit>()
        var loads = 0
        val card =
            EditableCard(
                page,
                {
                    loads++
                    Outcome.Ok(emptySet<String>())
                },
            )
        card.load()
        card.change(
            writes,
            {
                gate.await()
                Outcome.Ok(it)
            },
        ) {
            it + "vegetarian"
        }
        card.load()
        gate.complete(Unit)
        waitFor { !card.state.value.saving }
        assertEquals(1, loads)
        assertEquals(setOf("vegetarian"), card.state.value.value)
    }

    @Test
    fun `a reload overtaken by a save runs again once the save ends`() {
        var server = "Ana"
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
        val first = CompletableDeferred<Unit>()
        slow = first
        card.load(announce = true)
        val saving = CompletableDeferred<Unit>()
        card.save({ saving.await().let { Outcome.Ok("saved") } })
        server = "changed elsewhere"
        slow = null
        first.complete(Unit)
        assertEquals("Ana", card.state.value.value)
        saving.complete(Unit)
        assertEquals("changed elsewhere", card.state.value.value)
    }

    @Test
    fun `a reload overtaken by a save that already ended loads again at once`() {
        var server = "Ana"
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
        val first = CompletableDeferred<Unit>()
        slow = first
        card.load(announce = true)
        card.save({ Outcome.Ok("saved") })
        server = "changed elsewhere"
        slow = null
        first.complete(Unit)
        assertEquals("changed elsewhere", card.state.value.value)
    }

    @Test
    fun `a reload held back by a save is waited for until it has loaded`() {
        val card = EditableCard(page, { Outcome.Ok("Ana") })
        card.load()
        val saving = CompletableDeferred<Unit>()
        card.save({ saving.await().let { Outcome.Ok("saved") } })
        assertNull(card.load())
        val held = card.load(announce = true)
        assertTrue(held?.isActive == true)
        saving.complete(Unit)
        assertTrue(held?.isCompleted == true)
        assertEquals("Ana", card.state.value.value)
    }

    @Test
    fun `a save starting again drops the last reason, so the same refusal shows again`() {
        val card = EditableCard(page, { Outcome.Ok("Ana") })
        card.load()
        card.edit { "Ana M" }
        val gate = CompletableDeferred<Unit>()
        card.save({ Outcome.Err(offline) })
        assertEquals(offline, card.state.value.error)
        card.save({
            gate.await()
            Outcome.Err(offline)
        })
        assertNull(card.state.value.error)
        gate.complete(Unit)
        assertEquals(offline, card.state.value.error)
    }

    private companion object {
        const val TIMEOUT_MS = 2_000L
    }
}
