package com.fernandocorreia.khepri.feature.friends.ui.components

import com.fernandocorreia.khepri.feature.friends.domain.model.CardExercise
import com.fernandocorreia.khepri.feature.friends.domain.model.Person
import com.fernandocorreia.khepri.feature.friends.domain.model.WorkoutCard
import java.time.Instant

/** Shared by previews and tests. */
internal val previewPushDay =
    WorkoutCard(
        id = "s1",
        name = "Push day",
        endedAt = Instant.parse("2026-10-20T18:30:00Z"),
        seconds = 3600,
        sets = 9,
        volumeKg = 3200.5,
        meters = null,
        records = 2,
        exercises =
            listOf(
                CardExercise("Bench press", 4, 1600.0, "102.5 kg × 5", isRecord = true),
                CardExercise("Overhead press", 3, 900.0, "60 kg × 6", isRecord = false),
            ),
    )

internal val previewRun =
    WorkoutCard(
        id = "s2",
        name = "Running",
        endedAt = Instant.parse("2026-10-18T07:30:00Z"),
        seconds = 1920,
        sets = 0,
        volumeKg = 0.0,
        meters = 5200.0,
        records = 0,
        exercises = emptyList(),
    )

internal val previewAna = Person("a", "Ana Maria Reis", "ana_runs")
internal val previewBo = Person("b", "Bo", null)
