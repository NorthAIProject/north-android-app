package com.fernandocorreia.khepri.core.common

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.FitnessSnapshot
import com.fernandocorreia.khepri.core.model.Outcome
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class FitnessReaderTest {
    private val asked = mutableListOf<LocalDate>()
    private var answer: Outcome<FitnessSnapshot> = Outcome.Ok(FitnessSnapshot())
    private val source =
        object : FitnessSource {
            override val isAvailable = true

            override suspend fun read(today: LocalDate, span: FitnessSpan): Outcome<FitnessSnapshot> {
                asked += today
                return answer
            }
        }

    private fun reader(zone: String) =
        FitnessReader(source, Clock.fixed(Instant.parse("2026-12-30T23:30:00Z"), ZoneId.of(zone)))

    @Test
    fun `reads by the day of the clock's zone and says in which`() = runTest {
        val lisbon = reader("Europe/Lisbon").read(FitnessSpan.All) as Outcome.Ok
        assertEquals(ZoneId.of("Europe/Lisbon"), lisbon.value.zone)
        reader("Asia/Tokyo").read(FitnessSpan.Week)
        assertEquals(listOf(LocalDate.of(2026, 12, 30), LocalDate.of(2026, 12, 31)), asked)
    }

    @Test
    fun `a failure is passed on`() = runTest {
        answer = Outcome.Err(AppError.Storage)
        assertEquals(answer, reader("UTC").read(FitnessSpan.All))
    }
}
