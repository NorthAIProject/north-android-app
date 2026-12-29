package com.fernandocorreia.khepri.feature.today.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.FirstWeekApi
import com.fernandocorreia.khepri.core.api.endpoint.InsightsApi
import com.fernandocorreia.khepri.core.api.endpoint.NewsApi
import com.fernandocorreia.khepri.core.api.endpoint.OutreachApi
import com.fernandocorreia.khepri.core.api.endpoint.TodayApi
import com.fernandocorreia.khepri.core.api.model.AnswerOutreachRequestDto
import com.fernandocorreia.khepri.core.api.model.ChooseLighterDayRequestDto
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.Recovery
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.today.data.remote.toFirstWeek
import com.fernandocorreia.khepri.feature.today.data.remote.toHeadlines
import com.fernandocorreia.khepri.feature.today.data.remote.toLighterDay
import com.fernandocorreia.khepri.feature.today.data.remote.toOutreach
import com.fernandocorreia.khepri.feature.today.data.remote.toRecovery
import com.fernandocorreia.khepri.feature.today.domain.model.FirstWeek
import com.fernandocorreia.khepri.feature.today.domain.model.Headline
import com.fernandocorreia.khepri.feature.today.domain.model.LighterDay
import com.fernandocorreia.khepri.feature.today.domain.model.Outreach
import com.fernandocorreia.khepri.feature.today.domain.repository.TodayCardsRepository
import javax.inject.Inject

/** Live calls only: these cards say how the body is and what the coach made of it, which is never stored. */
internal class TodayCardsRepositoryImpl
@Inject
constructor(
    private val weekApi: FirstWeekApi,
    private val outreachApi: OutreachApi,
    private val todayApi: TodayApi,
    private val insightsApi: InsightsApi,
    private val newsApi: NewsApi,
) : TodayCardsRepository {
    override suspend fun firstWeek(): Outcome<FirstWeek> =
        apiCall(map = { it.toFirstWeek() }) { weekApi.getFirstWeek() }

    override suspend fun markDayDone(): Outcome<FirstWeek> =
        apiCall(map = { it.toFirstWeek() }) { weekApi.markFirstWeekDayDone() }

    override suspend fun finishWeek(): Outcome<FirstWeek> =
        apiCall(map = { it.toFirstWeek() }) { weekApi.finishFirstWeek() }

    override suspend fun outreach(): Outcome<Outreach?> =
        apiCall(map = { it.outreach?.toOutreach() }) { outreachApi.getOutreachToday() }

    override suspend fun answer(id: String, action: String): Outcome<Outreach> =
        apiCall(map = { it.toOutreach() }) { outreachApi.answerOutreach(id, AnswerOutreachRequestDto(action)) }

    override suspend fun lighterDay(): Outcome<LighterDay> =
        apiCall(map = { it.toLighterDay() }) { todayApi.getLighterDay() }

    override suspend fun chooseLighter(lighter: Boolean): Outcome<LighterDay> {
        val choice = if (lighter) ChooseLighterDayRequestDto.Choice.LIGHTER else ChooseLighterDayRequestDto.Choice.KEEP
        return apiCall(map = { it.toLighterDay() }) { todayApi.chooseLighterDay(ChooseLighterDayRequestDto(choice)) }
    }

    override suspend fun recovery(): Outcome<Recovery?> =
        apiCall(map = { it.toRecovery() }) { insightsApi.getInsightsRecovery() }

    override suspend fun news(): Outcome<List<Headline>> = apiCall(map = { it.toHeadlines() }) { newsApi.getNews() }
}
