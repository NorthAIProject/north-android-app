package com.fernandocorreia.khepri.feature.friends.ui.workout

import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.friends.domain.model.CardExercise
import com.fernandocorreia.khepri.feature.friends.domain.model.WorkoutPage
import com.fernandocorreia.khepri.feature.friends.ui.components.previewPushDay
import com.fernandocorreia.khepri.feature.friends.ui.components.previewRun
import java.time.ZoneOffset

/** Shared by previews and tests. */
internal val previewWorkouts =
    ProfileWorkoutsUiState(
        ZoneOffset.UTC,
        PageState(Loadable.Content(WorkoutPage(listOf(previewPushDay, previewRun), previewRun.endedAt, shared = true))),
    )

internal val previewWorkout =
    ProfileWorkoutUiState(
        previewPushDay.name,
        author = "Ana Maria Reis",
        ZoneOffset.UTC,
        PageState(
            Loadable.Content(
                previewPushDay.copy(
                    exercises =
                        previewPushDay.exercises +
                            CardExercise("Incline dumbbell fly", 3, 270.0, "15 kg × 6", isRecord = true) +
                            CardExercise("Plank", 1, 0.0, null, isRecord = false)
                )
            )
        ),
    )
