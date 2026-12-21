package com.fernandocorreia.khepri.feature.progress.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyStats
import com.fernandocorreia.khepri.feature.progress.domain.model.MonthlyChanges
import com.fernandocorreia.khepri.feature.progress.domain.model.PlanAdherence
import com.fernandocorreia.khepri.feature.progress.domain.model.RepRecords
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsRange
import com.fernandocorreia.khepri.feature.progress.domain.model.StrengthStats
import com.fernandocorreia.khepri.feature.progress.domain.model.TrainingBalance
import java.time.YearMonth

/**
 * Training stats, live: every call asks the server and nothing is cached or held, on disk or in memory (trends are
 * never stored). Each block is its own request, so one failing leaves the others standing; a server without a route
 * answers `AppError.NotFound` like any other failure.
 */
interface TrainingStatsRepository {
    suspend fun strength(range: StatsRange): Outcome<StrengthStats>

    /** [liftKey] is a lift's key from [strength]: its catalog slug, or its name in lower case. Asked for on demand. */
    suspend fun repRecords(liftKey: String): Outcome<RepRecords>

    suspend fun body(range: StatsRange): Outcome<BodyStats>

    /** The last eight weeks, ending with the running one. */
    suspend fun balance(): Outcome<TrainingBalance>

    /** The last twelve weeks, ending with the running one. Without a plan this is still `Ok`. */
    suspend fun plan(): Outcome<PlanAdherence>

    /**
     * [month] in the person's zone, or null for the month the server picks: this one, or the one before during this
     * month's first six days. A month that has not started is refused.
     */
    suspend fun changes(month: YearMonth?): Outcome<MonthlyChanges>
}
