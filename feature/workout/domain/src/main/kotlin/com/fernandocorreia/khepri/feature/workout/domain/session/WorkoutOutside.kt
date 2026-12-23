package com.fernandocorreia.khepri.feature.workout.domain.session

import com.fernandocorreia.khepri.feature.workout.domain.model.RestEnd
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import java.time.Clock
import java.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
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
    /** The rest running down, and what waits for its end. */
    private var rest: Pair<RestEnd, Job>? = null

    fun show(workout: Workout) {
        ports.presence.show(workout)
        val wasResting = rest != null
        stopWaiting()
        val end = workout.restEnd
        if (end != null) {
            ports.alerts.schedule(end) { ranOut(end) }
            // The alarm wakes a sleeping phone; this is for one that refuses the alarm.
            val waiting =
                scope.launch(start = CoroutineStart.LAZY) {
                    delay(Duration.between(clock.instant(), end.endsAt).toMillis())
                    ranOut(end)
                }
            rest = end to waiting
            waiting.start()
        } else if (wasResting) {
            ports.alerts.cancel()
        }
    }

    /**
     * The person is looking at the app, so an alert still up has said what it had to. What was refused in the
     * background can start now.
     */
    fun seen(workout: Workout) {
        ports.presence.show(workout)
        if (workout.restEnd == null) ports.alerts.cancel()
    }

    fun end() {
        stopWaiting()
        ports.alerts.cancel()
        ports.presence.end()
    }

    /**
     * The first to notice ends the rest, and the other stops waiting: a delay does not run while the phone sleeps, so
     * after the alarm it could still be there to end the next rest. The alert stays: it is what tells the person.
     */
    private fun ranOut(over: RestEnd) {
        val (end, waiting) = rest ?: return
        if (end != over) return
        rest = null
        onRestOver()
        ports.alerts.ring(over)
        waiting.cancel()
    }

    private fun stopWaiting() {
        rest?.second?.cancel()
        rest = null
    }
}
