package com.fernandocorreia.khepri.feature.friends.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.AwardsApi
import com.fernandocorreia.khepri.core.api.endpoint.ProfilesApi
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.core.network.apiCallUnit
import com.fernandocorreia.khepri.feature.friends.data.remote.toAward
import com.fernandocorreia.khepri.feature.friends.data.remote.toAwards
import com.fernandocorreia.khepri.feature.friends.data.remote.toPersonAwards
import com.fernandocorreia.khepri.feature.friends.domain.model.Award
import com.fernandocorreia.khepri.feature.friends.domain.model.Awards
import com.fernandocorreia.khepri.feature.friends.domain.model.PersonAwards
import com.fernandocorreia.khepri.feature.friends.domain.repository.AwardsRepository
import javax.inject.Inject

/** iOS `AwardsService`. */
internal class AwardsRepositoryImpl
@Inject
constructor(private val awards: AwardsApi, private val profiles: ProfilesApi) : AwardsRepository {
    override suspend fun awards(): Outcome<Awards> = apiCall(map = { it.toAwards() }) { awards.getAwards() }

    override suspend fun awardsOf(handle: String): Outcome<PersonAwards> =
        apiCall(map = { it.toPersonAwards() }) { profiles.getPersonAwards(handle) }

    override suspend fun unseen(): Outcome<List<Award>> =
        apiCall(map = { unseen -> unseen.awards.map { it.toAward() } }) { awards.getUnseenAwards() }

    override suspend fun markSeen(id: String): Outcome<Unit> = apiCallUnit { awards.markAwardSeen(id) }
}
