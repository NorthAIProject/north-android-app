package com.fernandocorreia.khepri.feature.progress.domain

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyStats
import com.fernandocorreia.khepri.feature.progress.domain.model.LoadPosition
import com.fernandocorreia.khepri.feature.progress.domain.model.MonthlyChanges
import com.fernandocorreia.khepri.feature.progress.domain.model.PlanAdherence
import com.fernandocorreia.khepri.feature.progress.domain.model.RepRecords
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsRange
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsState
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.domain.model.StrengthStats
import com.fernandocorreia.khepri.feature.progress.domain.model.TrainingBalance
import com.fernandocorreia.khepri.feature.progress.domain.model.WeeklyLoad
import com.fernandocorreia.khepri.feature.progress.domain.model.WeightTrend
import com.fernandocorreia.khepri.feature.progress.domain.repository.TrainingStatsRepository
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadBodyStats
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadMonthlyChanges
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadPlanAdherence
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadRepRecords
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadStrengthStats
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadTrainingBalance
import java.time.YearMonth
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class TrainingStatsUseCasesTest {
    private val strength = StrengthStats(StatsRange.Year, StatsUnits.Metric, emptyList(), emptyList())
    private val records = RepRecords(StatsUnits.Imperial, "goblet squat", "Goblet Squat", emptyList())
    private val weight = WeightTrend(StatsState.NeedsData, emptyList(), emptyList(), emptyList(), null, "")
    private val body = BodyStats(StatsRange.Week, StatsUnits.Metric, weight, emptyList())
    private val load = WeeklyLoad(StatsState.Ready, emptyList(), emptyList(), LoadPosition.Steady, "")
    private val balance =
        TrainingBalance(StatsUnits.Metric, emptyList(), emptyList(), load, 0, StatsState.Ready, emptyList(), "")
    private val plan =
        PlanAdherence(false, StatsState.NeedsData, emptyList(), emptyList(), null, null, 0, 0, emptyList(), "")
    private val changes =
        MonthlyChanges(YearMonth.of(2026, 11), StatsUnits.Metric, StatsState.Ready, emptyList(), emptyList(), "")

    /**
     * Answers each call with its own value, or with [failing] for the calls named in it, and records what was asked.
     */
    private inner class Repository(private val failing: Map<String, AppError> = emptyMap()) : TrainingStatsRepository {
        val asked = mutableListOf<String>()

        private fun <T> answer(call: String, value: T): Outcome<T> {
            asked += call
            return failing[call.substringBefore(':')]?.let { Outcome.Err(it) } ?: Outcome.Ok(value)
        }

        override suspend fun strength(range: StatsRange) = answer("strength:$range", strength)

        override suspend fun repRecords(liftKey: String) = answer("records:$liftKey", records)

        override suspend fun body(range: StatsRange) = answer("body:$range", body)

        override suspend fun balance() = answer("balance", balance)

        override suspend fun plan() = answer("plan", plan)

        override suspend fun changes(month: YearMonth?) = answer("changes:$month", changes)
    }

    @Test
    fun `each use case asks its own block with what it was given`() = runTest {
        val repository = Repository()
        assertEquals(Outcome.Ok(strength), LoadStrengthStats(repository)(StatsRange.Year))
        assertEquals(Outcome.Ok(records), LoadRepRecords(repository)("goblet squat"))
        assertEquals(Outcome.Ok(body), LoadBodyStats(repository)(StatsRange.Week))
        assertEquals(Outcome.Ok(balance), LoadTrainingBalance(repository)())
        assertEquals(Outcome.Ok(plan), LoadPlanAdherence(repository)())
        assertEquals(Outcome.Ok(changes), LoadMonthlyChanges(repository)(YearMonth.of(2026, 11)))
        assertEquals(Outcome.Ok(changes), LoadMonthlyChanges(repository)(null))
        assertEquals(
            listOf(
                "strength:Year",
                "records:goblet squat",
                "body:Week",
                "balance",
                "plan",
                "changes:2026-11",
                "changes:null",
            ),
            repository.asked,
        )
    }

    @Test
    fun `one block failing leaves the others, and a missing route is an error like any other`() = runTest {
        val down = AppError.Server(500, "down", null)
        val missing = AppError.NotFound("Not found")
        val repository = Repository(mapOf("plan" to down, "records" to missing))
        assertEquals(Outcome.Err(down), LoadPlanAdherence(repository)())
        assertEquals(Outcome.Err(missing), LoadRepRecords(repository)("bench-press"))
        assertEquals(Outcome.Ok(balance), LoadTrainingBalance(repository)())
        assertEquals(Outcome.Ok(strength), LoadStrengthStats(repository)(StatsRange.Quarter))
    }

    @Test
    fun `rep records are asked for only when a lift is opened`() = runTest {
        val repository = Repository()
        LoadStrengthStats(repository)(StatsRange.Quarter)
        assertEquals(listOf("strength:Quarter"), repository.asked)
    }
}
