package com.fernandocorreia.khepri.core.health.read

import com.fernandocorreia.khepri.core.common.HealthAvailability
import com.fernandocorreia.khepri.core.health.HealthKind
import java.time.Duration
import java.time.Instant

/** What some app wrote: [amount] of [total], spread evenly from [start] to [end]. */
internal data class Written(
    val total: HealthTotal,
    val amount: Double,
    val start: Instant,
    val end: Instant,
    val app: String = "watch",
)

/** Health Connect on a phone that holds what the test puts in it. Fails a call for a kind that is not allowed. */
internal class FakeHealthRecords(
    var allowed: Set<HealthKind> = HealthKind.entries.toSet(),
    val written: MutableList<Written> = mutableListOf(),
    val readings: MutableMap<HealthSeries, List<HealthReading>> = mutableMapOf(),
    var bloodPressure: List<PressureReading> = emptyList(),
    var meditations: List<Stretch> = emptyList(),
    var nights: List<SleepRecord> = emptyList(),
    var workouts: List<ExerciseRecord> = emptyList(),
) : HealthRecords {
    override var availability = HealthAvailability.Available
    var phoneHas: Set<HealthKind> = HealthKind.entries.toSet()

    /** Runs as each call begins: a test holds one, or takes the app away in the middle. */
    var onCall: suspend () -> Unit = {}
    var fails: Exception? = null

    /** Runs as it is asked what is allowed. */
    var onGranted: suspend () -> Unit = {}

    /** The ranges totals were asked for, over all apps. */
    val asked = mutableListOf<Pair<Instant, Instant>>()
    var calls = 0

    override fun supported() = phoneHas

    override suspend fun granted(): Set<HealthKind> {
        onGranted()
        return allowed intersect phoneHas
    }

    override suspend fun totals(
        totals: Set<HealthTotal>,
        from: Instant,
        to: Instant,
        app: String?,
    ): Map<HealthTotal, Double> {
        check(totals.isNotEmpty() && from < to) { "Health Connect refuses an empty question" }
        call(totals.map { it.kind })
        if (app == null) asked += from to to
        return written
            .filter { it.total in totals && (app == null || it.app == app) && it.start < to && it.end > from }
            .groupBy { it.total }
            .mapValues { (_, all) -> all.sumOf { it.amount * it.share(from, to) } }
    }

    private fun Written.share(from: Instant, to: Instant): Double =
        Duration.between(maxOf(start, from), minOf(end, to)).seconds.toDouble() / Duration.between(start, end).seconds

    override suspend fun series(series: HealthSeries, from: Instant, to: Instant): List<HealthReading> {
        call(listOf(series.kind))
        return readings[series].orEmpty().filter { it.at >= from && it.at < to }
    }

    override suspend fun pressures(from: Instant, to: Instant): List<PressureReading> {
        call(listOf(HealthKind.BloodPressure))
        return bloodPressure.filter { it.at >= from && it.at < to }
    }

    override suspend fun mindful(from: Instant, to: Instant): List<Stretch> {
        call(listOf(HealthKind.Mindfulness))
        return meditations.filter { it.start < to && it.end > from }
    }

    override suspend fun sleep(from: Instant, to: Instant): List<SleepRecord> {
        call(listOf(HealthKind.Sleep))
        return nights.filter { it.start < to && it.end > from }
    }

    override suspend fun exercises(from: Instant, to: Instant): List<ExerciseRecord> {
        call(listOf(HealthKind.Exercise))
        return workouts.filter { it.start < to && it.end > from }
    }

    private suspend fun call(kinds: List<HealthKind>) {
        calls++
        onCall()
        fails?.let { throw HealthReadException(it) }
        if (!allowed.containsAll(kinds)) throw HealthReadException(SecurityException("$kinds"))
    }
}
