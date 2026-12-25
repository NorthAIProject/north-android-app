package com.fernandocorreia.khepri.feature.progress.domain

import com.fernandocorreia.khepri.feature.progress.domain.model.Forecast
import com.fernandocorreia.khepri.feature.progress.domain.model.ForecastOf
import com.fernandocorreia.khepri.feature.progress.domain.model.ForecastPoint
import com.fernandocorreia.khepri.feature.progress.domain.model.Horizon
import com.fernandocorreia.khepri.feature.progress.domain.model.HorizonDay
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftForecast
import com.fernandocorreia.khepri.feature.progress.domain.model.LoggedBest
import com.fernandocorreia.khepri.feature.progress.domain.model.WhatIf
import java.time.LocalDate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ForecastTest {
    private val today = LocalDate.of(2026, 11, 18)
    private val weight =
        Forecast(
            ForecastOf.BodyWeight,
            "kg",
            isReady = true,
            now = 80.0,
            points = listOf(ForecastPoint(0, 80.0, 80.0, 80.0), ForecastPoint(7, 78.0, 79.0, 81.0)),
        )

    @Test
    fun `a range moves and widens on a track that holds the whole forecast`() {
        val now = requireNotNull(weight.bar(0))
        assertEquals(now.now, now.low, 1e-9)
        assertEquals(now.low, now.high, 1e-9)
        val later = requireNotNull(weight.bar(7))
        assertEquals(now.now, later.now, 1e-9)
        assertTrue(0 < later.low && later.low < later.mid && later.mid < later.now)
        assertTrue(later.now < later.high && later.high < 1)
    }

    @Test
    fun `a level forecast still has a track, and a day past its reach has no bar`() {
        val level = weight.copy(points = listOf(ForecastPoint(0, 80.0, 80.0, 80.0)))
        assertEquals(0.5, requireNotNull(level.bar(0)).mid, 1e-9)
        assertNull(level.bar(7))
        assertNull(weight.copy(now = null).bar(0))
        assertEquals(7, weight.reach)
    }

    @Test
    fun `muscles keep one order whatever the day`() {
        val days =
            listOf(
                HorizonDay(0, today, mapOf("quads" to 0.4, "chest" to 0.1)),
                HorizonDay(1, today.plusDays(1), mapOf("chest" to 0.9, "lats" to 0.2, "neck" to 0.0)),
            )
        val horizon = Horizon(true, WhatIf(), emptyList(), emptyList(), "", true, days, emptyList(), emptyList())
        assertEquals(listOf("chest", "quads", "lats"), horizon.muscles)
    }

    @Test
    fun `a chart shows twelve weeks of history, or twice the reach when that is longer`() {
        val history = listOf(200L, 100L, 84L, 1L).map { LoggedBest(today.minusDays(it), 100.0) }
        assertEquals(history.drop(2), LiftForecast(weight, history, emptyList()).recent(today))
        val far = weight.copy(points = listOf(ForecastPoint(56, 78.0, 79.0, 81.0)))
        assertEquals(history.drop(1), LiftForecast(far, history, emptyList()).recent(today))
        val leftAlone = history.take(2)
        assertEquals(leftAlone, LiftForecast(weight, leftAlone, emptyList()).recent(today))
    }
}
