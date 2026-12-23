package com.fernandocorreia.khepri.feature.workout.domain.session

import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import java.time.Clock
import java.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Tells everything around a workout where it is now, and ends a rest that has run out. */
internal class WorkoutOutside(
    private val ports: WorkoutPorts,
    private val clock: Clock,
    private val scope: CoroutineScope,
    private val onRestOver: () -> Unit,
) {
    private var rest: Job? = null

    fun show(workout: Workout) {
        ports.presence.show(workout)
        rest?.cancel()
        val end = workout.restEnd
        if (end == null) {
            ports.alerts.cancel()
        } else {
            ports.alerts.schedule(end)
            rest = scope.launch {
                delay(Duration.between(clock.instant(), end.endsAt).toMillis())
                rest = null
                onRestOver()
            }
        }
    }

    fun end() {
        rest?.cancel()
        ports.alerts.cancel()
        ports.presence.end()
    }
}
