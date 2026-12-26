package com.fernandocorreia.khepri.feature.friends.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.friends.domain.model.Profile
import com.fernandocorreia.khepri.feature.friends.domain.model.WorkoutCard
import com.fernandocorreia.khepri.feature.friends.domain.model.WorkoutPage
import java.time.Instant

interface ProfileRepository {
    suspend fun profile(handle: String): Outcome<Profile>

    /** The newest workouts, or those before [before]. */
    suspend fun workouts(handle: String, before: Instant? = null): Outcome<WorkoutPage>

    /** A workout with all its exercises. */
    suspend fun workout(handle: String, id: String): Outcome<WorkoutCard>

    /** The card a list or the feed has already shown of a workout; null after the app was restarted. */
    fun seen(id: String): WorkoutCard?
}
