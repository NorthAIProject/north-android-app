package com.fernandocorreia.khepri.feature.workout.data.remote

import com.fernandocorreia.khepri.core.api.endpoint.ActivityApi
import com.fernandocorreia.khepri.core.api.model.ActivitySessionDto
import com.fernandocorreia.khepri.core.api.model.LogActivityRequestDto
import com.fernandocorreia.khepri.core.api.model.StartActivityRequestDto
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.core.network.apiCallUnit
import com.fernandocorreia.khepri.feature.workout.domain.model.RecordedSession
import com.fernandocorreia.khepri.feature.workout.domain.session.WorkoutTimer
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import retrofit2.Response

internal class RemoteWorkoutTimer @Inject constructor(private val api: ActivityApi) : WorkoutTimer {
    override suspend fun start(planWeekday: String): Outcome<RecordedSession> = session {
        api.startActivity(StartActivityRequestDto(STRENGTH, planWeekday))
    }

    override suspend fun open(): Outcome<RecordedSession?> =
        apiCall(map = { it.active?.toRecorded() }) { api.getActivity() }

    override suspend fun recent(): Outcome<List<RecordedSession>> =
        apiCall(map = { it.recent.map { one -> one.toRecorded() } }) { api.getActivity() }

    override suspend fun pause(id: String): Outcome<RecordedSession> = session { api.pauseActivity(id) }

    override suspend fun resume(id: String): Outcome<RecordedSession> = session { api.resumeActivity(id) }

    override suspend fun stop(id: String): Outcome<RecordedSession> = session { api.stopActivity(id) }

    override suspend fun cancel(id: String): Outcome<Unit> = apiCallUnit { api.cancelActivity(id) }

    override suspend fun log(startedAt: Instant, moving: Duration): Outcome<RecordedSession> = session {
        api.logActivity(LogActivityRequestDto(STRENGTH, moving.inMinutes(), startedAt))
    }

    private suspend fun session(call: suspend () -> Response<ActivitySessionDto>) =
        apiCall(map = { it.toRecorded() }) { call() }

    private companion object {
        /** What the server times a gym session as. */
        const val STRENGTH = "strength_training"

        /** Whole minutes, and at least the one the server asks for. */
        fun Duration.inMinutes() = toMinutes().toInt().coerceAtLeast(1)
    }
}
