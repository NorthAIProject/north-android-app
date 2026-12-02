package com.fernandocorreia.khepri.feature.today.ui.myday

import com.fernandocorreia.khepri.feature.today.domain.model.Activity
import com.fernandocorreia.khepri.feature.today.domain.model.BmiCategory
import com.fernandocorreia.khepri.feature.today.domain.model.Body
import com.fernandocorreia.khepri.feature.today.domain.model.Caffeine
import com.fernandocorreia.khepri.feature.today.domain.model.Day
import com.fernandocorreia.khepri.feature.today.domain.model.DayFast
import com.fernandocorreia.khepri.feature.today.domain.model.DayMilestone
import com.fernandocorreia.khepri.feature.today.domain.model.DaySleep
import com.fernandocorreia.khepri.feature.today.domain.model.FastPhase
import com.fernandocorreia.khepri.feature.today.domain.model.Food
import com.fernandocorreia.khepri.feature.today.domain.model.MacroGoal
import com.fernandocorreia.khepri.feature.today.domain.model.Nutrients
import com.fernandocorreia.khepri.feature.today.domain.model.Ring
import com.fernandocorreia.khepri.feature.today.domain.model.SleepBlock
import com.fernandocorreia.khepri.feature.today.domain.model.Vitals
import com.fernandocorreia.khepri.feature.today.domain.model.Water
import com.fernandocorreia.khepri.feature.today.domain.model.Workouts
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
        timeline = emptyList(),
        checkIn = null,
        milestones = listOf(DayMilestone("dentist", "Dentist", 4, 0.67, due = false)),
    )
}
