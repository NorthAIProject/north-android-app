package com.fernandocorreia.khepri.core.common

import java.time.Instant

/** Workouts done in the app, for the phone's other apps to see in Health Connect. */
public interface HealthWorkouts {
    /**
     * Saves a strength workout, if the person allowed it; whether the sync is on does not matter. Ends within seconds
     * and says nothing when it fails. The same [start] again does not make a second one.
     */
    public suspend fun save(start: Instant, end: Instant)
}
