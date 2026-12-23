package com.fernandocorreia.khepri.feature.workout.ui.outside

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.net.toUri
import com.fernandocorreia.khepri.core.ui.R as UiR
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import com.fernandocorreia.khepri.feature.workout.ui.R
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import javax.inject.Inject

/** The workout as the shade and the lock screen show it while it goes on. */
class OngoingWorkout @Inject constructor(@ApplicationContext private val context: Context) {
    /** Exercise and set, with the rest running down or the time moving up. The system draws the time by itself. */
    fun of(workout: Workout): Notification {
        val exercise = workout.current
        val rest = workout.restEnd?.endsAt
        val builder =
            quiet()
                .setContentTitle(exercise?.name ?: workout.day.focus)
                .setContentText(
                    context.getString(
                        UiR.string.set_x_of_x_exercise_x_of_x,
                        workout.setNumber,
                        exercise?.sets ?: 0,
                        workout.exerciseIndex + 1,
                        workout.exercises.size,
                    )
                )
                .setSubText(context.getString(phaseOf(workout)))
        when {
            workout.isPaused -> builder.setShowWhen(false)
            rest != null -> builder.timed(rest, down = true).addAction(longerRest()).addAction(skipRest())
            else -> builder.timed(workout.movingSince, down = false)
        }
        return builder.build()
    }

    /** What a service started for a workout that is gone holds for the moment it has to. */
    fun placeholder(): Notification = quiet().setContentTitle(context.getString(UiR.string.workout)).build()

    private fun quiet(): Notification.Builder {
        val builder =
            workoutNotification(context, ONGOING_CHANNEL, UiR.string.workout, NotificationManager.IMPORTANCE_LOW)
                .setCategory(CATEGORY_WORKOUT)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            builder.extras.putBoolean(REQUEST_PROMOTED, true)
        }
        return builder
    }

    private fun Notification.Builder.timed(at: Instant, down: Boolean) =
        setShowWhen(true).setWhen(at.toEpochMilli()).setUsesChronometer(true).setChronometerCountDown(down)

    @StringRes
    private fun phaseOf(workout: Workout) =
        when {
            workout.isPaused -> UiR.string.paused
            workout.restEnd != null -> UiR.string.rest_2
            else -> UiR.string.working
        }

    private fun longerRest() = action(R.drawable.ic_play, UiR.string.text_15s, WorkoutService.LONGER_REST)

    private fun skipRest() = action(UiR.drawable.ic_check_circle, UiR.string.skip_rest, WorkoutService.SKIP_REST)

    private fun action(@DrawableRes icon: Int, @StringRes label: Int, name: String): Notification.Action {
        val intent = Intent(context, WorkoutService::class.java).setAction(name)
        val press = PendingIntent.getForegroundService(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
        return Notification.Action.Builder(Icon.createWithResource(context, icon), context.getString(label), press)
            .build()
    }

    private companion object {
        // Channel ids stay for good: a new id is a new channel, and forgets what the person chose.
        const val ONGOING_CHANNEL = "workout"

        /** `Notification.EXTRA_REQUEST_PROMOTED_ONGOING`: the live update of Android 16, which named it later. */
        const val REQUEST_PROMOTED = "android.requestPromotedOngoing"

        /** `Notification.CATEGORY_WORKOUT`, which older versions ignore. */
        const val CATEGORY_WORKOUT = "workout"
    }
}

private const val WORKOUT_LINK = "khepri://workout"

/**
 * A notification of the workout's on [channel], made with [importance] the first time; tapped, it opens the workout.
 */
internal fun workoutNotification(
    context: Context,
    channel: String,
    @StringRes name: Int,
    importance: Int,
): Notification.Builder {
    context
        .getSystemService(NotificationManager::class.java)
        .createNotificationChannel(NotificationChannel(channel, context.getString(name), importance))
    return Notification.Builder(context, channel)
        .setSmallIcon(UiR.drawable.ic_fitness)
        .setContentIntent(open(context))
        // An exercise and a set number: nothing to hide on the lock screen, where a workout is read.
        .setVisibility(Notification.VISIBILITY_PUBLIC)
}

private fun open(context: Context): PendingIntent {
    val intent = Intent(Intent.ACTION_VIEW, WORKOUT_LINK.toUri()).setPackage(context.packageName)
    return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
}
