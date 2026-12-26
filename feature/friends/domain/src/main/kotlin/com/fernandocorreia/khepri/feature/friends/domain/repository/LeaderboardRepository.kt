package com.fernandocorreia.khepri.feature.friends.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.friends.domain.model.Board
import com.fernandocorreia.khepri.feature.friends.domain.model.Leaderboard
import com.fernandocorreia.khepri.feature.friends.domain.model.XpSummary

interface LeaderboardRepository {
    suspend fun summary(): Outcome<XpSummary>

    suspend fun board(board: Board): Outcome<Leaderboard>
}
