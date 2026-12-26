package com.fernandocorreia.khepri.feature.friends.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.ProfilesApi
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.friends.data.remote.toCard
import com.fernandocorreia.khepri.feature.friends.data.remote.toPage
import com.fernandocorreia.khepri.feature.friends.data.remote.toProfile
import com.fernandocorreia.khepri.feature.friends.domain.model.Profile
import com.fernandocorreia.khepri.feature.friends.domain.model.SharedWorkouts
import com.fernandocorreia.khepri.feature.friends.domain.model.WorkoutCard
import com.fernandocorreia.khepri.feature.friends.domain.model.WorkoutPage
import com.fernandocorreia.khepri.feature.friends.domain.repository.ProfileRepository
import java.time.Instant
import javax.inject.Inject

/** iOS `ProfileService`. */
internal class ProfileRepositoryImpl @Inject constructor(private val api: ProfilesApi, private val cards: SeenCards) :
    ProfileRepository {
    override suspend fun profile(handle: String): Outcome<Profile> {
        val account = cards.account()
        return apiCall(map = { it.toProfile() }) { api.getPublicProfile(handle) }
            .also { answer ->
                val shown = (answer as? Outcome.Ok)?.value?.workouts
                if (shown is SharedWorkouts.Recent) cards.keep(account, shown.cards)
            }
    }

    override suspend fun workouts(handle: String, before: Instant?): Outcome<WorkoutPage> {
        val account = cards.account()
        return apiCall(map = { it.toPage() }) { api.listProfileWorkouts(handle, before) }
            .also { if (it is Outcome.Ok) cards.keep(account, it.value.cards) }
    }

    override suspend fun workout(handle: String, id: String): Outcome<WorkoutCard> =
        apiCall(map = { it.toCard() }) { api.getProfileWorkout(handle, id) }

    override fun seen(id: String): WorkoutCard? = cards.find(id)
}
