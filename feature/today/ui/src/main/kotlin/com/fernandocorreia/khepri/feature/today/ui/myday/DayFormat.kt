package com.fernandocorreia.khepri.feature.today.ui.myday

import com.fernandocorreia.khepri.feature.today.domain.model.Activity
import com.fernandocorreia.khepri.feature.today.domain.model.Caffeine
import com.fernandocorreia.khepri.feature.today.domain.model.Day
import com.fernandocorreia.khepri.feature.today.domain.model.Food
import com.fernandocorreia.khepri.feature.today.domain.model.Vitals
import java.util.Locale

// The arithmetic behind My Day's cards and sheets (iOS `DayMath`), kept out of the composables so it is tested on the
// JVM. Text that needs a string resource returns the resource or the numbers; the composables format it.

/** [value] over [goal], held to 0..1; no goal reads empty. */
internal fun fraction(value: Double, goal: Double): Double = if (goal > 0) (value / goal).coerceIn(0.0, 1.0) else 0.0

/** A duration as iOS writes it: "7h 13m", or "45m" under an hour. */
internal sealed interface DurationText {
    data class HoursMinutes(val hours: Int, val minutes: Int) : DurationText

    data class Minutes(val minutes: Int) : DurationText
}

internal fun duration(minutes: Int): DurationText {
    val hours = minutes / MINUTES_PER_HOUR
    val rest = minutes % MINUTES_PER_HOUR
    return if (hours == 0) DurationText.Minutes(rest) else DurationText.HoursMinutes(hours, rest)
}

/** A running time as a clock: 766 minutes reads "12:46". Digits are always Latin, as iOS's `%d:%02d`. */
internal fun clock(minutes: Int): String =
    String.format(Locale.ROOT, "%d:%02d", minutes / MINUTES_PER_HOUR, minutes % MINUTES_PER_HOUR)

/** Move, exercise and stand against their goals. */
internal fun activityRings(activity: Activity): List<Double> =
    listOf(activity.move, activity.exercise, activity.stand).map { fraction(it.value, it.goal) }

/** Protein, carbs and fat against the plan. Without a plan every ring reads empty: there is nothing to have met. */
internal fun macroRings(food: Food): List<Double> =
    listOf(
        fraction(food.proteinG, food.goal?.proteinG ?: 0.0),
        fraction(food.carbG, food.goal?.carbG ?: 0.0),
        fraction(food.fatG, food.goal?.fatG ?: 0.0),
    )

/** The day's caffeine against the limit, as iOS's caffeine vital draws it. */
internal fun caffeineFraction(caffeine: Caffeine): Double =
    fraction(caffeine.totalMg.toDouble(), caffeine.limitMg.toDouble())

/** The vitals strip's three gauges: energy out of 100 %, daylight out of an hour, screen time out of four hours. */
internal data class VitalGauges(val energy: Double, val daylight: Double, val screen: Double)

internal fun vitalGauges(vitals: Vitals): VitalGauges =
    VitalGauges(
        energy = fraction((vitals.energyPercent ?: 0).toDouble(), PERCENT),
        daylight = fraction((vitals.daylightMinutes ?: 0).toDouble(), DAYLIGHT_GOAL_MINUTES),
        screen = fraction((vitals.screenMinutes ?: 0).toDouble(), SCREEN_SCALE_MINUTES),
    )

/** The strip shows only when the server sent at least one vital. */
internal fun Vitals.hasAny(): Boolean = energyPercent != null || daylightMinutes != null || screenMinutes != null

/** What the fast sheet offers: end the running fast, start one, or nothing on a past day. */
internal enum class FastControls {
    End,
    Start,
    None,
}

internal fun fastControls(day: Day): FastControls =
    when {
        !day.isToday -> FastControls.None
        day.fast?.endedAt == null && day.fast != null -> FastControls.End
        else -> FastControls.Start
    }

/** iOS's start presets, in hours. */
internal val FAST_PRESETS: List<Int> = listOf(12, 16, 18, 24)

/** The nutrients card names at most this many missing ones. */
internal const val MISSING_ON_CARD = 3

private const val MINUTES_PER_HOUR = 60
private const val PERCENT = 100.0
private const val DAYLIGHT_GOAL_MINUTES = 60.0
private const val SCREEN_SCALE_MINUTES = 240.0
