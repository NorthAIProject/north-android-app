package com.fernandocorreia.khepri.feature.today.domain.usecase

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.Recovery
import com.fernandocorreia.khepri.feature.today.domain.model.FirstWeek
import com.fernandocorreia.khepri.feature.today.domain.model.Headline
import com.fernandocorreia.khepri.feature.today.domain.model.LighterDay
import com.fernandocorreia.khepri.feature.today.domain.model.Outreach
import com.fernandocorreia.khepri.feature.today.domain.repository.TodayCardsRepository
import javax.inject.Inject

/** The reads of Today's live cards, one per card, so each can fail alone. */
class TodayCardReads @Inject constructor(private val repository: TodayCardsRepository) {
    suspend fun firstWeek(): Outcome<FirstWeek> = repository.firstWeek()

    suspend fun outreach(): Outcome<Outreach?> = repository.outreach()

    suspend fun lighterDay(): Outcome<LighterDay> = repository.lighterDay()

    suspend fun recovery(): Outcome<Recovery?> = repository.recovery()

    suspend fun news(): Outcome<List<Headline>> = repository.news()
}
