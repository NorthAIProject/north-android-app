package com.fernandocorreia.khepri.feature.progress.ui

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.feature.progress.domain.model.AreasByWeek
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyStats
import com.fernandocorreia.khepri.feature.progress.domain.model.Consistency
import com.fernandocorreia.khepri.feature.progress.domain.model.HealthMetric
import com.fernandocorreia.khepri.feature.progress.domain.model.InsightsSummary
import com.fernandocorreia.khepri.feature.progress.domain.model.MetricDetail
import com.fernandocorreia.khepri.feature.progress.domain.model.MonthlyChanges
import com.fernandocorreia.khepri.feature.progress.domain.model.PlanAdherence
import com.fernandocorreia.khepri.feature.progress.domain.model.Recovery
import com.fernandocorreia.khepri.feature.progress.domain.model.RepRecords
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsRange
import com.fernandocorreia.khepri.feature.progress.domain.model.StrengthStats
import com.fernandocorreia.khepri.feature.progress.domain.model.Timeline
import com.fernandocorreia.khepri.feature.progress.domain.model.TrainingBalance
import com.fernandocorreia.khepri.feature.progress.domain.repository.InsightsRepository
import com.fernandocorreia.khepri.feature.progress.domain.repository.TrainingStatsRepository
import com.fernandocorreia.khepri.feature.progress.ui.areas as areasFixture
import com.fernandocorreia.khepri.feature.progress.ui.balance as balanceFixture
import com.fernandocorreia.khepri.feature.progress.ui.body as bodyFixture
import com.fernandocorreia.khepri.feature.progress.ui.changes as changesFixture
import com.fernandocorreia.khepri.feature.progress.ui.consistency as consistencyFixture
import com.fernandocorreia.khepri.feature.progress.ui.health as healthFixture
import com.fernandocorreia.khepri.feature.progress.ui.metric as metricFixture
import com.fernandocorreia.khepri.feature.progress.ui.plan as planFixture
import com.fernandocorreia.khepri.feature.progress.ui.recovery as recoveryFixture
import com.fernandocorreia.khepri.feature.progress.ui.strength as strengthFixture
import com.fernandocorreia.khepri.feature.progress.ui.summary as summaryFixture
import com.fernandocorreia.khepri.feature.progress.ui.timeline as timelineFixture
import java.time.YearMonth
import kotlinx.coroutines.CompletableDeferred

/** Answers each block with its result, after its gate when one is set, and records what was asked. */
class FakeTrainingStatsRepository : TrainingStatsRepository {
    var strengthResult: Outcome<StrengthStats> = Outcome.Ok(strengthFixture())
    var recordsResult: Outcome<RepRecords> = Outcome.Ok(repRecords())
    var bodyResult: Outcome<BodyStats> = Outcome.Ok(bodyFixture())
    var balanceResult: Outcome<TrainingBalance> = Outcome.Ok(balanceFixture())
    var planResult: Outcome<PlanAdherence> = Outcome.Ok(planFixture())
    var changesResult: (YearMonth?) -> Outcome<MonthlyChanges> = { Outcome.Ok(changesFixture(it ?: NOVEMBER)) }

    val strengthRanges = mutableListOf<StatsRange>()
    val recordsAsked = mutableListOf<String>()
    val bodyRanges = mutableListOf<StatsRange>()
    var balanceRequests = 0
    var planRequests = 0
    val monthsAsked = mutableListOf<YearMonth?>()

    var strengthGate: CompletableDeferred<Unit>? = null
    var changesGate: CompletableDeferred<Unit>? = null
    var balanceGate: CompletableDeferred<Unit>? = null

    fun failAll(error: Outcome.Err) {
        strengthResult = error
        recordsResult = error
        bodyResult = error
        balanceResult = error
        planResult = error
        changesResult = { error }
    }

    override suspend fun strength(range: StatsRange): Outcome<StrengthStats> {
        strengthRanges += range
        val result = strengthResult
        strengthGate?.await()
        return result
    }

    override suspend fun repRecords(liftKey: String): Outcome<RepRecords> {
        recordsAsked += liftKey
        return recordsResult
    }

    override suspend fun body(range: StatsRange): Outcome<BodyStats> {
        bodyRanges += range
        return bodyResult
    }

    override suspend fun balance(): Outcome<TrainingBalance> {
        balanceRequests++
        balanceGate?.await()
        return balanceResult
    }

    override suspend fun plan(): Outcome<PlanAdherence> {
        planRequests++
        return planResult
    }

    override suspend fun changes(month: YearMonth?): Outcome<MonthlyChanges> {
        monthsAsked += month
        changesGate?.await()
        return changesResult(month)
    }
}

/** Answers with [summaryResult] and the rest; a summary or a timeline after its gate when one is set. */
class FakeInsightsRepository : InsightsRepository {
    var summaryResult: (String) -> Outcome<InsightsSummary> = { Outcome.Ok(summaryFixture(it)) }
    var healthResult: Outcome<List<HealthMetric>> = Outcome.Ok(healthFixture())
    var recoveryResult: Outcome<Recovery?> = Outcome.Ok(recoveryFixture())
    var metricResult: Outcome<MetricDetail> = Outcome.Ok(metricFixture())
    var areasResult: Outcome<AreasByWeek> = Outcome.Ok(areasFixture())
    var consistencyResult: Outcome<Consistency> = Outcome.Ok(consistencyFixture())
    var timelineResult: (String?) -> Outcome<Timeline> = { Outcome.Ok(timelineFixture()) }
    var consistencyGate: CompletableDeferred<Unit>? = null
    val summaryGates = mutableMapOf<String, CompletableDeferred<Unit>>()
    val timelineGates = mutableMapOf<String?, CompletableDeferred<Unit>>()

    val rangesAsked = mutableListOf<String>()
    var healthRequests = 0
    var recoveryRequests = 0
    val metricsAsked = mutableListOf<Pair<String, String>>()
    var areasRequests = 0
    var consistencyRequests = 0
    val timelinesAsked = mutableListOf<Pair<String, String?>>()

    override suspend fun summary(range: String): Outcome<InsightsSummary> {
        rangesAsked += range
        val result = summaryResult(range)
        summaryGates[range]?.await()
        return result
    }

    override suspend fun health(): Outcome<List<HealthMetric>> {
        healthRequests++
        return healthResult
    }

    override suspend fun recovery(): Outcome<Recovery?> {
        recoveryRequests++
        return recoveryResult
    }

    override suspend fun metric(key: String, range: String): Outcome<MetricDetail> {
        metricsAsked += key to range
        return metricResult
    }

    override suspend fun areas(): Outcome<AreasByWeek> {
        areasRequests++
        return areasResult
    }

    override suspend fun consistency(): Outcome<Consistency> {
        consistencyRequests++
        consistencyGate?.await()
        return consistencyResult
    }

    override suspend fun timeline(range: String, kind: String?): Outcome<Timeline> {
        timelinesAsked += range to kind
        val result = timelineResult(kind)
        timelineGates[kind]?.await()
        return result
    }
}

class FakeNavigator : Navigator {
    val pushed = mutableListOf<Route>()
    val closed = mutableListOf<Route>()

    override fun open(destination: AppDestination) = Unit

    override fun open(link: String): Boolean = true

    override fun push(route: Route) {
        pushed += route
    }

    override fun pop() = Unit

    override fun close(route: Route) {
        closed += route
    }

    override fun popToRoot() = Unit

    override fun select(tab: AppTab) = Unit
}
