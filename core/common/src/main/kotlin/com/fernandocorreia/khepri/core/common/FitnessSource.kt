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

/** How much a screen shows: every day and every workout is a question of its own to the phone. */
public enum class FitnessSpan {
    /** Seven days of steps, distance and workouts, whichever day the week begins on. No workout says how far it was. */
    Week,
    All,
}

/** Reads movement from the phone's own health store. `:app` binds it. */
public interface FitnessSource {
    /** False when this build or this phone has none, and then Today shows nothing about it. */
    public val isAvailable: Boolean

    /**
     * Up to now on [today], the phone's day: steps and distance for the last 14 days, workouts for 30, VO2 max for 90,
     * or what [span] says. What the person did not allow is empty, not an error.
     */
    public suspend fun read(today: LocalDate, span: FitnessSpan): Outcome<FitnessSnapshot>
}

/** [snapshot] with the [zone] the phone was in when it was read. */
public data class FitnessReading(val snapshot: FitnessSnapshot, val zone: ZoneId) {
    /** The week of [today], which may be a later day than the one it was read on. */
    public fun week(today: LocalDate, firstDay: DayOfWeek): FitnessWeek = snapshot.week(today, zone, firstDay)
}

/** Reads the [source] by the phone's day, not the account's: its days are the phone's midnights. */
public class FitnessReader @Inject constructor(private val source: FitnessSource, private val clock: Clock) {
    public val isAvailable: Boolean
        get() = source.isAvailable

    /** The phone's day now. */
    public val today: LocalDate
        get() = LocalDate.now(clock)

    /** What there is before the first answer. */
    public val nothing: FitnessReading
        get() = FitnessReading(FitnessSnapshot(), clock.zone)

    public suspend fun read(span: FitnessSpan): Outcome<FitnessReading> {
        val zone = clock.zone
        return when (val answer = source.read(today, span)) {
            is Outcome.Ok -> Outcome.Ok(FitnessReading(answer.value, zone))
            is Outcome.Err -> answer
        }
    }
}
