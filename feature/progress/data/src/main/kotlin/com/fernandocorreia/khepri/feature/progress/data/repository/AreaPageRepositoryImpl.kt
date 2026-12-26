package com.fernandocorreia.khepri.feature.progress.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.InsightsApi
import com.fernandocorreia.khepri.core.api.endpoint.LiftsApi
import com.fernandocorreia.khepri.core.api.endpoint.StatsApi
import com.fernandocorreia.khepri.core.model.InsightsArea
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.progress.data.remote.toActivityYear
import com.fernandocorreia.khepri.feature.progress.data.remote.toBodyPage
import com.fernandocorreia.khepri.feature.progress.data.remote.toCardioPage
import com.fernandocorreia.khepri.feature.progress.data.remote.toCoachPage
import com.fernandocorreia.khepri.feature.progress.data.remote.toEatingHabits
import com.fernandocorreia.khepri.feature.progress.data.remote.toGoalsPage
import com.fernandocorreia.khepri.feature.progress.data.remote.toLifting
import com.fernandocorreia.khepri.feature.progress.data.remote.toMindPage
import com.fernandocorreia.khepri.feature.progress.data.remote.toNutritionPage
import com.fernandocorreia.khepri.feature.progress.data.remote.toPatternsPage
import com.fernandocorreia.khepri.feature.progress.data.remote.toSleepPage
import com.fernandocorreia.khepri.feature.progress.data.remote.toSpendPage
import com.fernandocorreia.khepri.feature.progress.data.remote.toTrainingPage
import com.fernandocorreia.khepri.feature.progress.domain.model.ActivityYear
import com.fernandocorreia.khepri.feature.progress.domain.model.AreaPage
import com.fernandocorreia.khepri.feature.progress.domain.model.EatingHabits
import com.fernandocorreia.khepri.feature.progress.domain.model.Lifting
import com.fernandocorreia.khepri.feature.progress.domain.repository.AreaPageRepository
import javax.inject.Inject

/** iOS `InsightsDomainServicing`, `StatsService` and `LiftService.stats`, live only as `InsightsRepositoryImpl` is. */
internal class AreaPageRepositoryImpl
@Inject
constructor(
    private val insights: InsightsApi,
    private val stats: StatsApi,
    private val lifts: LiftsApi,
) : AreaPageRepository {
    override suspend fun page(area: InsightsArea, range: String): Outcome<AreaPage> =
        when (area) {
            InsightsArea.Body -> apiCall(map = { it.toBodyPage() }) { insights.getInsightsBody(range) }
            InsightsArea.Mind -> apiCall(map = { it.toMindPage() }) { insights.getInsightsMind(range) }
            InsightsArea.Progress -> apiCall(map = { it.toGoalsPage() }) { insights.getInsightsProgress(range) }
            InsightsArea.Training -> apiCall(map = { it.toTrainingPage() }) { insights.getInsightsTraining(range) }
            InsightsArea.Nutrition -> apiCall(map = { it.toNutritionPage() }) { insights.getInsightsNutrition(range) }
            InsightsArea.Coach -> apiCall(map = { it.toCoachPage() }) { insights.getInsightsCoach(range) }
            InsightsArea.Spend -> apiCall(map = { it.toSpendPage() }) { insights.getInsightsSpend(range) }
            InsightsArea.Sleep -> apiCall(map = { it.toSleepPage() }) { stats.getSleepStats(range) }
            InsightsArea.Cardio -> apiCall(map = { it.toCardioPage() }) { stats.getCardioStats(range) }
            InsightsArea.Patterns -> apiCall(map = { it.toPatternsPage() }) { stats.getPatterns(range) }
        }

    override suspend fun eating(range: String): Outcome<EatingHabits> =
        apiCall(map = { it.toEatingHabits() }) { stats.getEatingStats(range) }

    override suspend fun lifting(range: String): Outcome<Lifting> =
        apiCall(map = { it.toLifting() }) { lifts.getLiftStats(range) }

    override suspend fun activityYear(name: String): Outcome<ActivityYear> =
        apiCall(map = { it.toActivityYear() }) { stats.getCardioKind(name) }
}
