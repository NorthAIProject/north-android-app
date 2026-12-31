package com.fernandocorreia.khepri.core.navigation

import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class QueuedNavigatorTest {
    private val links = FakePendingLinks()

    private fun TestScope.navigator() = QueuedNavigator(links, backgroundScope)

    @Test
    fun `commands queue in order and are taken once`() = runTest {
        val navigator = navigator()
        navigator.open(AppDestination.Goal("g"))
        navigator.push(Route.Section("care"))
        navigator.pop()
        runCurrent()
        assertEquals(
            listOf(NavCommand.Open(AppDestination.Goal("g")), NavCommand.Push(Route.Section("care")), NavCommand.Pop),
            navigator.takeAll(),
        )
        assertTrue(navigator.takeAll().isEmpty())
    }

    @Test
    fun `the same crew link twice is two commands`() = runTest {
        val navigator = navigator()
        val link = "/app/crews/66666666-6666-6666-6666-666666666666"
        assertTrue(navigator.open(link))
        assertTrue(navigator.open(link))
        runCurrent()
        assertEquals(2, navigator.takeAll().size)
    }

    @Test
    fun `an unknown link is refused and queues nothing`() = runTest {
        val navigator = navigator()
        assertFalse(navigator.open("https://example.com/app/today"))
        runCurrent()
        assertTrue(navigator.pending.value.isEmpty())
    }

    @Test
    fun `invite and crew join codes are kept on disk before their command is queued`() = runTest {
        val navigator = navigator()
        navigator.open(AppDestination.Invite("abc123xyz9"))
        navigator.open(AppDestination.CrewJoin("q8w3n5k2ht"))
        navigator.open(AppDestination.Goal("g"))
        runCurrent()
        assertEquals(listOf(AppDestination.Invite("abc123xyz9"), AppDestination.CrewJoin("q8w3n5k2ht")), links.kept)
        assertEquals(3, navigator.takeAll().size)
    }

    @Test
    fun `asking again finds the link tapped just before it, still on its way to the disk`() = runTest {
        links.kept += AppDestination.CrewJoin("older")
        links.gate = CompletableDeferred()
        val navigator = navigator()
        val tapped = AppDestination.CrewJoin("newer")
        navigator.open(tapped)
        navigator.askAgain()
        runCurrent()
        links.gate?.complete(Unit)
        runCurrent()
        assertEquals(listOf(NavCommand.Open(tapped), NavCommand.AskAgain(tapped)), navigator.takeAll())
    }

    @Test
    fun `with no crew's link on disk, asking again queues nothing`() = runTest {
        links.kept += AppDestination.Invite("abc123xyz9")
        val navigator = navigator()
        navigator.askAgain()
        runCurrent()
        assertTrue(navigator.takeAll().isEmpty())
    }

    @Test
    fun `a disk failure still queues the command`() = runTest {
        links.failure = IOException("disk")
        val navigator = navigator()
        navigator.open(AppDestination.Invite("abc123xyz9"))
        runCurrent()
        assertEquals(listOf(NavCommand.Open(AppDestination.Invite("abc123xyz9"))), navigator.takeAll())
    }

    @Test
    fun `drop also discards commands still on their way, and later ones queue`() = runTest {
        links.gate = CompletableDeferred()
        val navigator = navigator()
        navigator.open(AppDestination.Invite("abc123xyz9"))
        navigator.pop()
        runCurrent()
        navigator.drop()
        links.gate?.complete(Unit)
        runCurrent()
        assertEquals(emptyList<NavCommand>(), navigator.takeAll())
        navigator.popToRoot()
        runCurrent()
        assertEquals(listOf(NavCommand.PopToRoot), navigator.takeAll())
    }
}
