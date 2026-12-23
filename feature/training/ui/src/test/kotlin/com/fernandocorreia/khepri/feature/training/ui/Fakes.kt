package com.fernandocorreia.khepri.feature.training.ui

import com.fernandocorreia.khepri.core.common.BackgroundGrace
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.common.ExerciseCatalog
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.ExerciseArtwork
import com.fernandocorreia.khepri.core.model.ExerciseDetail
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.feature.training.domain.model.ActivityHistory
import com.fernandocorreia.khepri.feature.training.domain.model.ActivityLog
import com.fernandocorreia.khepri.feature.training.domain.model.ExerciseListing
import com.fernandocorreia.khepri.feature.training.domain.model.MuscleHeat
import com.fernandocorreia.khepri.feature.training.domain.model.PlanEdit
import com.fernandocorreia.khepri.feature.training.domain.model.Training
import com.fernandocorreia.khepri.feature.training.domain.model.TrainingIntake
import com.fernandocorreia.khepri.feature.training.domain.model.Week
import com.fernandocorreia.khepri.feature.training.domain.model.WeekRequest
import com.fernandocorreia.khepri.feature.training.domain.model.WeekSuggestion
import com.fernandocorreia.khepri.feature.training.domain.repository.ActivityRepository
import com.fernandocorreia.khepri.feature.training.domain.repository.ExerciseFinder
import com.fernandocorreia.khepri.feature.training.domain.repository.IntakeRepository
import com.fernandocorreia.khepri.feature.training.domain.repository.LibraryRepository
import com.fernandocorreia.khepri.feature.training.domain.repository.MuscleRepository
import com.fernandocorreia.khepri.feature.training.domain.repository.TrainingRepository
import com.fernandocorreia.khepri.feature.training.domain.repository.WeekRepository
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow

class FakeNavigator : Navigator {
    val pushed = mutableListOf<Route>()
    val closed = mutableListOf<Route>()
    val opened = mutableListOf<AppDestination>()

    override fun open(destination: AppDestination) {
        opened += destination
    }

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
    val loaded = mutableListOf<String>()
    var loadResult: Outcome<Unit> = Outcome.Ok(Unit)

    /** Each edit with the version it was made on. */
    val edits = mutableListOf<Pair<String, PlanEdit>>()

    override fun observe() = training

    override suspend fun refresh(): Outcome<Unit> {
        refreshes++
        gate?.await()
        refreshed?.let { training.value = it }
        return refreshResult
    }

    override suspend fun loadPlan(planId: String): Outcome<Unit> {
        loaded += planId
        return loadResult
    }

    override suspend fun follow(planId: String): Outcome<Unit> {
        followed += planId
        return Outcome.Ok(Unit)
    }

    override suspend fun edit(version: String, change: PlanEdit): Outcome<Boolean> {
        edits += version to change
        return Outcome.Ok(true)
    }
}

/** Answers a request with [suggest]; [gates] holds the calls, first in first held, until each completes. */
class FakeWeekRepository : WeekRepository {
    var next: Outcome<Week> = Outcome.Ok(Week(custom = false, sessions = emptyList()))
    var suggest: (WeekRequest) -> Outcome<WeekSuggestion> = { Outcome.Ok(WeekSuggestion(thisWeek, emptyList())) }
    var written: Outcome<Unit> = Outcome.Ok(Unit)
    val gates = ArrayDeque<CompletableDeferred<Unit>>()

    /** Each request with whether it was for next week. */
    val suggested = mutableListOf<Pair<WeekRequest, Boolean>>()
    val saved = mutableListOf<Pair<WeekRequest, Boolean>>()
    val resets = mutableListOf<Boolean>()

    override suspend fun nextWeek(): Outcome<Week> = next

    override suspend fun suggest(request: WeekRequest, next: Boolean): Outcome<WeekSuggestion> {
        suggested += request to next
        val answer = suggest(request)
        gates.removeFirstOrNull()?.await()
        return answer
    }

    override suspend fun save(request: WeekRequest, next: Boolean): Outcome<Unit> {
        saved += request to next
        return written
    }

    override suspend fun reset(next: Boolean): Outcome<Unit> {
        resets += next
        return written
    }
}

/** [gate] holds the last answers back until it completes. */
class FakeIntakeRepository : IntakeRepository {
    var last: Outcome<TrainingIntake?> = Outcome.Ok(null)
    var gate: CompletableDeferred<Unit>? = null
    var reads = 0
    var answer: Outcome<Unit> = Outcome.Ok(Unit)
    val created = mutableListOf<TrainingIntake>()

    override suspend fun latest(): Outcome<TrainingIntake?> {
        reads++
        gate?.await()
        return last
    }

    override suspend fun create(intake: TrainingIntake): Outcome<Unit> {
        created += intake
        return answer
    }
}

/** Runs the work in place. */
object NoGrace : BackgroundGrace {
    override suspend fun <T> run(name: String, work: suspend () -> T): T = work()

    override fun heldSince(since: Instant) = false
}

/** Answers each list with what the test gave it; [gate] holds a search until it completes. */
class FakeExerciseFinder : ExerciseFinder {
    val asked = mutableListOf<String>()
    var fits: Outcome<List<ExerciseListing>> = Outcome.Ok(listOf(listing("push-up", "Push-Up")))
    var found: Outcome<List<ExerciseListing>> = Outcome.Ok(listOf(listing("row", "Bent-Over Row")))
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun suggestions(planId: String, day: Int): Outcome<List<ExerciseListing>> {
        asked += "suggestions $planId $day"
        return fits
    }

    override suspend fun replacements(planId: String, day: Int, index: Int): Outcome<List<ExerciseListing>> {
        asked += "replacements $planId $day $index"
        return fits
    }

    override suspend fun search(query: String, muscle: String?): Outcome<List<ExerciseListing>> {
        asked += listOfNotNull("search", query, muscle).joinToString(" ")
        gate?.await()
        return found
    }
}

/** What a repository of one loaded thing holds: [answer] is what a refresh leaves in [held] when it is one. */
class FakeHeld<T : Any> {
    val held = MutableStateFlow<Cached<T>?>(null)
    var answer: Outcome<T> = Outcome.Err(AppError.Network(interrupted = false))
    var gate: CompletableDeferred<Unit>? = null
    var refreshes = 0

    suspend fun refresh(): Outcome<Unit> {
        refreshes++
        gate?.await()
        return when (val answer = answer) {
            is Outcome.Ok -> Outcome.Ok(Unit).also { held.value = Cached(answer.value, Instant.EPOCH) }
            is Outcome.Err -> answer
        }
    }
}

class FakeLibraryRepository(val page: FakeHeld<List<ExerciseListing>> = FakeHeld()) : LibraryRepository {
    override fun observe() = page.held

    override suspend fun refresh() = page.refresh()
}

class FakeMuscleRepository(val heat: FakeHeld<MuscleHeat> = FakeHeld()) : MuscleRepository {
    override fun observe() = heat.held

    override suspend fun refresh() = heat.refresh()
}

class FakeActivityRepository(val history: FakeHeld<ActivityHistory> = FakeHeld()) : ActivityRepository {
    val logged = mutableListOf<ActivityLog>()
    var written: Outcome<Unit> = Outcome.Ok(Unit)

    override fun observe() = history.held

    override suspend fun refresh() = history.refresh()

    override suspend fun log(activity: ActivityLog): Outcome<Unit> {
        logged += activity
        return written
    }
}

fun listing(slug: String, name: String, hasArt: Boolean = false) =
    ExerciseListing(slug, name, primaryMuscles = listOf("chest"), equipment = "none", hasArt = hasArt)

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
