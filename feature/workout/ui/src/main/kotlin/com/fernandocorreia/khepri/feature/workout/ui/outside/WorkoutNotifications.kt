package com.fernandocorreia.khepri.feature.workout.ui.outside

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import com.fernandocorreia.khepri.core.ui.R as UiR
import com.fernandocorreia.khepri.feature.workout.domain.model.RestEnd
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * The two notifications of a workout: the quiet one that shows where it is, and the one that says a rest is over. Each
 * has one place, so a new one takes the old one's.
 */
class WorkoutNotifications
@Inject
constructor(@ApplicationContext private val context: Context, private val ongoing: OngoingWorkout) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun show(workout: Workout): Unit = manager.notify(ONGOING, ongoing.of(workout))

    /** Both go: nothing is under way. */
    fun clear() {
        manager.cancel(ONGOING)
        clearRestOver()
    }

    fun showRestOver(rest: RestEnd) {
        val body = UiR.string.next_set_x_set_x_of_x
        manager.notify(
            REST_OVER,
            workoutNotification(context, OVER_CHANNEL, UiR.string.rest_over, NotificationManager.IMPORTANCE_HIGH)
                .setContentTitle(context.getString(UiR.string.rest_over))
                .setContentText(context.getString(body, rest.exerciseName, rest.setNumber, rest.totalSets))
                .setCategory(Notification.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .build(),
        )
    }

    fun clearRestOver(): Unit = manager.cancel(REST_OVER)

    internal companion object {
        const val ONGOING = 51
        private const val REST_OVER = 52
        private const val OVER_CHANNEL = "rest_over"
    }
}
