package com.fernandocorreia.khepri.feature.workout.domain.session

import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Keeps [store] at the newest [workout]. Writes never cross, and one that is over has nothing to resume. */
internal class WorkoutRecord(private val store: WorkoutStore, private val workout: StateFlow<Workout>) {
    private val order = Mutex()

    /** Returns once what the workout is now is written down. */
    suspend fun write() = order.withLock {
        val now = workout.value
        if (now.isOver) store.clear() else store.save(now)
    }
}
