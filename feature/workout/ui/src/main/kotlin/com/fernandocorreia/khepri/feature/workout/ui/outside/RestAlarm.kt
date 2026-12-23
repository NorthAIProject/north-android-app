package com.fernandocorreia.khepri.feature.workout.ui.outside

import android.app.AlarmManager
import android.app.AlarmManager.OnAlarmListener
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import com.fernandocorreia.khepri.feature.workout.domain.model.RestEnd
import com.fernandocorreia.khepri.feature.workout.domain.session.RestAlerts
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * An exact alarm to a listener, which needs no permission as long as the app runs; [WorkoutService] sees to that. With
 * the app in front nothing is shown: the screen and its haptic say it.
 */
@Singleton
class RestAlarm
@Inject
constructor(@ApplicationContext context: Context, private val notifications: WorkoutNotifications) : RestAlerts {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private val mainExecutor = context.mainExecutor
    @Suppress("AccountStateNeedsCleaner") // The holder takes the alert back at sign-out.
    private var waiting: OnAlarmListener? = null

    override fun schedule(rest: RestEnd, onOver: () -> Unit) {
        cancel()
        val listener = OnAlarmListener {
            waiting = null
            onOver()
        }
        waiting = listener
        val at = rest.endsAt.toEpochMilli()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, TAG, mainExecutor, listener)
        } else {
            alarms.setExact(AlarmManager.RTC_WAKEUP, at, TAG, listener, main)
        }
    }

    override fun ring(rest: RestEnd) {
        stop()
        if (!isInFront()) notifications.showRestOver(rest)
    }

    override fun cancel() {
        stop()
        notifications.clearRestOver()
    }

    private fun stop() {
        waiting?.let(alarms::cancel)
        waiting = null
    }

    private fun isInFront() = ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)

    private companion object {
        const val TAG = "workout.rest-end"
    }
}
