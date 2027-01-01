package com.fernandocorreia.khepri.feature.today.data.repository

import com.fernandocorreia.khepri.core.common.DayAtAGlance
import com.fernandocorreia.khepri.core.common.DayNumbers
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.today.domain.model.DayEntry
import com.fernandocorreia.khepri.feature.today.domain.model.Today
import com.fernandocorreia.khepri.feature.today.domain.repository.TodayRepository
import com.fernandocorreia.khepri.feature.today.domain.usecase.LogToDay
import javax.inject.Inject
import kotlinx.coroutines.flow.first

internal class DayAtAGlanceImpl
@Inject
constructor(private val repository: TodayRepository, private val log: LogToDay) : DayAtAGlance {
    override suspend fun read(): Outcome<DayNumbers> =
        when (val answer = repository.refreshToday()) {
            is Outcome.Err -> answer
            // Nothing there after an answer is a sign-out in between.
            is Outcome.Ok ->
                repository.observeToday().first()?.let { Outcome.Ok(it.value.numbers()) }
                    ?: Outcome.Err(AppError.SignedOut)
        }

    override suspend fun logWater(ml: Int): Outcome<Unit> = log(DayEntry.Water(ml))
}

private fun Today.numbers() = DayNumbers(streak, checkedInToday, hydration.todayMl, hydration.targetMl)
