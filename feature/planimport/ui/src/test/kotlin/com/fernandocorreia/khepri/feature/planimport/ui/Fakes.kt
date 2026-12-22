package com.fernandocorreia.khepri.feature.planimport.ui

import com.fernandocorreia.khepri.core.common.BackgroundGrace
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.PhotoCaptures
import com.fernandocorreia.khepri.core.common.PickedFiles
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.core.model.PlanKind
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.planimport.domain.SavedPlans
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealDraft
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealSave
import com.fernandocorreia.khepri.feature.planimport.domain.model.PlanDrafts
import com.fernandocorreia.khepri.feature.planimport.domain.model.WorkoutDraft
import com.fernandocorreia.khepri.feature.planimport.domain.repository.PlanImportRepository
import com.fernandocorreia.khepri.feature.planimport.domain.usecase.PreviewMealPlan
import com.fernandocorreia.khepri.feature.planimport.domain.usecase.ReadPlan
import com.fernandocorreia.khepri.feature.planimport.domain.usecase.SaveMealPlan
import com.fernandocorreia.khepri.feature.planimport.domain.usecase.SaveWorkoutPlan
import com.fernandocorreia.khepri.feature.planimport.domain.usecase.TakePlanPhoto
import com.fernandocorreia.khepri.feature.planimport.ui.sheet.PlanImportActions
import com.fernandocorreia.khepri.feature.planimport.ui.sheet.previewWorkout
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred

/** Answers with its results, each after its gate when one is set, and records what was sent. */
class FakePlanImportRepository : PlanImportRepository {
    var parseResult: Outcome<PlanDrafts> = Outcome.Ok(PlanDrafts(workout = previewWorkout))
    var workoutResult: Outcome<Unit> = Outcome.Ok(Unit)
    var previewResult: (MealDraft) -> Outcome<MealDraft> = { Outcome.Ok(it) }
    var mealResult: Outcome<MealSave> = Outcome.Ok(MealSave.Saved)

    var parseGate: CompletableDeferred<Unit>? = null
    var previewGate: CompletableDeferred<Unit>? = null
    var saveGate: CompletableDeferred<Unit>? = null

    val parsed = mutableListOf<Pair<String, PlanKind>>()
    val workouts = mutableListOf<WorkoutDraft>()
    val previews = mutableListOf<MealDraft>()
    val meals = mutableListOf<Pair<MealDraft, Boolean>>()

    override suspend fun parse(file: PickedFile, expecting: PlanKind): Outcome<PlanDrafts> {
        parsed += file.uri to expecting
        parseGate?.await()
        return parseResult
    }

    override suspend fun saveWorkout(draft: WorkoutDraft): Outcome<Unit> {
        workouts += draft
        saveGate?.await()
        return workoutResult
    }

    override suspend fun previewMeal(draft: MealDraft): Outcome<MealDraft> {
        previews += draft
        previewGate?.await()
        return previewResult(draft)
    }

    override suspend fun saveMeal(draft: MealDraft, confirmOverage: Boolean): Outcome<MealSave> {
        meals += draft to confirmOverage
        saveGate?.await()
        return mealResult
    }
}

class FakePickedFiles : PickedFiles {
    var readable = true
    var size = 10L

    override suspend fun read(uri: String, photo: Boolean): PickedFile? =
        if (readable) PickedFile(uri, "plan.pdf", "application/pdf", size) else null

    override suspend fun release(file: PickedFile) = Unit
}

class FakePhotoCaptures : PhotoCaptures {
    var made = 0
    var full = false
    val discarded = mutableListOf<String>()

    override suspend fun create(): String? = if (full) null else "content://capture/${++made}"

    override suspend fun discard(uri: String) {
        discarded += uri
    }
}

private object NoGrace : BackgroundGrace {
    override suspend fun <T> run(name: String, work: suspend () -> T): T = work()

    override fun heldSince(since: Instant): Boolean = false
}

/** The real use cases over the fakes. */
class PlanImportHarness(bus: DataChangeBus) {
    val repository = FakePlanImportRepository()
    val files = FakePickedFiles()
    val captures = FakePhotoCaptures()
    val savedPlans = SavedPlans()
    val actions =
        PlanImportActions(
            ReadPlan(files, captures, repository, NoGrace),
            TakePlanPhoto(captures),
            SaveWorkoutPlan(repository, immediateAccountWrites(), NoGrace, bus, savedPlans),
            PreviewMealPlan(repository),
            SaveMealPlan(repository, immediateAccountWrites(), NoGrace, bus, savedPlans),
        )
}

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
