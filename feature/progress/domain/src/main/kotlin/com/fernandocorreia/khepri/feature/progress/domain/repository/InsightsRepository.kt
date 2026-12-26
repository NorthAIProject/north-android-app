package com.fernandocorreia.khepri.feature.progress.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.domain.model.AreasByWeek
import com.fernandocorreia.khepri.feature.progress.domain.model.Consistency
import com.fernandocorreia.khepri.feature.progress.domain.model.HealthMetric
import com.fernandocorreia.khepri.feature.progress.domain.model.InsightsSummary
import com.fernandocorreia.khepri.feature.progress.domain.model.MetricDetail
import com.fernandocorreia.khepri.feature.progress.domain.model.Recovery
import com.fernandocorreia.khepri.feature.progress.domain.model.Timeline

/**
 * The Progress tab's overview, live: every call asks the server and nothing is kept (health samples and trends are
 * never stored). A `range` is a key from [InsightsSummary.range]'s options.
 */
interface InsightsRepository {
    suspend fun summary(range: String): Outcome<InsightsSummary>

    /** The last two weeks, whatever window the summary shows. */
    suspend fun health(): Outcome<List<HealthMetric>>

    /** `Ok(null)` without enough fresh readings. */
    suspend fun recovery(): Outcome<Recovery?>

    suspend fun metric(key: String, range: String): Outcome<MetricDetail>

    /** The last eight weeks, ending with the running one. */
    suspend fun areas(): Outcome<AreasByWeek>

    suspend fun consistency(): Outcome<Consistency>

    /** [kind] is a [Timeline] filter's, or null for everything. */
    suspend fun timeline(range: String, kind: String?): Outcome<Timeline>
}
