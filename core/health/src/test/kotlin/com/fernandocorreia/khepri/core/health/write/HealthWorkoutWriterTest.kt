package com.fernandocorreia.khepri.core.health.write

import com.fernandocorreia.khepri.core.health.read.HealthReadException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HealthWorkoutWriterTest {
    private val start = Instant.parse("2026-12-30T18:00:00.250Z")
    private val end = start.plus(Duration.ofMinutes(45))
    private val lisbon = ZoneId.of("Europe/Lisbon")
    private val records = FakeWorkoutRecords()
    private val writer = HealthWorkoutWriter(records, Clock.fixed(end, lisbon))

    @Test
    fun `a workout is written from its start to its end, known by its start`() = runTest {
        writer.save(start, end)
        assertEquals(listOf(Saved("workout-1798653600250", start, end, lisbon)), records.saved)
    }

    @Test
    fun `nothing is written when it is not allowed, or has no length`() = runTest {
        writer.save(start, start)
        writer.save(end, start)
        records.isAllowed = false
        writer.save(start, end)
        assertTrue(records.saved.isEmpty())
    }

    @Test
    fun `a refusal is let go, and no answer keeps nobody waiting`() = runTest {
        records.onWrite = { throw HealthReadException(SecurityException()) }
        writer.save(start, end)
        records.onWrite = { awaitCancellation() }
        writer.save(start, end)
        assertEquals(10_000, currentTime)
    }
}

private data class Saved(val id: String, val start: Instant, val end: Instant, val zone: ZoneId)

private class FakeWorkoutRecords : WorkoutRecords {
    var isAllowed = true
    var onWrite: suspend () -> Unit = {}
    val saved = mutableListOf<Saved>()

    override suspend fun mayWrite() = isAllowed

    override suspend fun write(id: String, start: Instant, end: Instant, zone: ZoneId) {
        onWrite()
        saved += Saved(id, start, end, zone)
    }
}
