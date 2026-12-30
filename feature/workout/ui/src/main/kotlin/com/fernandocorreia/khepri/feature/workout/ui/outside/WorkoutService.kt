package com.fernandocorreia.khepri.feature.workout.ui.outside

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.fernandocorreia.khepri.feature.workout.domain.WorkoutHolder
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import com.fernandocorreia.khepri.feature.workout.domain.session.WorkoutSession
import com.fernandocorreia.khepri.feature.workout.ui.navigation.WorkoutReturn
import com.fernandocorreia.khepri.feature.workout.ui.session.LONGER_REST_BY
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import javax.inject.Provider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Keeps the app running through a workout, screen off included, so a rest ends on time. It goes foreground at once on
 * every start (one that stops before that crashes the app) and stops itself once no workout is under way.
 */
@AndroidEntryPoint
class WorkoutService : Service() {
    @Inject lateinit var holder: WorkoutHolder
    @Inject lateinit var ongoing: OngoingWorkout
    @Inject lateinit var presence: ServicePresence
    @Inject lateinit var workouts: Provider<WorkoutReturn>

    private val scope = MainScope()
    private var watching: Job? = null
    private var lastStart = 0

    private val session: WorkoutSession?
        get() = holder.session.value

    private val underWay: Workout?
        get() = session?.workout?.value?.takeUnless { it.isOver }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStart = startId
        // After a kill Android starts the process for this service alone, and nobody opens the app to pick it up.
        workouts.get()
        // Before going foreground: Android shows that notification late, so one from before the press would come out on
        // top of the one the press posts, and stay.
        when (intent?.action) {
            LONGER_REST -> session?.extendRest(LONGER_REST_BY)
            SKIP_REST -> session?.endRest()
        }
        presence.isHeld = goForeground()
        if (!presence.isHeld) {
            stopSelf(startId)
        } else if (watching?.isActive != true || underWay == null) {
            watching?.cancel()
            watching = scope.launch {
                // Started again after a kill: the workout is still being read from the store.
                if (intent == null) withTimeoutOrNull(RESTORE_TIMEOUT_MS) { isUnderWay().first { it } }
                isUnderWay().first { !it }
                stopSelfResult(lastStart)
            }
        }
        // Android starts it again after a kill, and the workout is picked up: its rest still ends out loud.
        return START_STICKY
    }

    override fun onDestroy() {
        presence.isHeld = false
        scope.cancel()
        super.onDestroy()
    }

    private fun goForeground(): Boolean {
        val notification = underWay?.let(ongoing::of) ?: ongoing.placeholder()
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val type = ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
                startForeground(WorkoutNotifications.ONGOING, notification, type)
            } else {
                startForeground(WorkoutNotifications.ONGOING, notification)
            }
            true
        } catch (expected: IllegalStateException) {
            // ForegroundServiceStartNotAllowedException: the app left the foreground before the start arrived.
            false
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun isUnderWay(): Flow<Boolean> =
        holder.session.flatMapLatest { session ->
            session?.workout?.map { !it.isOver } ?: flowOf(false)
        }

    internal companion object {
        const val LONGER_REST = "longer-rest"
        const val SKIP_REST = "skip-rest"
        private const val RESTORE_TIMEOUT_MS = 15_000L
    }
}
