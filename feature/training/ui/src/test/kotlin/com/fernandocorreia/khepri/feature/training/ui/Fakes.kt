package com.fernandocorreia.khepri.feature.training.ui

import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.common.ExerciseCatalog
import com.fernandocorreia.khepri.core.model.ExerciseArtwork
import com.fernandocorreia.khepri.core.model.ExerciseDetail
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.feature.training.domain.model.PlanEdit
import com.fernandocorreia.khepri.feature.training.domain.model.Training
import com.fernandocorreia.khepri.feature.training.domain.repository.TrainingRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow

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

/** [refreshed] is what a refresh leaves in [training]; [gate] holds each refresh until it completes. */
class FakeTrainingRepository : TrainingRepository {
    val training = MutableStateFlow<Cached<Training>?>(null)
    var refreshed: Cached<Training>? = null
    var refreshResult: Outcome<Unit> = Outcome.Ok(Unit)
    var gate: CompletableDeferred<Unit>? = null
    var refreshes = 0
    val followed = mutableListOf<String>()

    override fun observe() = training

    override suspend fun refresh(): Outcome<Unit> {
        refreshes++
        gate?.await()
        refreshed?.let { training.value = it }
        return refreshResult
    }

    override suspend fun loadPlan(planId: String): Outcome<Unit> = Outcome.Ok(Unit)

    override suspend fun follow(planId: String): Outcome<Unit> {
        followed += planId
        return Outcome.Ok(Unit)
    }

    override suspend fun edit(version: String, change: PlanEdit): Outcome<Boolean> = Outcome.Ok(true)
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
