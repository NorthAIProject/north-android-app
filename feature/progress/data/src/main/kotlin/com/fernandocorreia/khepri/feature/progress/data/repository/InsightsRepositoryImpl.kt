package com.fernandocorreia.khepri.feature.progress.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.InsightsApi
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.progress.data.remote.toAreasByWeek
import com.fernandocorreia.khepri.feature.progress.data.remote.toConsistency
import com.fernandocorreia.khepri.feature.progress.data.remote.toHealthMetrics
import com.fernandocorreia.khepri.feature.progress.data.remote.toInsightsSummary
import com.fernandocorreia.khepri.feature.progress.data.remote.toMetricDetail
import com.fernandocorreia.khepri.feature.progress.data.remote.toRecovery
import com.fernandocorreia.khepri.feature.progress.data.remote.toTimeline
import com.fernandocorreia.khepri.feature.progress.domain.model.AreasByWeek
import com.fernandocorreia.khepri.feature.progress.domain.model.Consistency
import com.fernandocorreia.khepri.feature.progress.domain.model.HealthMetric
import com.fernandocorreia.khepri.feature.progress.domain.model.InsightsSummary
import com.fernandocorreia.khepri.feature.progress.domain.model.MetricDetail
import com.fernandocorreia.khepri.feature.progress.domain.model.Recovery
import com.fernandocorreia.khepri.feature.progress.domain.model.Timeline
import com.fernandocorreia.khepri.feature.progress.domain.repository.InsightsRepository
import javax.inject.Inject

/** iOS `InsightsService` and `AreasService`, live only: health samples and trends never reach the disk. */
internal class InsightsRepositoryImpl @Inject constructor(private val api: InsightsApi) : InsightsRepository {
    override suspend fun summary(range: String): Outcome<InsightsSummary> =
        apiCall(map = { it.toInsightsSummary() }) { api.getInsights(range) }

    override suspend fun health(): Outcome<List<HealthMetric>> =
        apiCall(map = { it.toHealthMetrics() }) { api.getInsightsHealth() }

    override suspend fun recovery(): Outcome<Recovery?> =
        apiCall(map = { it.toRecovery() }) { api.getInsightsRecovery() }

    override suspend fun metric(key: String, range: String): Outcome<MetricDetail> =
        apiCall(map = { it.toMetricDetail() }) { api.getInsightMetric(key, range) }

    override suspend fun areas(): Outcome<AreasByWeek> =
        apiCall(map = { it.toAreasByWeek() }) { api.getInsightsAreas(AREA_WEEKS) }

    override suspend fun consistency(): Outcome<Consistency> =
        apiCall(map = { it.toConsistency() }) { api.getInsightsConsistency() }

    override suspend fun timeline(range: String, kind: String?): Outcome<Timeline> =
        apiCall(map = { it.toTimeline() }) { api.getInsightsTimeline(range, kind) }

    private companion object {
        const val AREA_WEEKS = 8
    }
}
