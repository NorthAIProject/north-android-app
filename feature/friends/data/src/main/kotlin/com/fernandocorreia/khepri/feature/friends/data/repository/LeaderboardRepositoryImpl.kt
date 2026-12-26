package com.fernandocorreia.khepri.feature.friends.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.LeaderboardApi
import com.fernandocorreia.khepri.core.api.endpoint.LeaderboardApi.MetricGetLeaderboard
import com.fernandocorreia.khepri.core.api.endpoint.LeaderboardApi.PeriodGetLeaderboard
import com.fernandocorreia.khepri.core.api.endpoint.XpApi
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.friends.data.remote.toLeaderboard
import com.fernandocorreia.khepri.feature.friends.data.remote.toSummary
import com.fernandocorreia.khepri.feature.friends.domain.model.Board
import com.fernandocorreia.khepri.feature.friends.domain.model.Leaderboard
import com.fernandocorreia.khepri.feature.friends.domain.model.XpSummary
import com.fernandocorreia.khepri.feature.friends.domain.repository.LeaderboardRepository
import javax.inject.Inject

/** iOS `LeaderboardService`. */
internal class LeaderboardRepositoryImpl
@Inject
constructor(private val leaderboard: LeaderboardApi, private val xp: XpApi) : LeaderboardRepository {
    override suspend fun summary(): Outcome<XpSummary> = apiCall(map = { it.toSummary() }) { xp.getXP() }

    /** Only XP has a choice of period. */
    override suspend fun board(board: Board): Outcome<Leaderboard> =
        apiCall(map = { it.toLeaderboard() }) {
            when (board) {
                Board.XpWeek -> leaderboard.getLeaderboard(MetricGetLeaderboard.XP, PeriodGetLeaderboard.WEEK)
                Board.XpAll -> leaderboard.getLeaderboard(MetricGetLeaderboard.XP, PeriodGetLeaderboard.ALL)
                Board.Streak -> leaderboard.getLeaderboard(MetricGetLeaderboard.STREAK, period = null)
                Board.Workouts -> leaderboard.getLeaderboard(MetricGetLeaderboard.WORKOUTS, period = null)
            }
        }
}
