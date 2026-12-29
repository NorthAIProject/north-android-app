package com.fernandocorreia.khepri.feature.today.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.Recovery
import com.fernandocorreia.khepri.feature.today.domain.model.FirstWeek
import com.fernandocorreia.khepri.feature.today.domain.model.Headline
import com.fernandocorreia.khepri.feature.today.domain.model.LighterDay
import com.fernandocorreia.khepri.feature.today.domain.model.Outreach

/** The cards of Today that are read live and never stored. A write answers with the card as it is after it. */
interface TodayCardsRepository {
    suspend fun firstWeek(): Outcome<FirstWeek>

    suspend fun markDayDone(): Outcome<FirstWeek>

    /** Ends the week and has its review written. Refused before day seven and once the week is over. */
    suspend fun finishWeek(): Outcome<FirstWeek>

    /** Null on a day the coach has not written. */
    suspend fun outreach(): Outcome<Outreach?>

    /** Refused as a conflict once the message was answered elsewhere. */
    suspend fun answer(id: String, action: String): Outcome<Outreach>

    suspend fun lighterDay(): Outcome<LighterDay>

    /** False keeps the plan, which also undoes a lighter day. */
    suspend fun chooseLighter(lighter: Boolean): Outcome<LighterDay>

    /** Null without enough fresh readings. */
    suspend fun recovery(): Outcome<Recovery?>

    /** Empty when the person turned the news off. */
    suspend fun news(): Outcome<List<Headline>>
}
