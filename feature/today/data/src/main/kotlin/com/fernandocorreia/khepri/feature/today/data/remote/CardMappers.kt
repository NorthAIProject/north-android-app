package com.fernandocorreia.khepri.feature.today.data.remote

import com.fernandocorreia.khepri.core.api.model.FirstWeekDto
import com.fernandocorreia.khepri.core.api.model.InsightsRecoveryDto
import com.fernandocorreia.khepri.core.api.model.InsightsUsualRangeDto
import com.fernandocorreia.khepri.core.api.model.LighterDayDto
import com.fernandocorreia.khepri.core.api.model.NewsTickerDto
import com.fernandocorreia.khepri.core.api.model.OutreachDto
import com.fernandocorreia.khepri.core.model.Recovery
import com.fernandocorreia.khepri.core.model.RecoverySignal
import com.fernandocorreia.khepri.core.model.UsualState
import com.fernandocorreia.khepri.feature.today.domain.model.FirstWeek
import com.fernandocorreia.khepri.feature.today.domain.model.FirstWeekDay
import com.fernandocorreia.khepri.feature.today.domain.model.FirstWeekReview
import com.fernandocorreia.khepri.feature.today.domain.model.Headline
import com.fernandocorreia.khepri.feature.today.domain.model.LighterDay
import com.fernandocorreia.khepri.feature.today.domain.model.Outreach
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal fun FirstWeekDto.toFirstWeek(): FirstWeek =
    FirstWeek(
        status = status,
        day = day,
        totalDays = totalDays,
        days = days.map { FirstWeekDay(it.day, it.done) },
        doneToday = done,
        doneCount = doneCount,
        action = action,
        review = review?.let { FirstWeekReview(it.text, it.daysDone) },
    )

internal fun OutreachDto.toOutreach(): Outreach = Outreach(id, trigger, body, actions, outcome)

internal fun LighterDayDto.toLighterDay(): LighterDay {
    val lighter = choice == LighterDayDto.Choice.LIGHTER
    return LighterDay(
        offered = offered,
        session = session,
        reason = readiness.reason?.ifBlank { null },
        lighter = lighter,
        byCoach = lighter && source == "coach",
    )
}

/** Null without enough fresh readings, so there is no card rather than an empty one. */
internal fun InsightsRecoveryDto.toRecovery(): Recovery? =
    if (!hasData) null
    else
        Recovery(
            points = points,
            label = label,
            isStrained = verdict in STRAINED,
            signals = signals.map { RecoverySignal(it.key, it.label, it.latest, it.usual.toUsualState()) },
        )

private val STRAINED = setOf("uneven", "low")

private fun InsightsUsualRangeDto.toUsualState(): UsualState? =
    when (state) {
        "above" -> UsualState.Above
        "below" -> UsualState.Below
        "usual" -> UsualState.Usual
        else -> null
    }

/** The feeds are other people's: an item that is not a web page is left out. */
internal fun NewsTickerDto.toHeadlines(): List<Headline> =
    if (!enabled) emptyList()
    else items.filter { it.url.toHttpUrlOrNull() != null }.map { Headline(it.title, it.source, it.url) }
