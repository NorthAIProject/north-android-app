package com.fernandocorreia.khepri.feature.training.ui

import com.fernandocorreia.khepri.core.common.ExerciseCatalog
import com.fernandocorreia.khepri.core.model.ExerciseArtwork
import com.fernandocorreia.khepri.core.model.ExerciseDetail
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route

class FakeNavigator : Navigator {
    val pushed = mutableListOf<Route>()
    val closed = mutableListOf<Route>()

    override fun open(destination: AppDestination) = Unit

    override fun open(link: String): Boolean = true

    override fun push(route: Route) {
        pushed += route
    }

    override fun pop() = Unit

    override fun close(route: Route) {
        closed += route
    }

    override fun popToRoot() = Unit

    override fun select(tab: AppTab) = Unit
}

class FakeExerciseCatalog(var answer: Outcome<ExerciseDetail> = Outcome.Ok(pushUp)) : ExerciseCatalog {
    val asked = mutableListOf<String>()

    override suspend fun exercise(slug: String): Outcome<ExerciseDetail> {
        asked += slug
        return answer
    }
}

/** A square with a hole and a triangle: enough to see the even-odd fill and a second pose. */
val artwork =
    ExerciseArtwork(24, listOf("M2 2H22V22H2ZM8 8H16V16H8Z", "M12 2L22 22H2Z"), credit = "Drawn by Someone, CC BY 4.0")

val pushUp =
    ExerciseDetail(
        slug = "push-up",
        name = "Push-Up",
        primaryMuscles = listOf("chest"),
        secondaryMuscles = listOf("triceps", "shoulders"),
        category = "strength",
        equipment = "none",
        difficulty = "beginner",
        instructions = "Lie face down with your hands shoulder-width apart. Push up until your arms are straight.",
        videoUrl = "https://youtu.be/example",
        art = artwork,
    )
