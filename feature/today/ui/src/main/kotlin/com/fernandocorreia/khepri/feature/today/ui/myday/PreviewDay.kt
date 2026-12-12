package com.fernandocorreia.khepri.feature.today.ui.myday

import com.fernandocorreia.khepri.feature.today.domain.model.Activity
import com.fernandocorreia.khepri.feature.today.domain.model.BmiCategory
import com.fernandocorreia.khepri.feature.today.domain.model.Body
import com.fernandocorreia.khepri.feature.today.domain.model.Caffeine
import com.fernandocorreia.khepri.feature.today.domain.model.Day
import com.fernandocorreia.khepri.feature.today.domain.model.DayFast
import com.fernandocorreia.khepri.feature.today.domain.model.DayMarker
import com.fernandocorreia.khepri.feature.today.domain.model.DayMilestone
import com.fernandocorreia.khepri.feature.today.domain.model.DaySleep
import com.fernandocorreia.khepri.feature.today.domain.model.DayTrend
import com.fernandocorreia.khepri.feature.today.domain.model.DayTrends
import com.fernandocorreia.khepri.feature.today.domain.model.FastBar
import com.fernandocorreia.khepri.feature.today.domain.model.FastPhase
import com.fernandocorreia.khepri.feature.today.domain.model.Food
import com.fernandocorreia.khepri.feature.today.domain.model.MacroGoal
import com.fernandocorreia.khepri.feature.today.domain.model.Nutrients
import com.fernandocorreia.khepri.feature.today.domain.model.Ring
import com.fernandocorreia.khepri.feature.today.domain.model.SleepBlock
import com.fernandocorreia.khepri.feature.today.domain.model.TimelineEntry
import com.fernandocorreia.khepri.feature.today.domain.model.TrendKey
import com.fernandocorreia.khepri.feature.today.domain.model.TrendSample
import com.fernandocorreia.khepri.feature.today.domain.model.Vitals
import com.fernandocorreia.khepri.feature.today.domain.model.Water
import com.fernandocorreia.khepri.feature.today.domain.model.Workouts
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/** A filled-in day for `@Preview`s only. */
@Suppress("MagicNumber")
internal fun previewDay(): Day {
    val now = Instant.parse("2026-11-26T09:30:00Z")
    return Day(
        date = LocalDate.of(2026, 11, 26),
        isToday = true,
        now = now,
        vitals = Vitals(energyPercent = 32, daylightMinutes = 84, screenMinutes = 135),
        food = Food(1_750.0, 80.0, 110.0, 90.0, MacroGoal(2_200.0, 160.0, 220.0, 60.0)),
        water = Water(totalMl = 1_550, targetMl = 2_500),
        activity = Activity(Ring(250.0, 500.0, 50), Ring(62.0, 30.0, 207), Ring(0.0, 12.0, 0)),
        workouts = Workouts(count = 1, minutes = 45, calories = 320.0, labels = listOf("Upper body")),
        body = Body(72.4, 178.0, 22.9, BmiCategory.Healthy, 70.0, 2.4),
        streak = 9,
        level = 2,
        caffeine = Caffeine(totalMg = 100, activeMg = 72, limitMg = 400, afterCutoff = false),
        nutrients = Nutrients(covered = listOf("omega3"), missing = listOf("iron"), total = 2),
        sleep =
            DaySleep(
                433,
                "apple_health",
                now.minusSeconds(37_000),
                now.minusSeconds(11_000),
                quality = 4,
                stages = mapOf("deep" to 64, "rem" to 109, "core" to 222, "awake" to 38),
                blocks =
                    listOf("core", "deep", "core", "rem", "awake", "core", "rem").mapIndexed { i, stage ->
                        SleepBlock(stage, now.minusSeconds(37_000 - i * 3_600L), now.minusSeconds(33_400 - i * 3_600L))
                    },
            ),
        fast = DayFast(now.minusSeconds(47_100), 16, 785, FastPhase.FatBurning, 0.82, endedAt = null),
        timeline = previewTimeline(),
        checkIn = null,
        milestones = listOf(DayMilestone("dentist", "Dentist", 4, 0.67, due = false)),
        markers =
            listOf(
                DayMarker("caffeine_cutoff", "Caffeine cutoff", Instant.parse("2026-11-26T14:00:00Z"), passed = false),
                DayMarker("kitchen_closes", "Kitchen closes", Instant.parse("2026-11-26T20:00:00Z"), passed = false),
            ),
    )
}

