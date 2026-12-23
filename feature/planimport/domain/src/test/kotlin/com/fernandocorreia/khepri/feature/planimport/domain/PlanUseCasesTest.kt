package com.fernandocorreia.khepri.feature.planimport.domain

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.BackgroundGrace
import com.fernandocorreia.khepri.core.common.PhotoCaptures
import com.fernandocorreia.khepri.core.common.PickedFiles
import com.fernandocorreia.khepri.core.common.SharedFlowDataChangeBus
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.core.model.PlanKind
import com.fernandocorreia.khepri.core.model.PlanMacros
import com.fernandocorreia.khepri.core.model.PlanOverage
import com.fernandocorreia.khepri.feature.planimport.domain.model.FoundPlan
import com.fernandocorreia.khepri.feature.planimport.domain.model.MAX_PLAN_BYTES
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealDraft
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealIntake
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealIntakeStart
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealSave
import com.fernandocorreia.khepri.feature.planimport.domain.model.PlanDrafts
import com.fernandocorreia.khepri.feature.planimport.domain.model.PlanReading
import com.fernandocorreia.khepri.feature.planimport.domain.model.PlanSource
import com.fernandocorreia.khepri.feature.planimport.domain.model.WorkoutDraft
import com.fernandocorreia.khepri.feature.planimport.domain.repository.MealPlanBuilder
import com.fernandocorreia.khepri.feature.planimport.domain.repository.PlanImportRepository
import com.fernandocorreia.khepri.feature.planimport.domain.usecase.BuildMealPlan
import com.fernandocorreia.khepri.feature.planimport.domain.usecase.ReadPlan
import com.fernandocorreia.khepri.feature.planimport.domain.usecase.SaveMealPlan
import com.fernandocorreia.khepri.feature.planimport.domain.usecase.SaveWorkoutPlan
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlanUseCasesTest {
    private val meal = mealDraft(listOf("Lunch" to listOf(food("Rice"))))
    private val workout = workoutDraft("Monday")
    private val refused = AppError.FieldValidation("Invalid", mapOf("file" to "Locked"))

    private val files =
        object : PickedFiles {
            var size = 10L
            var file: PickedFile? = PickedFile("content://f", "plan.pdf", "application/pdf", 10)
            val released = mutableListOf<PickedFile>()

            override suspend fun read(uri: String, photo: Boolean) = file?.copy(uri = uri, size = size)

            override suspend fun release(file: PickedFile) {
                released += file
            }
        }
    private val discarded = mutableListOf<String>()
    private val captures =
        object : PhotoCaptures {
            override suspend fun create() = "content://capture"

            override suspend fun discard(uri: String) {
                discarded += uri
            }
        }
    private val repository =
        object : PlanImportRepository {
            var parse: suspend () -> Outcome<PlanDrafts> = { Outcome.Ok(PlanDrafts(workout = workout)) }
            var workoutSave: Outcome<Unit> = Outcome.Ok(Unit)
            var mealSave: Outcome<MealSave> = Outcome.Ok(MealSave.Saved)

            override suspend fun parse(file: PickedFile, expecting: PlanKind) = parse()

            override suspend fun saveWorkout(draft: WorkoutDraft) = workoutSave

            override suspend fun previewMeal(draft: MealDraft) = Outcome.Ok(draft)

            override suspend fun saveMeal(draft: MealDraft, confirmOverage: Boolean) = mealSave
        }
    private val graces = mutableListOf<String>()
    private val grace =
        object : BackgroundGrace {
            override suspend fun <T> run(name: String, work: suspend () -> T): T {
                graces += name
                return work()
            }

            override fun heldSince(since: Instant) = false
        }
    private val read = ReadPlan(files, captures, repository, grace)
    private val changes = mutableListOf<DataScope>()

    private fun TestScope.bus() =
        SharedFlowDataChangeBus().also { bus ->
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { bus.changes.collect { changes += it } }
        }

    private fun source(kind: PlanSource.Kind) = PlanSource("content://capture", kind)

    @Test
    fun `every plan in a file is found, the expected kind first`() {
        val both = PlanDrafts(workout, meal)
        assertEquals(listOf(PlanKind.Meal, PlanKind.Workout), both.plans(PlanKind.Meal).map { it.kind })
        assertEquals(listOf(PlanKind.Workout, PlanKind.Meal), both.plans(PlanKind.Workout).map { it.kind })
        assertEquals(listOf(FoundPlan.Meal(meal)), PlanDrafts(meal = meal).plans(PlanKind.Workout))
    }

    @Test
    fun `a read file is released and a capture deleted`() = runTest {
        assertEquals(PlanReading.Found(PlanDrafts(workout)), read(source(PlanSource.Kind.Capture), PlanKind.Workout))
        assertEquals(1, files.released.size)
        assertEquals(listOf("content://capture"), discarded)
        assertEquals(listOf("Plan import"), graces)
    }

    @Test
    fun `a picked file is never discarded, whatever the server says`() = runTest {
        repository.parse = { Outcome.Err(refused) }
        assertEquals(PlanReading.Failed(refused), read(source(PlanSource.Kind.File), PlanKind.Workout))
        assertEquals(1, files.released.size)
        assertTrue(discarded.isEmpty())
    }

    @Test
    fun `a file over the limit is not sent, one at it is`() = runTest {
        var sent = 0
        repository.parse = { Outcome.Ok(PlanDrafts(workout)).also { sent++ } }
        files.size = MAX_PLAN_BYTES + 1
        assertEquals(PlanReading.TooLarge, read(source(PlanSource.Kind.File), PlanKind.Workout))
        assertEquals(0 to 1, sent to files.released.size)
        files.size = MAX_PLAN_BYTES
        read(source(PlanSource.Kind.File), PlanKind.Workout)
        assertEquals(1, sent)
    }

    @Test
    fun `what the phone cannot open says whether it was a photo`() = runTest {
        files.file = null
        assertEquals(PlanReading.Unreadable(false), read(source(PlanSource.Kind.File), PlanKind.Meal))
        assertEquals(PlanReading.Unreadable(true), read(source(PlanSource.Kind.Photo), PlanKind.Meal))
        assertEquals(PlanReading.Unreadable(true), read(source(PlanSource.Kind.Capture), PlanKind.Meal))
        assertEquals(1, discarded.size)
    }

    @Test
    fun `a read given up on still cleans up`() = runTest {
        repository.parse = { awaitCancellation() }
        val job = launch { read(source(PlanSource.Kind.Capture), PlanKind.Workout) }
        testScheduler.runCurrent()
        job.cancel()
        testScheduler.runCurrent()
        assertEquals(1 to 1, files.released.size to discarded.size)
    }

    @Test
    fun `a saved workout is announced, a refused one is not`() = runTest {
        val save = SaveWorkoutPlan(repository, AccountWrites(CoroutineScope(coroutineContext)), grace, bus())
        repository.workoutSave = Outcome.Err(refused)
        save(workout)
        assertTrue(changes.isEmpty())
        repository.workoutSave = Outcome.Ok(Unit)
        save(workout)
        testScheduler.runCurrent()
        assertEquals(listOf(DataScope.Training), changes)
    }

    @Test
    fun `a meal plan over its target or refused is not announced`() = runTest {
        val save = SaveMealPlan(repository, AccountWrites(CoroutineScope(coroutineContext)), grace, bus())
        for (answer in listOf(MealSave.Over(PlanOverage(true, emptyList())), MealSave.Refused(refused, meal))) {
            repository.mealSave = Outcome.Ok(answer)
            assertEquals(Outcome.Ok(answer), save(meal, false))
        }
        testScheduler.runCurrent()
        assertTrue(changes.isEmpty())
        repository.mealSave = Outcome.Ok(MealSave.Saved)
        save(meal, true)
        testScheduler.runCurrent()
        assertEquals(listOf(DataScope.Nutrition), changes)
    }

    @Test
    fun `only macros over by half a gram are named, in whole grams`() {
        val day =
            PlanOverage.Day(
                weekday = 1,
                target = PlanMacros(1331.2, 130.0, 40.3, 70.0),
                consumed = PlanMacros(303.2, 130.4, 54.2, 5.2),
                over = PlanMacros(0.0, 0.4, 13.9, 0.0),
            )
        assertEquals(listOf(PlanOverage.Excess(PlanOverage.Macro.Carbs, 14, 54, 40)), day.excesses)
    }

    @Test
    fun `a plan the coach builds keeps the process running, and changes nothing yet`() = runTest {
        val asked = mutableListOf<MealIntake>()
        val builder =
            object : MealPlanBuilder {
                override suspend fun start() = Outcome.Ok(MealIntakeStart(hasTarget = true, last = null))

                override suspend fun build(intake: MealIntake) = Outcome.Ok(meal).also { asked += intake }
            }
        bus()
        val intake = MealIntake("cutting", 2, 3, "low_carb", emptyList(), "")
        assertEquals(
            Outcome.Ok(meal),
            BuildMealPlan(builder, AccountWrites(CoroutineScope(coroutineContext)), grace)(intake),
        )
        assertEquals(listOf(intake), asked)
        assertEquals(listOf("Meal plan"), graces)
        assertEquals(emptyList<DataScope>(), changes)
    }
}
