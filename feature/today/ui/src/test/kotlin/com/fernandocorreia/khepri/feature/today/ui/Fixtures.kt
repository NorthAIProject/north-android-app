package com.fernandocorreia.khepri.feature.today.ui

import com.fernandocorreia.khepri.feature.today.domain.model.Activity
import com.fernandocorreia.khepri.feature.today.domain.model.BmiCategory
import com.fernandocorreia.khepri.feature.today.domain.model.Body
import com.fernandocorreia.khepri.feature.today.domain.model.Caffeine
import com.fernandocorreia.khepri.feature.today.domain.model.Day
import com.fernandocorreia.khepri.feature.today.domain.model.DayFast
import com.fernandocorreia.khepri.feature.today.domain.model.DayMilestone
import com.fernandocorreia.khepri.feature.today.domain.model.DaySleep
import com.fernandocorreia.khepri.feature.today.domain.model.DayTrend
import com.fernandocorreia.khepri.feature.today.domain.model.DayTrends
import com.fernandocorreia.khepri.feature.today.domain.model.FastBar
import com.fernandocorreia.khepri.feature.today.domain.model.FastPhase
import com.fernandocorreia.khepri.feature.today.domain.model.Food
import com.fernandocorreia.khepri.feature.today.domain.model.Hydration
import com.fernandocorreia.khepri.feature.today.domain.model.MacroGoal
import com.fernandocorreia.khepri.feature.today.domain.model.NextStep
import com.fernandocorreia.khepri.feature.today.domain.model.Nutrients
import com.fernandocorreia.khepri.feature.today.domain.model.Ring
import com.fernandocorreia.khepri.feature.today.domain.model.SleepBlock
import com.fernandocorreia.khepri.feature.today.domain.model.SleepSummary
import com.fernandocorreia.khepri.feature.today.domain.model.Today
import com.fernandocorreia.khepri.feature.today.domain.model.TodayCheckIn
import com.fernandocorreia.khepri.feature.today.domain.model.TrendKey
import com.fernandocorreia.khepri.feature.today.domain.model.TrendSample
import com.fernandocorreia.khepri.feature.today.domain.model.Vitals
import com.fernandocorreia.khepri.feature.today.domain.model.Water
import com.fernandocorreia.khepri.feature.today.domain.model.Workouts
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** 2026-11-26 09:30 UTC, a Thursday. */
val NOW: Instant = Instant.parse("2026-11-26T09:30:00Z")
val ZONE: ZoneOffset = ZoneOffset.UTC
val TODAY: LocalDate = LocalDate.of(2026, 11, 26)

val today =
    Today(
        briefing = "A steady day: you slept well, so the planned session stays as it is.",
        streak = 12,
        checkedInToday = true,
        checkIn = TodayCheckIn(mood = 4, energy = 3, stress = null, sleepQuality = null, at = NOW),
        hydration = Hydration(todayMl = 1_250, targetMl = 2_500, percent = 50),
        sleep = SleepSummary(logged = true, durationMinutes = 445, quality = 4),
        nextStep =
            NextStep(
                kind = "workout",
                eyebrow = "Next step",
                title = "Upper body, 45 min",
                body = "Push day: bench, rows and presses.",
                cta = "Start workout",
                href = "/app/training/next",
            ),
    )

/** A new account: nothing logged yet. */
val emptyToday =
    Today(
        briefing = null,
        streak = 0,
        checkedInToday = false,
        checkIn = null,
        hydration = Hydration(todayMl = 0, targetMl = 2_500, percent = 0),
        sleep = SleepSummary(logged = false, durationMinutes = 0, quality = null),
        nextStep =
            NextStep(
                kind = "check_in",
                eyebrow = "Start here",
                title = "How are you today?",
                body = "Two taps: mood and energy.",
                cta = "Check in",
                href = "/app/check-ins",
            ),
    )

