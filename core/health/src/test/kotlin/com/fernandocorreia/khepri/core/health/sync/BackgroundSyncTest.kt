package com.fernandocorreia.khepri.core.health.sync

import com.fernandocorreia.khepri.core.common.HealthSyncEnd
import com.fernandocorreia.khepri.core.common.HealthSyncReport
import com.fernandocorreia.khepri.core.health.HealthKind
import com.fernandocorreia.khepri.core.model.Outcome
import java.time.Duration
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The sync nobody has the app open for. */
internal class BackgroundSyncTest : SyncHarness() {
    /** On, synced once with the app in front, and the app since put away. */
    private suspend fun Phone.away() {
        changes.canRead = true
        changes.allowed = true
        walk()
        on()
        assertEquals(Outcome.Ok(HealthSyncEnd.Done), sync.sync())
        api.sent.clear()
        bus.emitted.clear()
        records.calls = 0
        inFront = false
        now = noon.plus(Duration.ofHours(3))
    }

    @Test
    fun `something new is sent without the app in front, and no screen is told`() = test { phone ->
        phone.away()
        phone.background.run()
        assertEquals(1, api.sent.size)
        assertEquals(now, phone.link().lastSync?.at)
        assertTrue(bus.emitted.isEmpty())
        assertTrue(work.isKept)
    }

    @Test
    fun `nothing new ends after one question and counts as a sync`() = test { phone ->
        phone.away()
        changes.isNew = false
        phone.background.run()
        assertEquals(listOf("mark 1"), changes.askedFrom)
        assertEquals(0, records.calls)
        assertTrue(api.sent.isEmpty())
        assertEquals(HealthSyncReport(now, readings = 1, workouts = 0), phone.link().lastSync)
    }

    @Test
    fun `the next question goes from the last sync that sent`() = test { phone ->
        phone.away()
        api.failure = 500
        phone.background.run()
        api.failure = null
        phone.background.run()
        changes.isNew = false
        phone.background.run()
        assertEquals(listOf("mark 1", "mark 1", "mark 3"), changes.askedFrom)
    }

    @Test
    fun `a kind allowed since is read though nothing changed, and so is a phone that gave no mark`() = test { phone ->
        records.allowed = setOf(HealthKind.Steps)
        phone.away()
        changes.isNew = false
        records.allowed += HealthKind.Hydration
        phone.background.run()
        assertEquals(1, api.sent.size)

        changes.fails = true
        inFront = true
        phone.sync.sync()
        inFront = false
        api.sent.clear()
        phone.background.run()
        assertEquals(1, api.sent.size)
    }

    @Test
    fun `a question Health Connect refuses is a yes`() = test { phone ->
        phone.away()
        changes.isNew = false
        changes.refuses = true
        phone.background.run()
        assertEquals(1, api.sent.size)
        assertEquals(now, phone.link().lastSync?.at)
    }

    @Test
    fun `with every kind taken away the work goes too, and one allowed again brings it back`() = test { phone ->
        phone.away()
        val before = records.allowed
        records.allowed = emptySet()
        phone.background.run()
        assertFalse(work.isKept)
        assertTrue(api.sent.isEmpty())

        records.allowed = before
        inFront = true
        phone.sync.sync()
        assertTrue(work.isKept)
    }

    @Test
    fun `a worker that comes during a delete that fails stays on the schedule`() = test { phone ->
        phone.away()
        api.onForget = { phone.background.run() }
        api.failure = 500
        assertTrue(phone.sync.stopAndDelete() is Outcome.Err)
        assertTrue(phone.link().enabled)
        assertTrue(work.isKept)
        assertTrue(api.sent.isEmpty())
    }

    @Test
    fun `signed out while the worker reads, nothing is sent or kept`() = test { phone ->
        phone.away()
        records.onCall = {
            signedIn.account.value = null
            awaitCancellation()
        }
        val run = launch { phone.background.run() }
        runCurrent()
        phone.scope.coroutineContext.cancelChildren()
        run.join()
        assertTrue(api.sent.isEmpty())
        signedIn.account.value = "ana"
        assertEquals(noon, phone.link().lastSync?.at)
    }

    @Test
    fun `without the permission, or on a phone that cannot, nothing is read and the last sync stays`() = test { phone ->
        phone.away()
        changes.allowed = false
        phone.background.run()
        assertFalse(work.isKept, "it could never do anything")

        changes.allowed = true
        changes.canRead = false
        phone.background.run()
        assertEquals(0, records.calls)
        assertTrue(api.sent.isEmpty())
        assertEquals(noon, phone.link().lastSync?.at)
    }

    @Test
    fun `the permission taken away during the read sends nothing`() = test { phone ->
        phone.away()
        records.onCall = { changes.allowed = false }
        phone.background.run()
        assertTrue(api.sent.isEmpty())
        assertEquals(noon, phone.link().lastSync?.at)
    }

    @Test
    fun `a sync begun in front goes on when the person leaves, if the background is allowed`() = test { phone ->
        phone.away()
        inFront = true
        records.onCall = { inFront = false }
        assertEquals(Outcome.Ok(HealthSyncEnd.Done), phone.sync.sync())
        assertEquals(1, api.sent.size)
    }

    @Test
    fun `coming to an account in the background reads nothing by itself, and does not cost the worker its turn`() =
        test { phone ->
            phone.away()
            phone.sync.refresh()
            phone.background.run()
            assertEquals(1, api.sent.size)

            api.sent.clear()
            phone.sync.refresh()
            testScheduler.advanceUntilIdle()
            assertTrue(api.sent.isEmpty())
        }

    @Test
    fun `a process the system started waits for its account, but not for ever`() = test { phone ->
        phone.away()
        signedIn.account.value = null
        val run = launch { phone.background.run() }
        runCurrent()
        assertTrue(run.isActive)
        signedIn.account.value = "ana"
        run.join()
        assertEquals(1, api.sent.size)

        assertTrue(work.isKept)
        signedIn.account.value = null
        phone.background.run()
        assertEquals(1, api.sent.size)
        assertTrue(work.isKept, "a session that cannot be read yet looks the same as nobody signed in")
    }

    @Test
    fun `the work is there only while the sync is on and the background is allowed`() = test { phone ->
        phone.on()
        phone.sync.sync()
        assertFalse(work.isKept)
        changes.canRead = true
        changes.allowed = true
        phone.sync.sync()
        assertTrue(work.isKept)
        phone.sync.stop()
        assertFalse(work.isKept)

        phone.on()
        phone.sync.sync()
        assertTrue(work.isKept)
        phone.sync.stopAndDelete()
        assertFalse(work.isKept)
    }

    @Test
    fun `a worker that finds the sync off cancels itself`() = test { phone ->
        phone.away()
        phone.store.update("ana") { it.copy(enabled = false) }
        assertTrue(work.isKept)
        phone.background.run()
        assertFalse(work.isKept)
        assertTrue(api.sent.isEmpty())
    }

    @Test
    fun `stopped while the worker reads, nothing is sent`() = test { phone ->
        phone.away()
        records.onCall = { awaitCancellation() }
        val run = launch { phone.background.run() }
        runCurrent()
        assertEquals(Outcome.Ok(Unit), phone.sync.stop())
        run.join()
        assertTrue(api.sent.isEmpty())
        assertFalse(phone.link().enabled)
        assertFalse(work.isKept)
    }
}