/**
 * Five kinds of logged moment on the morning of 2026-11-26 (UTC); the meal links to its log, and the espresso to
 * `/app`, as the server sends for caffeine.
 */
internal fun previewTimeline(): List<TimelineEntry> =
    listOf(
        TimelineEntry("activity", Instant.parse("2026-11-26T06:45:00Z"), "Morning walk", "walk", "25 min", null),
        TimelineEntry("checkin", Instant.parse("2026-11-26T07:05:00Z"), "Check-in", "smile", "Mood 4 · Energy 3", null),
        TimelineEntry("hydration", Instant.parse("2026-11-26T07:40:00Z"), "Water", "droplet", "250 ml", null),
        TimelineEntry(
            "food",
            Instant.parse("2026-11-26T08:15:00Z"),
            "Oat porridge with berries",
            "utensils",
            "420 kcal",
            "/app/nutrition/log",
        ),
        TimelineEntry("caffeine", Instant.parse("2026-11-26T08:50:00Z"), "Espresso", "coffee", "63 mg", "/app"),
    )

/** Every series and three recent fasts: what previews and screenshots draw. */
internal fun previewTrends(): DayTrends {
    val weight =
        listOf(
                "13T07:10" to 72.9,
                "15T07:30" to 72.6,
                "15T20:40" to 72.8,
                "18T07:05" to 72.1,
                "22T06:50" to 71.8,
                "26T07:00" to 71.4,
            )
            .map { (at, kilos) -> TrendSample(Instant.parse("2026-11-$at:00Z"), kilos) }
    val systolic = daily(values = doubleArrayOf(118.0, 124.0, 119.0, 122.0))
    val energy = daily(values = doubleArrayOf(380.0, 520.0, 410.0, 610.0, 300.0, 450.0, 520.0))
    val sleep = daily(values = doubleArrayOf(6.8, 7.4, 7.1, 6.5, 7.9, 7.3, 7.2))
    val caffeine = daily(values = doubleArrayOf(120.0, 180.0, 95.0, 150.0, 200.0, 110.0, 160.0))
    return DayTrends(
        series =
            listOf(
                DayTrend(TrendKey.Weight, "kg", weight, headline = 71.4, count = 6, windowDays = 90),
                DayTrend(TrendKey.Systolic, "mmHg", systolic, headline = 122.0, count = 4, windowDays = 90),
                DayTrend(TrendKey.ActiveEnergy, "kcal", energy, headline = 456.0, count = 7, windowDays = 14),
                DayTrend(TrendKey.Sleep, "h", sleep, headline = 7.2, count = 7, windowDays = 14),
                DayTrend(TrendKey.Caffeine, "mg", caffeine, headline = 145.0, count = 7, windowDays = 14),
            ),
        fasts =
            listOf(
                FastBar(Instant.parse("2026-11-25T20:00:00Z"), hours = 16.4, targetHours = 16, met = true),
                FastBar(Instant.parse("2026-11-23T19:30:00Z"), hours = 12.6, targetHours = 16, met = false),
                FastBar(Instant.parse("2026-11-21T21:00:00Z"), hours = 18.1, targetHours = 18, met = true),
            ),
    )
}

/** One reading a day at 08:00 UTC from 2026-11-13. */
private fun daily(values: DoubleArray): List<TrendSample> = values.mapIndexed { i, value ->
    TrendSample(Instant.parse("2026-11-13T08:00:00Z").plus(Duration.ofDays(i.toLong())), value)
}