fun day(date: LocalDate = TODAY): Day =
    Day(
        date = date,
        isToday = date == TODAY,
        now = NOW,
        vitals = Vitals(energyPercent = null, daylightMinutes = null, screenMinutes = null),
        food = Food(calories = 0.0, proteinG = 0.0, carbG = 0.0, fatG = 0.0, goal = null),
        water = Water(totalMl = 0, targetMl = 2_500),
        activity = Activity(Ring(0.0, 500.0, 0), Ring(0.0, 30.0, 0), Ring(0.0, 12.0, 0)),
        workouts = Workouts(count = 0, minutes = 0, calories = 0.0, labels = emptyList()),
        body = Body(null, null, null, null, null, null),
        streak = 12,
        level = 1,
        caffeine = Caffeine(totalMg = 0, activeMg = 0, limitMg = 400, afterCutoff = false),
        nutrients = Nutrients(covered = emptyList(), missing = emptyList(), total = 0),
        sleep = null,
        fast = null,
        timeline = emptyList(),
        checkIn = null,
    )

/**
 * A day with every card filled in: a fast running for 13 h 05, last night's tracked sleep, food against a plan, and a
 * dentist milestone in the vitals strip.
 */
fun fullDay(date: LocalDate = TODAY): Day =
    day(date)
        .copy(
            vitals = Vitals(energyPercent = 32, daylightMinutes = 84, screenMinutes = 135),
            food = Food(1_750.0, 80.0, 110.0, 90.0, MacroGoal(2_200.0, 160.0, 220.0, 60.0)),
            water = Water(totalMl = 1_550, targetMl = 2_500),
            activity = Activity(Ring(250.0, 500.0, 50), Ring(62.0, 30.0, 207), Ring(0.0, 12.0, 0)),
            workouts = Workouts(count = 1, minutes = 45, calories = 320.0, labels = listOf("Upper body", "Mobility")),
            body = Body(72.4, 178.0, 22.9, BmiCategory.Healthy, 70.0, 2.4),
            streak = 9,
            level = 2,
            caffeine = Caffeine(totalMg = 100, activeMg = 72, limitMg = 400, afterCutoff = false),
            nutrients =
                Nutrients(
                    covered = listOf("omega3"),
                    missing = listOf("iron", "vitamin_d", "fiber", "zinc"),
                    total = 5,
                ),
            sleep =
                DaySleep(
                    totalMinutes = 433,
                    source = "apple_health",
                    start = Instant.parse("2026-11-25T23:20:00Z"),
                    end = Instant.parse("2026-11-26T06:33:00Z"),
                    quality = 4,
                    stages = mapOf("deep" to 64, "rem" to 109, "core" to 222, "awake" to 38),
                    blocks = night(Instant.parse("2026-11-25T23:20:00Z")),
                ),
            fast =
                DayFast(
                    startedAt = NOW.minus(Duration.ofMinutes(785)),
                    targetHours = 16,
                    elapsedMinutes = 785,
                    phase = FastPhase.FatBurning,
                    fraction = 785.0 / 960,
                    endedAt = null,
                ),
            milestones = listOf(DayMilestone("m1", "Dentist", monthsSince = 4, fraction = 0.67, due = false)),
        )

/** Seven hours of tracked sleep from [start], one stage an hour, then 13 minutes awake. */
fun night(start: Instant): List<SleepBlock> {
    val stages = listOf("core", "deep", "core", "rem", "core", "awake", "rem")
    val blocks = stages.mapIndexed { i, stage ->
        SleepBlock(stage, start.plus(Duration.ofHours(i.toLong())), start.plus(Duration.ofHours(i + 1L)))
    }
    return blocks + SleepBlock("awake", start.plus(Duration.ofHours(7)), start.plus(Duration.ofMinutes(433)))
}

/** One weight series ending on [headline], and one met fast. */
fun trends(headline: Double = 72.4): DayTrends =
    DayTrends(
        series =
            listOf(
                DayTrend(
                    TrendKey.Weight,
                    "kg",
                    listOf(TrendSample(NOW.minus(Duration.ofDays(3)), 72.9), TrendSample(NOW, headline)),
                    headline = headline,
                    count = 2,
                    windowDays = 90,
                )
            ),
        fasts = listOf(FastBar(NOW.minus(Duration.ofDays(1)), 16.4, 16, met = true)),
    )
