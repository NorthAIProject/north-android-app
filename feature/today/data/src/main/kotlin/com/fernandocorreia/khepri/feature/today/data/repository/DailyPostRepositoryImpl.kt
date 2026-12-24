package com.fernandocorreia.khepri.feature.today.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.DailyPostsApi
import com.fernandocorreia.khepri.core.api.model.DailyPostDto
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.core.network.apiCallUnit
import com.fernandocorreia.khepri.feature.today.domain.model.DailyPost
import com.fernandocorreia.khepri.feature.today.domain.model.DailyPosts
import com.fernandocorreia.khepri.feature.today.domain.repository.DailyPostRepository
import javax.inject.Inject

/** iOS `DailyPostService`. */
internal class DailyPostRepositoryImpl @Inject constructor(private val api: DailyPostsApi) : DailyPostRepository {
    override suspend fun posts(): Outcome<DailyPosts> =
        apiCall(map = { all -> DailyPosts(all.today?.toPost(), all.earlier.map { it.toPost() }) }) {
            api.getDailyPosts()
        }

    override suspend fun kudos(id: String, given: Boolean): Outcome<Unit> = apiCallUnit {
        if (given) api.giveDailyPostKudos(id) else api.takeDailyPostKudos(id)
    }

    private fun DailyPostDto.toPost() = DailyPost(id, date, title, body, aiGenerated, kudos, kudoed)
}
