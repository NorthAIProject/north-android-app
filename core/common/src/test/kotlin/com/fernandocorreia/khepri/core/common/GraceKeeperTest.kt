package com.fernandocorreia.khepri.core.common

import java.io.IOException
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/** Ported by name from iOS `BackgroundActivityTests`: each long request holds a grace and lets it go exactly once. */
class GraceKeeperTest {
    private val begun = mutableListOf<String>()
    private var grants = true
    private val now = Instant.parse("2026-12-13T10:00:00Z")
    private val keeper =
        GraceKeeper(
            starter = { name ->
                begun += name
                grants
            },
            clock = java.time.Clock.fixed(now, ZoneOffset.UTC),
        )

    @Test
    fun `a finished request ends its grace once`() = runTest {
        assertEquals(42, keeper.run("reply") { 42 })
        assertEquals(listOf("reply"), begun)
        assertEquals(0, keeper.holders.value)
        assertFalse(keeper.heldSince(now))
    }

    @Test
    fun `a failed request ends its grace once`() = runTest {
        assertThrows<IOException> { keeper.run("decide") { throw IOException("connection lost") } }
        assertEquals(0, keeper.holders.value)
    }

    @Test
    fun `a cancelled request ends its grace once`() = runTest {
        val started = CompletableDeferred<Unit>()
        val work =
            async(start = CoroutineStart.UNDISPATCHED) {
                keeper.run("upload") {
                    started.complete(Unit)
                    awaitCancellation()
                }
            }
        started.await()
        assertEquals(1, keeper.holders.value)
        assertTrue(keeper.heldSince(now))
        work.cancel()
        work.join()
        assertEquals(0, keeper.holders.value)
    }

    /** The service ran out of time first: the grace ends then, and not a second time when the request does. */
    @Test
    fun `expiry ends the grace and the request does not end it again`() = runTest {
        val expire = CompletableDeferred<Unit>()
        val work =
            async(start = CoroutineStart.UNDISPATCHED) {
                keeper.run("plan") {
                    expire.await()
                    "done"
                }
            }
        keeper.expired()
        assertFalse(keeper.heldSince(now), "nothing keeps the process now")
        expire.complete(Unit)
        assertEquals("done", work.await())
        assertEquals(0, keeper.holders.value, "let go exactly once")
    }

    /** Below API 34, or when Android refuses the start, there is nothing to end. */
    @Test
    fun `no grace granted means nothing to end`() = runTest {
        grants = false
        assertEquals(1, keeper.run("reply") { 1 })
        assertEquals(0, keeper.holders.value)
        assertFalse(keeper.heldSince(now))
    }

    @Test
    fun `a refused start leaves an earlier grace held`() = runTest {
        val release = CompletableDeferred<Unit>()
        val first = async(start = CoroutineStart.UNDISPATCHED) { keeper.run("reply") { release.await() } }
        grants = false
        keeper.run("upload") { assertTrue(keeper.heldSince(now), "the reply's grace still holds") }
        release.complete(Unit)
        first.await()
    }

    @Test
    fun `a grace held through an absence says so`() = runTest {
        val release = CompletableDeferred<Unit>()
        val work = async(start = CoroutineStart.UNDISPATCHED) { keeper.run("reply") { release.await() } }
        assertTrue(keeper.heldSince(now.plusSeconds(30)), "held from before the absence began")
        assertFalse(keeper.heldSince(now.minusSeconds(1)), "not held before it began")
        release.complete(Unit)
        work.await()
    }
}
