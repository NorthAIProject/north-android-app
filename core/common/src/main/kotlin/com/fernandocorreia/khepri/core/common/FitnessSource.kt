package com.fernandocorreia.khepri.core.common

import com.fernandocorreia.khepri.core.model.FitnessSnapshot
import com.fernandocorreia.khepri.core.model.FitnessWeek
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.week
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/** Reads movement from the phone's own health store. `:app` binds it. */
public interface FitnessSource {
    /** False when this build or this phone has none, and then Today shows nothing about it. */
    public val isAvailable: Boolean

    /**
     * Up to now on [today], the phone's day: steps and distance for the last 14 days, workouts for 30, VO2 max for 90.
     * What the person did not allow is empty, not an error.
     */
    public suspend fun read(today: LocalDate): Outcome<FitnessSnapshot>
}

/** [snapshot] as it was read on [today], in the [zone] the phone was in. */
public data class FitnessReading(val snapshot: FitnessSnapshot, val today: LocalDate, val zone: ZoneId) {
    public fun week(firstDay: DayOfWeek): FitnessWeek = snapshot.week(today, zone, firstDay)
}

/** Reads the [source] by the phone's day, not the account's: its days are the phone's midnights. */
public class FitnessReader @Inject constructor(private val source: FitnessSource, private val clock: Clock) {
    public val isAvailable: Boolean
        get() = source.isAvailable

    public suspend fun read(): Outcome<FitnessReading> {
        val zone = clock.zone
        val today = clock.instant().atZone(zone).toLocalDate()
        return when (val answer = source.read(today)) {
            is Outcome.Ok -> Outcome.Ok(FitnessReading(answer.value, today, zone))
            is Outcome.Err -> answer
        }
    }
}
