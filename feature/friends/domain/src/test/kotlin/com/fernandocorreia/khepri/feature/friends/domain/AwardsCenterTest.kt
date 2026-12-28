package com.fernandocorreia.khepri.feature.friends.domain

import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.feature.friends.domain.model.MonthlyMedal
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** iOS `AwardsCenterTests`, and when the centre asks. */
@OptIn(ExperimentalCoroutinesApi::class)
class AwardsCenterTest {
    private val a = badge("a", earnedAt = "2026-10-01T09:00:00Z")
    private val b = badge("b", earnedAt = "2026-10-02T09:00:00Z")
    private val c = badge("c", earnedAt = "2026-10-03T09:00:00Z")
    private val offline = AppError.Network(interrupted = false)
    private val server = FakeAwards(unseen = listOf(a))
    private val session =
        object : SignedInState {
            override val account = MutableStateFlow<String?>("u1")
        }
    private val bus =
        object : DataChangeBus {
            override val changes = MutableSharedFlow<DataScope>(extraBufferCapacity = 8)

            override fun changed(scope: DataScope) {
                changes.tryEmit(scope)
            }
        }

    private fun TestScope.center() = AwardsCenter(server, bus, { session }, backgroundScope)

    private fun TestScope.refresh(center: AwardsCenter) {
        center.refresh()
        runCurrent()
    }

    /** Every page has been in front, and then Done. */
    private fun TestScope.celebrate(center: AwardsCenter) {
        center.pending.value.forEach { center.didShow(it.id) }
        center.dismiss()
        runCurrent()
    }

    private val AwardsCenter.ids
        get() = pending.value.map { it.id }

    @Test
    fun `what is unseen waits once, in the order it was earned`() = runTest {
        server.unseen = listOf(a, b)
        val center = center()
        refresh(center)
        refresh(center)
        assertEquals(listOf("a", "b"), center.ids)
    }

    @Test
    fun `a monthly medal is celebrated and told like a badge`() = runTest {
        server.unseen = listOf(a, b.copy(id = "monthly-2026-09", monthly = MonthlyMedal("2026-09", 12)))
        val center = center()
        refresh(center)
        assertEquals(12, center.pending.value.last().monthly?.target)
        celebrate(center)
        assertEquals(listOf("a", "monthly-2026-09"), server.marked)
        assertEquals(emptyList<String>(), center.ids)
    }

    @Test
    fun `one that joined and was never on screen waits for the next time`() = runTest {
        val center = center()
        refresh(center)
        center.didShow("a")
        server.unseen = listOf(a, b)
        refresh(center)
        assertEquals(listOf("a", "b"), center.ids)
        center.dismiss()
        runCurrent()
        assertEquals(listOf("a"), server.marked)
        assertEquals(listOf("b"), center.ids)
    }

    @Test
    fun `one the server was not told of is told later, and not celebrated twice`() = runTest {
        server.unseen = listOf(a, b)
        server.markRefusals["b"] = offline
        val center = center()
        refresh(center)
        celebrate(center)
        assertEquals(listOf("a"), server.marked)
        refresh(center)
        assertEquals(emptyList<String>(), center.ids)
        server.markRefusals.clear()
        refresh(center)
        assertEquals(emptyList<String>(), center.ids)
        assertEquals(listOf("a", "b"), server.marked)
    }

    @Test
    fun `one the server says was not earned is not told again`() = runTest {
        server.markRefusals["a"] = AppError.NotFound(null)
        val center = center()
        refresh(center)
        celebrate(center)
        refresh(center)
        assertEquals(1, server.marksStarted)
    }

    @Test
    fun `an answer from before Done cannot bring a badge back, nor hold up telling the server`() = runTest {
        val center = center()
        refresh(center)
        val gate = CompletableDeferred<Unit>()
        server.unseenGate = gate
        refresh(center)
        celebrate(center)
        assertEquals(listOf("a"), server.marked)
        gate.complete(Unit)
        runCurrent()
        assertEquals(emptyList<String>(), center.ids)
    }

    @Test
    fun `a failed read keeps what was waiting`() = runTest {
        val center = center()
        refresh(center)
        server.unseenRefusal = offline
        refresh(center)
        assertEquals(listOf("a"), center.ids)
    }

    @Test
    fun `signing out forgets what was waiting, and an answer still on its way`() = runTest {
        val center = center()
        refresh(center)
        val gate = CompletableDeferred<Unit>()
        server.unseenGate = gate
        refresh(center)
        center.afterLogout(SignOutReason.Explicit)
        assertEquals(emptyList<String>(), center.ids)
        gate.complete(Unit)
        runCurrent()
        assertEquals(emptyList<String>(), center.ids)
    }

    @Test
    fun `the last account's badges are not told under the next one`() = runTest {
        server.unseen = listOf(a, b, c)
        val center = center()
        refresh(center)
        val gate = CompletableDeferred<Unit>()
        server.markGate = gate
        celebrate(center)
        assertEquals(1, server.marksStarted)
        center.afterLogout(SignOutReason.Unauthorized)
        gate.complete(Unit)
        runCurrent()
        server.unseen = emptyList()
        refresh(center)
        assertEquals(1, server.marksStarted)
    }

    @Test
    fun `the next account can earn the same badge`() = runTest {
        val center = center()
        refresh(center)
        celebrate(center)
        center.afterLogout(SignOutReason.Explicit)
        server.unseen = listOf(a)
        refresh(center)
        assertEquals(listOf("a"), center.ids)
    }

    @Test
    fun `it asks at sign-in and after any write, and not while nobody is signed in`() = runTest {
        session.account.value = null
        val center = center()
        backgroundScope.launch { center.watch() }
        runCurrent()
        bus.changed(DataScope.Training)
        refresh(center)
        assertEquals(0, server.reads)
        session.account.value = "u1"
        runCurrent()
        assertEquals(1, server.reads)
        DataScope.entries.forEach {
            bus.changed(it)
            runCurrent()
        }
        assertEquals(1 + DataScope.entries.size, server.reads)
    }

    @Test
    fun `changes during a read are followed by one more`() = runTest {
        val center = center()
        val gate = CompletableDeferred<Unit>()
        server.unseenGate = gate
        refresh(center)
        repeat(5) { refresh(center) }
        assertEquals(1, server.reads)
        gate.complete(Unit)
        runCurrent()
        assertEquals(2, server.reads)
    }

    @Test
    fun `a read cut off by signing out does not stop the next account's`() = runTest {
        val center = center()
        server.unseenGate = CompletableDeferred()
        refresh(center)
        refresh(center)
        backgroundScope.coroutineContext.job.cancelChildren()
        runCurrent()
        center.afterLogout(SignOutReason.Explicit)
        server.unseenGate = null
        refresh(center)
        assertEquals(listOf("a"), center.ids)
    }
}
