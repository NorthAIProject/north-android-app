package com.fernandocorreia.khepri.feature.progress.data.remote

import com.fernandocorreia.khepri.core.api.model.HorizonDto
import com.fernandocorreia.khepri.core.api.model.HorizonFrameDto
import com.fernandocorreia.khepri.core.api.model.HorizonLiftDetailDto
import com.fernandocorreia.khepri.core.api.model.HorizonLiftDto
import com.fernandocorreia.khepri.core.api.model.HorizonPointDto
import com.fernandocorreia.khepri.core.api.model.HorizonSeriesDto
import com.fernandocorreia.khepri.feature.progress.domain.model.Clarity
import com.fernandocorreia.khepri.feature.progress.domain.model.Forecast
import com.fernandocorreia.khepri.feature.progress.domain.model.ForecastNeed
import com.fernandocorreia.khepri.feature.progress.domain.model.ForecastOf
import com.fernandocorreia.khepri.feature.progress.domain.model.ForecastPoint
import com.fernandocorreia.khepri.feature.progress.domain.model.FormNote
import com.fernandocorreia.khepri.feature.progress.domain.model.Horizon
import com.fernandocorreia.khepri.feature.progress.domain.model.HorizonDay
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftForecast
import com.fernandocorreia.khepri.feature.progress.domain.model.LoggedBest
import com.fernandocorreia.khepri.feature.progress.domain.model.PastForecast
import com.fernandocorreia.khepri.feature.progress.domain.model.WhatIf

private const val READY = "ready"

/** Below this a muscle has gone untrained for over two weeks: the server's share is rounded. */
private const val TRAINED = 0.995

internal fun HorizonDto.toHorizon() =
    Horizon(
        isReady = status == READY,
        whatIf = WhatIf(scenario.skipWeeks, scenario.deloadNow, scenario.extraSessions > 0),
        needs = needs.map { ForecastNeed(it.text, it.have, it.want) },
        summary = summary,
        disclaimer = disclaimer,
        hasPlan = hasPlan,
        days = frames.map { it.toDay() },
        forecasts =
            lifts.map { it.toForecast() } +
                bodyWeight.toForecast(ForecastOf.BodyWeight).copy(footnote = goalEta?.text) +
                waist.toForecast(ForecastOf.Waist),
        lighterWeekReasons = if (deload.suggested) deload.reasons.map { it.text } else emptyList(),
    )

private fun HorizonFrameDto.toDay() =
    HorizonDay(
        offsetDays,
        date,
        fatigue = regions.groupBy({ it.id }, { it.fatigue }).mapValues { (_, tired) -> tired.max() },
        untrained = regions.filter { it.retained < TRAINED }.sortedBy { it.retained }.map { it.id }.distinct(),
    )

private fun HorizonSeriesDto.toForecast(of: ForecastOf) =
    Forecast(of, unit, status == READY, now, points.toPoints(), needs.map { it.text }, trackRecord?.text)

private fun HorizonLiftDto.toForecast() =
    Forecast(
        ForecastOf.Lift(key, name),
        unit,
        status == READY,
        now,
        points.toPoints(),
        needs.map { it.text },
        trackRecord?.text,
        note = plateauText.takeIf { status == READY },
    )

private fun List<HorizonPointDto>.toPoints() = map { ForecastPoint(it.offsetDays, it.low, it.mid, it.high) }

internal fun HorizonLiftDetailDto.toLiftForecast() =
    LiftForecast(
        HorizonLiftDto(
                key = key,
                name = name,
                status = status,
                unit = unit,
                needs = needs,
                points = points,
                plateau = plateau,
                plateauText = plateauText,
                now = now,
                trackRecord = trackRecord,
                slug = slug,
            )
            .toForecast(),
        history = history.map { LoggedBest(it.date, it.value) }.sortedBy { it.date },
        past = past.map { PastForecast(it.madeOn, it.predicted, it.actual) }.sortedByDescending { it.madeOn },
        formNote =
            formNote?.let {
                FormNote(it.date, it.summary, it.confidence.toClarity(), it.cue?.takeIf(String::isNotEmpty))
            },
    )

/** A word this build does not know reads as low, as the contract asks. */
internal fun String.toClarity(): Clarity = Clarity.entries.firstOrNull { it.name.lowercase() == this } ?: Clarity.Low
