package com.fernandocorreia.khepri.feature.progress.ui

import com.fernandocorreia.khepri.feature.progress.domain.model.ActiveDay
import com.fernandocorreia.khepri.feature.progress.domain.model.AreaWeeks
import com.fernandocorreia.khepri.feature.progress.domain.model.AreasByWeek
import com.fernandocorreia.khepri.feature.progress.domain.model.ComparedWindow
import com.fernandocorreia.khepri.feature.progress.domain.model.Comparison
import com.fernandocorreia.khepri.feature.progress.domain.model.Consistency
import com.fernandocorreia.khepri.feature.progress.domain.model.LabelledChart
import com.fernandocorreia.khepri.feature.progress.domain.model.LabelledSeries
import com.fernandocorreia.khepri.feature.progress.domain.model.MetricDetail
import com.fernandocorreia.khepri.feature.progress.domain.model.Timeline
import com.fernandocorreia.khepri.feature.progress.domain.model.TimelineEntry
import com.fernandocorreia.khepri.feature.progress.domain.model.TimelineFilter
import com.fernandocorreia.khepri.feature.progress.domain.model.UsualBand
import java.time.Instant
import java.time.LocalDate

fun metric() =
    MetricDetail(
        label = "Sleep",
        rangeLabel = "Last 7 days",
        headline = "7.3 h",
        trend = "Up 5%",
        note = "average a night",
        chart =
            LabelledChart(
                listOf("Sat", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri"),
                listOf(LabelledSeries("Sleep", listOf(7.2, 6.8, 7.9, 7.4, 0.0, 7.6, 7.3))),
            ),
        usual = UsualBand(6.6, 7.8, "Your usual is 7.2 h a night. Most nights this week were inside it."),
        comparison = Comparison(ComparedWindow("This window", "7.3 h", 100), ComparedWindow("Before", "7.0 h", 95)),
        highlights = listOf("Best night: Monday, 7.9 h."),
        isFromHealth = false,
    )

fun emptyMetric() =
    metric()
        .copy(
            headline = "–",
            trend = null,
            note = "",
            chart = null,
            usual = null,
            comparison = null,
            highlights = emptyList(),
            isFromHealth = true,
        )

fun areas() =
    AreasByWeek(
        areas =
            listOf(
                AreaWeeks("body", "Body", 72, "OK", listOf(60, 64, 58, 70, 75, 71, 69, 72)),
                AreaWeeks("mind", "Mind", 88, "Good", listOf(null, null, 80, 82, null, 85, 90, 88)),
                AreaWeeks("training", "Training", 41, "Needs work", listOf(90, 88, 91, 60, 55, 52, 48, 41)),
                AreaWeeks("nutrition", "Nutrition", null, "", List(8) { null }),
            ),
        focus = listOf("Sleep before midnight", "Two strength sessions"),
    )

/** Twelve weeks from a Monday, ending on the Friday [CLOCK] is at. */
fun consistency(): Consistency {
    val first = LocalDate.of(2026, 8, 31)
    val days =
        List(82) { index ->
            ActiveDay(
                first.plusDays(index.toLong()),
                trained = index % 7 in setOf(0, 2, 4) && index != 30,
                checkedIn = index % 5 != 0 && index > 20,
            )
        }
    return Consistency(
        days = days,
        currentStreak = 1,
        longestStreak = 14,
        longestGap = 3,
        bestWeek = 6,
        thisWeek = 4,
        usualPerWeek = 4.5,
        checkInStreak = 9,
    )
}

fun firstWeek() =
    Consistency(
        days = consistency().days.map { it.copy(trained = false, checkedIn = false) },
        currentStreak = 0,
        longestStreak = 0,
        longestGap = 0,
        bestWeek = 0,
        thisWeek = 0,
        usualPerWeek = null,
        checkInStreak = 0,
    )

val KINDS =
    listOf(
        TimelineFilter(null, "Everything", 5),
        TimelineFilter("workout", "Workouts", 1),
        TimelineFilter("checkin", "Check-ins", 2),
        TimelineFilter("meal", "Meals", 2),
    )

fun timeline(isCut: Boolean = false) =
    Timeline(
        entries =
            listOf(
                TimelineEntry(
                    "Meal",
                    Instant.parse("2026-11-20T11:40:00Z"),
                    "Chicken and rice",
                    "640 kcal, 48 g protein",
                ),
                TimelineEntry("Check-in", Instant.parse("2026-11-20T08:05:00Z"), "Mood 4, energy 3", "Slept well."),
                TimelineEntry("Workout", Instant.parse("2026-11-19T18:10:00Z"), "Push day", "52 minutes, 14 sets"),
                TimelineEntry("Meal", Instant.parse("2026-11-19T12:30:00Z"), "Lentil soup", ""),
                TimelineEntry("Check-in", Instant.parse("2026-11-18T21:15:00Z"), "Mood 3, energy 2", ""),
            ),
        filters = KINDS,
        isCut = isCut,
    )

fun emptyTimeline() = Timeline(emptyList(), KINDS.take(1).map { it.copy(count = 0) }, isCut = false)
