package com.fernandocorreia.khepri.feature.friends.ui

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.friends.domain.model.Profile
import com.fernandocorreia.khepri.feature.friends.domain.model.WorkoutCard
import com.fernandocorreia.khepri.feature.friends.domain.model.WorkoutPage
import com.fernandocorreia.khepri.feature.friends.domain.repository.ProfileRepository
import com.fernandocorreia.khepri.feature.friends.ui.components.previewPushDay
import com.fernandocorreia.khepri.feature.friends.ui.components.previewRun
import com.fernandocorreia.khepri.feature.friends.ui.profile.previewProfile
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred

/** Two pages of workouts: the push day, then it again with the run. */
class FakeProfiles : ProfileRepository {
    val asked = mutableListOf<String>()
    var person: Outcome<Profile> = Outcome.Ok(previewProfile)
    var refusal: AppError? = null

    /** The card a list has shown. */
    var card: WorkoutCard? = null

    /** When set, an answer waits for it. */
    var gate: CompletableDeferred<Unit>? = null

    private suspend fun <T> answer(name: String, value: Outcome<T>): Outcome<T> {
        asked += name
        gate?.await()
        return refusal?.let { Outcome.Err(it) } ?: value
    }

    override suspend fun profile(handle: String) = answer(handle, person)

    override suspend fun workouts(handle: String, before: Instant?): Outcome<WorkoutPage> =
        if (before == null) {
            answer("first", Outcome.Ok(WorkoutPage(listOf(previewPushDay), previewPushDay.endedAt, shared = true)))
        } else {
            answer(
                "before $before",
                Outcome.Ok(WorkoutPage(listOf(previewPushDay, previewRun), before = null, shared = true)),
            )
        }

    override suspend fun workout(handle: String, id: String) = answer("workout", Outcome.Ok(previewPushDay))

    override fun seen(id: String): WorkoutCard? = card
}
