package com.fernandocorreia.khepri.feature.progress.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.TrainingStatsApi
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.progress.data.remote.toBodyStats
import com.fernandocorreia.khepri.feature.progress.data.remote.toMonthlyChanges
import com.fernandocorreia.khepri.feature.progress.data.remote.toPlanAdherence
import com.fernandocorreia.khepri.feature.progress.data.remote.toRepRecords
import com.fernandocorreia.khepri.feature.progress.data.remote.toStrengthStats
import com.fernandocorreia.khepri.feature.progress.data.remote.toTrainingBalance
import com.fernandocorreia.khepri.feature.progress.data.remote.wire
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyStats
import com.fernandocorreia.khepri.feature.progress.domain.model.MonthlyChanges
import com.fernandocorreia.khepri.feature.progress.domain.model.PlanAdherence
import com.fernandocorreia.khepri.feature.progress.domain.model.RepRecords
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsRange
import com.fernandocorreia.khepri.feature.progress.domain.model.StrengthStats
import com.fernandocorreia.khepri.feature.progress.domain.model.TrainingBalance
import com.fernandocorreia.khepri.feature.progress.domain.repository.TrainingStatsRepository
import java.time.YearMonth
import javax.inject.Inject

/**
 * iOS `TrainingStatsService`, live only: this module has no database, so nothing here can reach the disk, and the class
 * holds no state, so there is no account data to clear. Weeks are sent as iOS and the web leave them: the server's
 * defaults, written out.
 */
internal class TrainingStatsRepositoryImpl @Inject constructor(private val api: TrainingStatsApi) :
    TrainingStatsRepository {
    override suspend fun strength(range: StatsRange): Outcome<StrengthStats> =
        apiCall(map = { it.toStrengthStats() }) { api.getTrainingStatsStrength(range.wire) }

    override suspend fun repRecords(liftKey: String): Outcome<RepRecords> =
        apiCall(map = { it.toRepRecords() }) { api.getTrainingStatsRepRecords(liftKey) }

    override suspend fun body(range: StatsRange): Outcome<BodyStats> =
        apiCall(map = { it.toBodyStats() }) { api.getTrainingStatsBody(range.wire) }

    override suspend fun balance(): Outcome<TrainingBalance> =
        apiCall(map = { it.toTrainingBalance() }) { api.getTrainingStatsBalance(BALANCE_WEEKS) }

    override suspend fun plan(): Outcome<PlanAdherence> =
        apiCall(map = { it.toPlanAdherence() }) { api.getTrainingStatsPlan(PLAN_WEEKS) }

    override suspend fun changes(month: YearMonth?): Outcome<MonthlyChanges> =
        apiCall(map = { it.toMonthlyChanges() }) { api.getTrainingStatsChanges(month?.toString()) }

    private companion object {
        const val BALANCE_WEEKS = 8
        const val PLAN_WEEKS = 12
    }
}
