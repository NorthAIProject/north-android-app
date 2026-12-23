package com.fernandocorreia.khepri.feature.workout.ui.outside

import android.content.Context
import android.content.Intent
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import com.fernandocorreia.khepri.feature.workout.domain.session.WorkoutPresence
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** The workout as a notification, held by [WorkoutService] wherever Android lets it start. */
@Singleton
class ServicePresence
@Inject
constructor(@ApplicationContext private val context: Context, private val notifications: WorkoutNotifications) :
    WorkoutPresence {
    /** Whether the service is up. It says so itself. */
    @Suppress("AccountStateNeedsCleaner") // Of the service, not of the account.
    internal var isHeld = false

    override fun show(workout: Workout) {
        notifications.show(workout)
        if (isHeld) return
        try {
            context.startForegroundService(Intent(context, WorkoutService::class.java))
        } catch (expected: IllegalStateException) {
            // Not in front, so no start is allowed. The notification stands alone until the next change in front.
        }
    }

    /** The service sees the end for itself, and takes the notification it holds with it. */
    override fun end(): Unit = notifications.clear()
}
