package com.fernandocorreia.khepri.feature.today.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.RecapApi
import com.fernandocorreia.khepri.core.api.model.RecapDto
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.core.network.toAreaDay
import com.fernandocorreia.khepri.feature.today.domain.model.YourWeek
import com.fernandocorreia.khepri.feature.today.domain.repository.YourWeekRepository
import javax.inject.Inject

internal class YourWeekRepositoryImpl @Inject constructor(private val api: RecapApi) : YourWeekRepository {
    override suspend fun week(): Outcome<YourWeek> =
        apiCall(map = { it.toWeek() }) { api.getRecap(RecapApi.RangeGetRecap.WEEK) }
}

private fun RecapDto.toWeek() =
    YourWeek(days.map { it.toAreaDay() }, totals.activeDays, totals.workouts, totals.checkIns)
