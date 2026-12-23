package com.fernandocorreia.khepri.feature.progress.domain.usecase

import com.fernandocorreia.khepri.feature.progress.domain.model.MonthSteps
import java.time.Clock
import java.time.YearMonth
import javax.inject.Inject

/**
 * The months either side of [shown], by the app's clock. There is no next month once the one shown is the current
 * month, because the server refuses a month that has not begun; a month already ahead of the clock steps back to the
 * current one.
 */
class StepMonth @Inject constructor(private val clock: Clock) {
    operator fun invoke(shown: YearMonth): MonthSteps {
        val current = YearMonth.now(clock)
        if (shown.isAfter(current)) return MonthSteps(previous = current, next = null)
        return MonthSteps(previous = shown.minusMonths(1), next = shown.plusMonths(1).takeIf { !it.isAfter(current) })
    }
}
