package com.fernandocorreia.khepri.feature.progress.ui

import com.fernandocorreia.khepri.feature.progress.domain.model.AreaScore
import com.fernandocorreia.khepri.feature.progress.domain.model.Change
import com.fernandocorreia.khepri.feature.progress.domain.model.HealthMetric
import com.fernandocorreia.khepri.feature.progress.domain.model.InsightsRange
import com.fernandocorreia.khepri.feature.progress.domain.model.InsightsSummary
import com.fernandocorreia.khepri.feature.progress.domain.model.InsightsWindow
import com.fernandocorreia.khepri.feature.progress.domain.model.PinnedNumber
import com.fernandocorreia.khepri.feature.progress.domain.model.Recovery
import com.fernandocorreia.khepri.feature.progress.domain.model.RecoverySignal
import com.fernandocorreia.khepri.feature.progress.domain.model.UsualState

val WINDOWS =
    listOf(
        InsightsWindow("today", "Today"),
        InsightsWindow("yesterday", "Yesterday"),
        InsightsWindow("week", "Last 7 days"),
        InsightsWindow("month", "Last 30 days"),
        InsightsWindow("quarter", "Last 90 days"),
        InsightsWindow("year", "Last 12 months"),
    )

fun summary(range: String = "week") =
    InsightsSummary(
        range = InsightsRange(range, WINDOWS.first { it.key == range }.label, WINDOWS),
        scores =
            listOf(
                AreaScore("body", "Body", 72, "OK", "Water carried this; sleep duration cost the most.", true),
                AreaScore("mind", "Mind", 88, "Good", "Five check-ins, mood steady.", true),
                AreaScore("progress", "Goals", 45, "Needs work", "One goal is overdue.", true),
                AreaScore("training", "Training", 91, "Good", "Three of three sessions done.", true),
                AreaScore("nutrition", "Nutrition", 0, "", "", false),
            ),
        pinned =
            listOf(
                PinnedNumber("Sleep", "7.3 h", "average a night", Change(1, 4.5), "sleep", SLEEP),
                PinnedNumber("Water", "1.6 L", "a day", Change(-1, 12.0), "water", listOf(1.8, 1.7, 1.2, 1.6, 1.5)),
                PinnedNumber("Check-ins", "5", "this week", null, null, emptyList()),
            ),
        highlights = listOf("Best night: Wednesday, 7.9 h.", "Mood was higher on training days."),
        onTrack = 2,
        judged = 4,
        isEmpty = false,
    )

private val SLEEP = listOf(7.2, 6.8, 7.9, 7.4, 6.9, 7.6, 7.3)

fun emptySummary() =
    summary()
        .copy(
            scores = summary().scores.map { it.copy(points = 0, verdict = "", reason = "", hasData = false) },
            pinned = emptyList(),
            highlights = emptyList(),
            onTrack = 0,
            judged = 0,
            isEmpty = true,
        )

fun health() =
    listOf(
        HealthMetric("steps", "Steps", "11200", listOf(8800.0, 9400.0, 7300.0, 10100.0, 11200.0), UsualState.Above),
        HealthMetric("resting-heart-rate", "Resting heart rate", "52bpm", listOf(53.0, 52.0, 52.0), UsualState.Usual),
        HealthMetric("vo2max", "VO2 max", "44.2", listOf(44.2), null),
    )

fun recovery() =
    Recovery(
        points = 38,
        label = "Under your usual",
        isStrained = true,
        signals =
            listOf(
                RecoverySignal("hrv", "Heart rate variability", "38ms", UsualState.Below),
                RecoverySignal("resting-heart-rate", "Resting heart rate", "60bpm", UsualState.Above),
                RecoverySignal("sleep", "Sleep", "7.5h", UsualState.Usual),
            ),
    )
