package com.fernandocorreia.khepri.feature.progress.data

import com.fernandocorreia.khepri.core.api.endpoint.HorizonApi
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.data.repository.HorizonRepositoryImpl
import com.fernandocorreia.khepri.feature.progress.domain.model.Clarity
import com.fernandocorreia.khepri.feature.progress.domain.model.ForecastNeed
import com.fernandocorreia.khepri.feature.progress.domain.model.ForecastOf
import com.fernandocorreia.khepri.feature.progress.domain.model.ForecastPoint
import com.fernandocorreia.khepri.feature.progress.domain.model.FormNote
import com.fernandocorreia.khepri.feature.progress.domain.model.LoggedBest
import com.fernandocorreia.khepri.feature.progress.domain.model.PastForecast
import com.fernandocorreia.khepri.feature.progress.domain.model.WhatIf
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HorizonRepositoryImplTest {
    private val server = ProgressServer()
    private val repository = HorizonRepositoryImpl(server.retrofit.create(HorizonApi::class.java))
    private val squat = ForecastOf.Lift("barbell-squat", "Barbell Squat")

    @AfterEach fun stop() = server.close()

    @Test
    fun `the forecast maps its golden, lifts before weight and waist`() = runTest {
        server.answer(Goldens.file("horizon"))
        val horizon = repository.horizon(WhatIf()).value()
        assertEquals("/api/v1/horizon?skipWeeks=0&extraSessions=0&deloadNow=false", server.asked())
        assertTrue(horizon.isReady && horizon.hasPlan && horizon.whatIf.isPlain)
        assertEquals(
            listOf(squat, ForecastOf.Lift("bench-press", "Bench Press"), ForecastOf.BodyWeight, ForecastOf.Waist),
            horizon.forecasts.map { it.of },
        )
        val lift = horizon.forecasts.first()
        assertEquals("Progressing", lift.note)
        assertEquals("Would have landed in range 23 of 23 times", lift.trackRecord)
        assertEquals(ForecastPoint(84, 140.8, 142.2, 144.3), lift.points.last())
        assertEquals("Target weight from 9 December at the earliest", horizon.forecasts[2].footnote)
        assertEquals(LocalDate.of(2026, 11, 18), horizon.days.first().date)
        assertEquals(
            mapOf("chest" to 0.46, "glutes" to 0.22, "quads" to 0.46, "triceps" to 0.22),
            horizon.days[0].fatigue,
        )
        assertEquals(emptyList<String>(), horizon.lighterWeekReasons)
    }

    @Test
    fun `too little history maps to what is missing`() = runTest {
        server.answer(Goldens.file("horizon-insufficient"))
        val horizon = repository.horizon(WhatIf(weeksOff = 2, lighterWeek = true, extraSession = true)).value()
        assertEquals("/api/v1/horizon?skipWeeks=2&extraSessions=1&deloadNow=true", server.asked())
        assertFalse(horizon.isReady)
        assertEquals(ForecastNeed("3 of 6 Barbell Squat sessions", 3, 6), horizon.needs.first())
        val lift = horizon.forecasts.first()
        assertEquals(listOf("3 of 6 Barbell Squat sessions"), lift.needs)
        assertNull(lift.note)
        assertNull(lift.now)
    }

    @Test
    fun `muscles left untrained come longest first, and one listed twice counts once`() = runTest {
        val regions =
            """[{"id":"lats","fatigue":0.1,"retained":0.9},{"id":"quads","fatigue":0,"retained":0.6},
            {"id":"lats","fatigue":0.3,"retained":0.8}]"""
        val golden = Goldens.file("horizon")
        val start = golden.indexOf("\"regions\"")
        val list = golden.indexOf('[', start)
        server.answer(golden.replaceRange(list, golden.indexOf(']', list) + 1, regions))
        val day = repository.horizon(WhatIf()).value().days.first()
        assertEquals(listOf("quads", "lats"), day.untrained)
        assertEquals(mapOf("lats" to 0.3, "quads" to 0.0), day.fatigue)
    }

    @Test
    fun `a lift's key is escaped, and its history and past forecasts are put in order`() = runTest {
        server.answer(LIFT)
        val lift = repository.lift("bench/press (close)").value()
        assertEquals("/api/v1/horizon/lifts/bench%2Fpress%20(close)", server.asked())
        val october = LocalDate.of(2026, 10, 1)
        assertEquals(listOf(LoggedBest(october, 95.0), LoggedBest(october.plusDays(7), 97.5)), lift.history)
        assertEquals(
            listOf(PastForecast(october, 96.0, 97.0), PastForecast(october.minusDays(7), 94.0, 95.0)),
            lift.past,
        )
        assertEquals(FormNote(october, "Steady.", Clarity.Low), lift.formNote)
        assertEquals(ForecastOf.Lift("bench", "Bench Press"), lift.forecast.of)
        assertEquals("kg", lift.forecast.unit)
        assertEquals("Holding", lift.forecast.note)
    }

    @Test
    fun `a lift the server does not know is not found`() = runTest {
        server.answer("""{"error":{"code":"not_found","message":"No such lift."}}""", code = 404)
        assertTrue((repository.lift("nope") as Outcome.Err).error is AppError.NotFound)
    }

    private companion object {
        const val LIFT =
            """{"key":"bench","name":"Bench Press","status":"ready","unit":"kg","needs":[],"now":97.5,
            "points":[{"offsetDays":0,"low":97.5,"mid":97.5,"high":97.5}],"plateau":"holding","plateauText":"Holding",
            "history":[{"date":"2026-10-08","value":97.5},{"date":"2026-10-01","value":95}],
            "past":[{"madeOn":"2026-09-24","predicted":94,"actual":95},{"madeOn":"2026-10-01","predicted":96,"actual":97}],
            "formNote":{"analysisId":"a1","date":"2026-10-01","summary":"Steady.","confidence":"blurry","cue":""}}"""
    }
}
