package com.fernandocorreia.khepri.feature.progress.data

import com.fernandocorreia.khepri.core.api.endpoint.InsightsApi
import com.fernandocorreia.khepri.core.api.endpoint.LiftsApi
import com.fernandocorreia.khepri.core.api.endpoint.StatsApi
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.InsightsArea
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.data.repository.AreaPageRepositoryImpl
import com.fernandocorreia.khepri.feature.progress.domain.model.ActivityHabit
import com.fernandocorreia.khepri.feature.progress.domain.model.AreaPage
import com.fernandocorreia.khepri.feature.progress.domain.model.BestUnit
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyPage
import com.fernandocorreia.khepri.feature.progress.domain.model.CardioPage
import com.fernandocorreia.khepri.feature.progress.domain.model.CoachPage
import com.fernandocorreia.khepri.feature.progress.domain.model.DailyGoal
import com.fernandocorreia.khepri.feature.progress.domain.model.DatedAmount
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalProgress
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalsPage
import com.fernandocorreia.khepri.feature.progress.domain.model.HabitRecord
import com.fernandocorreia.khepri.feature.progress.domain.model.MindPage
import com.fernandocorreia.khepri.feature.progress.domain.model.MoodChart
import com.fernandocorreia.khepri.feature.progress.domain.model.NutritionPage
import com.fernandocorreia.khepri.feature.progress.domain.model.PatternsPage
import com.fernandocorreia.khepri.feature.progress.domain.model.Rate
import com.fernandocorreia.khepri.feature.progress.domain.model.ReplyRatings
import com.fernandocorreia.khepri.feature.progress.domain.model.Segment
import com.fernandocorreia.khepri.feature.progress.domain.model.SleepPage
import com.fernandocorreia.khepri.feature.progress.domain.model.SleepQuality
import com.fernandocorreia.khepri.feature.progress.domain.model.SleepStage
import com.fernandocorreia.khepri.feature.progress.domain.model.SpendPage
import com.fernandocorreia.khepri.feature.progress.domain.model.TrainingPage
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AreaPageRepositoryImplTest {
    private val server = ProgressServer()
    private val repository =
        AreaPageRepositoryImpl(
            server.retrofit.create(InsightsApi::class.java),
            server.retrofit.create(StatsApi::class.java),
            server.retrofit.create(LiftsApi::class.java),
        )

    @AfterEach fun stop() = server.close()

    private suspend inline fun <reified T : AreaPage> page(area: InsightsArea, body: String): T {
        server.answer(body)
        return repository.page(area, "week").value() as T
    }

    private fun JsonObject.off(vararg flags: String): JsonObject =
        flags.fold(this) { json, flag -> json.with(flag, JsonPrimitive(false)) }

    @Test
    fun `every area asks its own path for the window`() = runTest {
        val goldens =
            mapOf(
                InsightsArea.Body to ("insights-body" to "insights/body"),
                InsightsArea.Mind to ("insights-mind" to "insights/mind"),
                InsightsArea.Progress to ("insights-progress" to "insights/progress"),
                InsightsArea.Training to ("insights-training" to "insights/training"),
                InsightsArea.Nutrition to ("insights-nutrition" to "insights/nutrition"),
                InsightsArea.Sleep to ("stats_sleep" to "stats/sleep"),
                InsightsArea.Cardio to ("stats_cardio" to "stats/cardio"),
                InsightsArea.Patterns to ("stats_patterns" to "stats/patterns"),
                InsightsArea.Coach to ("insights-coach" to "insights/coach"),
                InsightsArea.Spend to ("insights-spend" to "insights/spend"),
            )
        assertEquals(InsightsArea.entries.toSet(), goldens.keys)

        goldens.forEach { (area, golden) ->
            server.answer(Goldens.file(golden.first))
            repository.page(area, "quarter").value()
            assertEquals("/api/v1/${golden.second}?range=quarter", server.asked())
        }
    }

    @Test
    fun `the body page maps its numbers and habits`() = runTest {
        val body = page<BodyPage>(InsightsArea.Body, Goldens.file("insights-body"))

        assertEquals(11200, body.totalWaterMl)
        assertEquals(438.0, body.avgSleepMinutes)
        assertEquals(SleepQuality(3.5, 4), body.quality)
        assertEquals(listOf(HabitRecord("Stretch", 5, 7, 3, 71)), body.habits)
        assertNotNull(body.water)
    }

    @Test
    fun `a body page with nothing logged has no charts, average or quality`() = runTest {
        val body =
            page<BodyPage>(
                InsightsArea.Body,
                Goldens.file("insights-body") {
                    it.off("hasWater", "hasSleep", "hasHabits").with("qualityCount", JsonPrimitive(0))
                },
            )

        assertNull(body.water)
        assertNull(body.sleep)
        assertNull(body.avgSleepMinutes)
        assertNull(body.quality)
        assertTrue(body.habits.isEmpty())
    }

    @Test
    fun `a stretch without a check-in is a gap, not a zero`() = runTest {
        val mind = page<MindPage>(InsightsArea.Mind, Goldens.file("insights-mind"))
        val quiet =
            page<MindPage>(
                InsightsArea.Mind,
                Goldens.file("insights-mind") { it.off("hasCheckIns", "hasJournal") },
            )

        assertEquals(MoodChart(listOf("Mon", "Tue", "Wed"), listOf(4, null, 3), listOf(3, null, 3)), mind.moods)
        assertEquals(3.5, mind.avgMood)
        assertNull(quiet.moods)
        assertNull(quiet.avgMood)
        assertNull(quiet.journal)
    }

    @Test
    fun `a goal with nothing to measure has no progress, and none due has no deadline`() = runTest {
        val goals = page<GoalsPage>(InsightsArea.Progress, Goldens.file("insights-progress"))
        val bare =
            page<GoalsPage>(
                InsightsArea.Progress,
                Goldens.file("insights-progress") { page ->
                    page.editFirst("goals") { it.off("hasProgress").with("deadline", JsonPrimitive("")) }
                },
            )

        assertEquals(
            GoalProgress("0b7c6f2e-3f4a-4c1e-9a55-2d8e6b1f0c11", "Run a 10k", 60, "31 Oct", false),
            goals.goals.single(),
        )
        assertEquals(listOf(Segment("Active", 2), Segment("Achieved", 1)), goals.statuses)
        assertNull(bare.goals.single().progress)
        assertNull(bare.goals.single().deadline)
    }

    @Test
    fun `training without a plan or a guided workout has neither`() = runTest {
        val training = page<TrainingPage>(InsightsArea.Training, Goldens.file("insights-training"))
        val planned = page<TrainingPage>(InsightsArea.Training, Goldens.file("insights-training-plan"))

        assertNull(training.plan)
        assertNull(training.lastWorkout)
        assertEquals(1, training.change?.direction)
        assertEquals("Running", training.sessions.single().name)
        assertTrue(requireNotNull(planned.plan).days.isNotEmpty())
        assertTrue(requireNotNull(planned.lastWorkout).exercises.isNotEmpty())
    }

    @Test
    fun `nutrition with no goal or split leaves them out`() = runTest {
        val nutrition = page<NutritionPage>(InsightsArea.Nutrition, Goldens.file("insights-nutrition"))
        val bare =
            page<NutritionPage>(
                InsightsArea.Nutrition,
                Goldens.file("insights-nutrition") {
                    it.off("hasGoal", "hasSplit", "hasData").with("avgCalories", JsonPrimitive(""))
                },
            )

        assertEquals(DailyGoal("2300 kcal", "150 g"), nutrition.goal)
        assertEquals(17, nutrition.entries)
        assertEquals(3, nutrition.macros.size)
        assertNull(bare.goal)
        assertNull(bare.calories)
        assertNull(bare.avgCalories)
        assertTrue(bare.macros.isEmpty())
    }

    @Test
    fun `the coach and spend pages map their goldens`() = runTest {
        val coach = page<CoachPage>(InsightsArea.Coach, Goldens.file("insights-coach"))
        val spend = page<SpendPage>(InsightsArea.Spend, Goldens.file("insights-spend"))
        val unspent = page<SpendPage>(InsightsArea.Spend, Goldens.file("insights-spend") { it.off("hasData") })

        assertEquals(ReplyRatings(80, 5), coach.ratings)
        assertEquals("€0.08", spend.totalCost)
        assertEquals("Coaching chat", spend.surfaces.single().label)
        assertTrue(unspent.surfaces.isEmpty() && unspent.models.isEmpty())
    }

    @Test
    fun `sleep keeps its stages in order and an average nobody has is none`() = runTest {
        val sleep = page<SleepPage>(InsightsArea.Sleep, Goldens.file("stats_sleep"))
        val untimed = page<SleepPage>(InsightsArea.Sleep, Goldens.file("stats_sleep") { it.off("hasTimes") })

        assertEquals(listOf(450, 390), sleep.nights.map { it.minutes })
        assertEquals(420, sleep.weekdayAvgMinutes)
        assertNull(sleep.weekendAvgMinutes)
        assertEquals("23:20", sleep.schedule?.bedtime)
        assertEquals(listOf(SleepStage.Deep, SleepStage.Rem, SleepStage.Core), sleep.stages.map { it.stage })
        assertNull(untimed.schedule)
    }

    @Test
    fun `cardio counts its weeks in kilometres, or in minutes when none were measured`() = runTest {
        val cardio = page<CardioPage>(InsightsArea.Cardio, Goldens.file("stats_cardio"))
        val indoors =
            page<CardioPage>(
                InsightsArea.Cardio,
                Goldens.file("stats_cardio") { page ->
                    page.with("distanceKm", JsonPrimitive(0)).edit("runs") { it.with("count", JsonPrimitive(0)) }
                },
            )

        assertEquals(listOf(DatedAmount(LocalDate.of(2026, 9, 21), 6.0)), cardio.weekly)
        assertEquals(Rate.Pace(300.0), cardio.kinds.single().rate)
        assertEquals(1500.0, cardio.runs?.best5kSeconds)
        assertEquals(listOf(DatedAmount(LocalDate.of(2026, 9, 21), 30.0)), indoors.weekly)
        assertNull(indoors.runs)
    }

    @Test
    fun `an activity measured by speed reads in speed`() = runTest {
        server.answer(Goldens.file("stats_cardio_kind"))
        server.answer(
            Goldens.file("stats_cardio_kind") {
                it.with("measure", JsonPrimitive("speed"))
                    .with("avgSpeedKmh", JsonPrimitive(24.5))
                    .with("usualDay", JsonPrimitive(""))
            }
        )

        val running = repository.activityYear("Trail Running").value()
        val cycling = repository.activityYear("Cycling").value()

        assertEquals("/api/v1/stats/cardio/kinds/Trail%20Running", server.asked())
        assertEquals(Rate.Pace(357.0), running.rate)
        assertEquals(ActivityHabit("Tuesday", 7), running.habit)
        assertEquals(
            listOf(BestUnit.Seconds, BestUnit.Seconds, BestUnit.Kilometres),
            running.bests.map { it.unit },
        )
        assertEquals(Rate.Speed(24.5), cycling.rate)
        assertTrue(cycling.isBySpeed)
        assertNull(cycling.habit)
    }

    @Test
    fun `a best in a unit this build does not know still maps`() = runTest {
        server.answer(
            Goldens.file("stats_cardio_kind") { kind ->
                kind.editFirst("bests") { it.with("unit", JsonPrimitive("watts")) }
            }
        )

        assertEquals(BestUnit.Other, repository.activityYear("Rowing").value().bests.first().unit)
    }

    @Test
    fun `patterns say whether their means are durations`() = runTest {
        val patterns = page<PatternsPage>(InsightsArea.Patterns, Goldens.file("stats_patterns"))

        assertEquals(90, patterns.days)
        assertTrue(patterns.findings.single().isDuration)
        assertEquals(8, patterns.findings.single().first.days)
    }

    @Test
    fun `eating habits leave out what no log gives`() = runTest {
        server.answer(Goldens.file("stats_eating"))
        server.answer(
            Goldens.file("stats_eating") {
                it.with("goalKcal", JsonPrimitive(0)).with("proteinPerKg", JsonPrimitive(0))
            }
        )

        val eating = repository.eating("week").value()
        val goalless = repository.eating("week").value()

        assertEquals("/api/v1/stats/eating?range=week", server.asked())
        assertEquals(2200.0, eating.goalKcal)
        assertEquals(840.0, eating.weekdayKcal)
        assertNull(eating.weekendKcal)
        assertEquals("morning", eating.slots.first().key)
        assertNull(goalless.goalKcal)
        assertNull(goalless.proteinPerKg)
    }

    @Test
    fun `lifting compares its volume with the window before, when there is one`() = runTest {
        server.answer(Goldens.file("lift_stats"))
        server.answer(
            Goldens.file("lift_stats") {
                it.with("priorVolumeKg", JsonPrimitive(0)).with("records", JsonArray(emptyList()))
            }
        )

        val lifting = repository.lifting("month").value()
        val first = repository.lifting("month").value()

        assertEquals("/api/v1/lifts/stats?range=month", server.asked())
        assertEquals(13.888, requireNotNull(lifting.volumeChangePct), 0.01)
        assertEquals(5.8, lifting.records.single().gainKg, 0.001)
        assertEquals("barbell-squat", lifting.exercises.single().key)
        assertNull(first.volumeChangePct)
    }

    @Test
    fun `one area failing does not touch the next`() = runTest {
        server.answer("""{"error":{"message":"Not found"}}""", code = 404)
        server.answer(Goldens.file("lift_stats"))

        assertEquals(
            Outcome.Err(AppError.NotFound("Not found")),
            repository.page(InsightsArea.Training, "week"),
        )
        assertTrue(repository.lifting("week") is Outcome.Ok)
    }
}
