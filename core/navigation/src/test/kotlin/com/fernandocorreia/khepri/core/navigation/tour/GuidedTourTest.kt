@file:OptIn(ExperimentalCoroutinesApi::class)

package com.fernandocorreia.khepri.core.navigation.tour

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GuidedTourTest {
    private class FakeFlags : TourFlagStore {
        var flag = false
        var readGate: CompletableDeferred<Unit>? = null
        var writeGate: CompletableDeferred<Unit>? = null

        override suspend fun finished(): Boolean {
            readGate?.await()
            return flag
        }

        override suspend fun setFinished(value: Boolean) {
            writeGate?.await()
            flag = value
        }
    }

    private val flags = FakeFlags()

    private fun TestScope.tour() = GuidedTour(flags, backgroundScope)

    @Test
    fun `it is finished only once the stored flag says so, or its last step is done, and not while it is replayed`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            flags.readGate = gate
            flags.flag = true
            val done = tour()
            runCurrent()
            assertFalse(done.finished.value)
            gate.complete(Unit)
            runCurrent()
            assertTrue(done.finished.value)
            done.restart()
            runCurrent()
            assertFalse(done.finished.value)
            done.skip()
            runCurrent()
            assertTrue(done.finished.value)

            flags.flag = false
            val fresh = tour()
            runCurrent()
            assertFalse(fresh.finished.value)
        }

    @Test
    fun `runs three steps then stays finished`() = runTest {
        val tour = tour()
        tour.startIfNeeded()
        runCurrent()
        assertEquals(TourStep.Today, tour.current.value)
        assertEquals(1 to 3, tour.progress)

        tour.advance(TourStep.Today)
        runCurrent()
        assertEquals(TourStep.Coach, tour.current.value)
        assertEquals(2 to 3, tour.progress)
        tour.advance(TourStep.Coach)
        tour.advance(TourStep.Training)
        runCurrent()
        assertNull(tour.current.value)
        assertNull(tour.progress)
        assertTrue(flags.flag)

        val nextLaunch = tour()
        nextLaunch.startIfNeeded()
        runCurrent()
        assertNull(nextLaunch.current.value)
    }

    @Test
    fun `skipping ends it and restart brings it back`() = runTest {
        val tour = tour()
        tour.startIfNeeded()
        runCurrent()
        tour.skip()
        runCurrent()
        assertNull(tour.current.value)
        assertTrue(flags.flag)

        tour.restart()
        runCurrent()
        assertEquals(TourStep.Today, tour.current.value)
        assertFalse(flags.flag)
    }

    @Test
    fun `sign-out takes the step away without finishing, so the next account starts at step 1`() = runTest {
        val tour = tour()
        tour.startIfNeeded()
        runCurrent()
        tour.advance(TourStep.Today)
        runCurrent()
        assertEquals(TourStep.Coach, tour.current.value)

        tour.dismiss()
        assertNull(tour.current.value)
        assertFalse(flags.flag)
        tour.startIfNeeded()
        runCurrent()
        assertEquals(TourStep.Today, tour.current.value)
    }

    @Test
    fun `start waits for the stored flag`() = runTest {
        flags.readGate = CompletableDeferred()
        val tour = tour()
        tour.startIfNeeded()
        runCurrent()
        assertNull(tour.current.value)
        flags.readGate?.complete(Unit)
        runCurrent()
        assertEquals(TourStep.Today, tour.current.value)
    }

    @Test
    fun `a second Next on the same step does not skip one`() = runTest {
        val tour = tour()
        tour.startIfNeeded()
        runCurrent()
        tour.advance(TourStep.Today)
        tour.advance(TourStep.Today)
        runCurrent()
        assertEquals(TourStep.Coach, tour.current.value)
    }

    @Test
    fun `the last step stays until the flag is written`() = runTest {
        val tour = tour()
        tour.startIfNeeded()
        runCurrent()
        tour.advance(TourStep.Today)
        tour.advance(TourStep.Coach)
        runCurrent()
        flags.writeGate = CompletableDeferred()
        tour.advance(TourStep.Training)
        runCurrent()
        assertEquals(TourStep.Training, tour.current.value)
        flags.writeGate?.complete(Unit)
        runCurrent()
        assertNull(tour.current.value)
    }

    @Test
    fun `starting twice while running changes nothing`() = runTest {
        val tour = tour()
        tour.startIfNeeded()
        runCurrent()
        tour.advance(TourStep.Today)
        tour.startIfNeeded()
        runCurrent()
        assertEquals(TourStep.Coach, tour.current.value)
    }
}
