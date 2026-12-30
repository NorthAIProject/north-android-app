package com.fernandocorreia.khepri.core.health.read

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** The days from [first] to [last] in [zone]. One is 23 or 25 hours long when the clocks change. */
internal class Days(private val first: LocalDate, private val last: LocalDate, val zone: ZoneId) {
    val start: Instant = first.atStartOfDay(zone).toInstant()
    val end: Instant = last.plusDays(1).atStartOfDay(zone).toInstant()

    fun dayOf(at: Instant): LocalDate = at.atZone(zone).toLocalDate()

    suspend fun <T> each(read: suspend (day: LocalDate, from: Instant, to: Instant) -> T): List<T> =
        generateSequence(first) { it.plusDays(1) }
            .takeWhile { it <= last }
            .toList()
            .map { read(it, it.atStartOfDay(zone).toInstant(), it.plusDays(1).atStartOfDay(zone).toInstant()) }
}
