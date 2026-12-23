package com.fernandocorreia.khepri.feature.workout.domain.session

import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Keeps [store] at the newest [workout]. Writes never cross. One that is over has nothing to resume: it is cleared
 * once, and from then on the place belongs to the next workout.
 */
internal class WorkoutRecord(private val store: WorkoutStore, private val workout: StateFlow<Workout>) {
    private val order = Mutex()
    private var isClosed = false

    /** Returns once what the workout is now is written down. */
    suspend fun write(): Unit = order.withLock {
        val now = workout.value
        when {
            isClosed -> Unit
            now.isOver -> {
                store.clear()
                isClosed = true
            }
            else -> store.save(now)
        }
    }

    /** Nothing more is written, and what was stays. */
    fun close() {
        isClosed = true
    }
}
