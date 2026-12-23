package com.fernandocorreia.khepri.feature.progress.ui

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyStats
import com.fernandocorreia.khepri.feature.progress.domain.model.MonthlyChanges
import com.fernandocorreia.khepri.feature.progress.domain.model.PlanAdherence
import com.fernandocorreia.khepri.feature.progress.domain.model.RepRecords
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsRange
import com.fernandocorreia.khepri.feature.progress.domain.model.StrengthStats
import com.fernandocorreia.khepri.feature.progress.domain.model.TrainingBalance
import com.fernandocorreia.khepri.feature.progress.domain.repository.TrainingStatsRepository
import com.fernandocorreia.khepri.feature.progress.ui.balance as balanceFixture
import com.fernandocorreia.khepri.feature.progress.ui.body as bodyFixture
import com.fernandocorreia.khepri.feature.progress.ui.changes as changesFixture
import com.fernandocorreia.khepri.feature.progress.ui.plan as planFixture
import com.fernandocorreia.khepri.feature.progress.ui.strength as strengthFixture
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
