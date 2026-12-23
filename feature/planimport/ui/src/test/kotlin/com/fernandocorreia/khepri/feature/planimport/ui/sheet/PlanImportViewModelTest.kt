package com.fernandocorreia.khepri.feature.planimport.ui.sheet

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PlanKind
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.feature.planimport.domain.SavedPlans
import com.fernandocorreia.khepri.feature.planimport.domain.model.MAX_PLAN_BYTES
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealDraft
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealEdit
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealSave
import com.fernandocorreia.khepri.feature.planimport.domain.model.PlanDrafts
import com.fernandocorreia.khepri.feature.planimport.domain.model.PlanOverage
import com.fernandocorreia.khepri.feature.planimport.domain.model.PlanSource
import com.fernandocorreia.khepri.feature.planimport.domain.model.WorkoutDraft
import com.fernandocorreia.khepri.feature.planimport.domain.model.WorkoutEdit
import com.fernandocorreia.khepri.feature.planimport.ui.FakeNavigator
import com.fernandocorreia.khepri.feature.planimport.ui.PlanImportHarness
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

@OptIn(ExperimentalCoroutinesApi::class)
class PlanImportViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val bus = FakeDataChangeBus()
    private val harness = PlanImportHarness(bus)
    private val repository = harness.repository
    private val navigator = FakeNavigator()
    private val saved = SavedStateHandle()
    private val watching = CoroutineScope(SupervisorJob())
    private val effects = mutableListOf<PlanImportEffect>()

    private val ready = previewWorkout.copy(days = previewWorkout.days.take(1))
    private val refused = AppError.FieldValidation("Invalid", mapOf("plan" to "Fix Monday."))

    private fun model(expecting: PlanKind = PlanKind.Workout, saved: SavedStateHandle = this.saved) =
        PlanImportViewModel(Sheet.PlanImport(expecting), harness.actions, navigator, saved).also { model ->
            watching.launch(main.dispatcher) { model.effects.collect { effects += it } }
            settle()
        }

    private fun settle() = main.dispatcher.scheduler.runCurrent()

    private fun PlanImportViewModel.send(event: PlanImportEvent) {
        onEvent(event)
        settle()
    }

    private fun PlanImportViewModel.pick(kind: PlanSource.Kind = PlanSource.Kind.File) =
        send(PlanImportEvent.Picked(PlanSource("content://plan", kind)))

    private fun PlanImportViewModel.edit(edit: MealEdit) = send(PlanImportEvent.EditMeal(edit))

    private val PlanImportViewModel.workout: WorkoutDraft
        get() = (state.value.page as ImportPage.Workout).draft

    private val PlanImportViewModel.meal: MealDraft
        get() = (state.value.page as ImportPage.Meal).draft

    private val MealDraft.food: MealDraft.Food
        get() = days[0].meals[0].foods[0]

    /** A meal plan under review, opened from Nutrition. */
    private fun reviewingMeal(draft: MealDraft = previewMeal): PlanImportViewModel {
        repository.parseResult = Outcome.Ok(PlanDrafts(meal = draft))
        return model(PlanKind.Meal).also { it.pick() }
    }

    @AfterEach fun stop() = watching.cancel()

    @Test
    fun `a plan of the kind expected is reviewed without a note`() {
        val model = model()
        model.pick()
        assertEquals(PlanImportUiState(ImportPage.Workout(previewWorkout)), model.state.value)
        assertEquals(listOf("content://plan" to PlanKind.Workout), repository.parsed)
    }

    @Test
    fun `another kind than expected says where it will be`() {
        val model = model(PlanKind.Meal)
        model.pick()
        assertEquals(listOf(ImportNote.OtherKind(PlanKind.Workout)), model.state.value.notes)
    }

    @Test
    fun `two plans are reviewed in turn, the expected one first, and either can be skipped`() {
        repository.parseResult = Outcome.Ok(PlanDrafts(ready, previewMeal))
        val model = model(PlanKind.Meal)
        model.pick()
        assertEquals(previewMeal, model.meal)
        assertEquals(listOf(ImportNote.TwoPlans), model.state.value.notes)
        assertFalse(model.state.value.isLast)
        model.send(PlanImportEvent.Close)
        assertEquals(ready, model.workout)
        assertEquals(listOf(ImportNote.OtherKind(PlanKind.Workout)), model.state.value.notes)
        assertTrue(model.state.value.isLast && navigator.closed.isEmpty())
        model.send(PlanImportEvent.Save)
        assertEquals(listOf(Sheet.PlanImport(PlanKind.Meal)), navigator.closed)
        assertEquals(listOf(DataScope.Training), bus.emitted)
        val plan = SavedPlans.Plan(PlanKind.Workout, ready.name, from = PlanKind.Meal)
        assertEquals(listOf(plan), harness.savedPlans.plans.value)
        assertTrue(repository.meals.isEmpty())
    }

    @Test
    fun `both plans are saved, one after the other, before the sheet closes`() {
        repository.parseResult = Outcome.Ok(PlanDrafts(ready, previewMeal))
        val model = model()
        model.pick()
        model.send(PlanImportEvent.Save)
        assertEquals(
            PlanImportUiState(ImportPage.Meal(previewMeal), listOf(ImportNote.OtherKind(PlanKind.Meal))),
            model.state.value,
        )
        assertTrue(navigator.closed.isEmpty())
        model.send(PlanImportEvent.Save)
        assertEquals(1, navigator.closed.size)
        assertEquals(listOf(DataScope.Training, DataScope.Nutrition), bus.emitted)
        assertEquals(setOf(ready.name, previewMeal.name), harness.savedPlans.plans.value.map { it.name }.toSet())
    }

    @Test
    fun `why the second plan could not be read is said beside the first`() {
        repository.parseResult = Outcome.Ok(PlanDrafts(workout = ready, unread = "Page 3 is blurred."))
        val model = model()
        model.pick()
        assertEquals(listOf(ImportNote.Unread("Page 3 is blurred.")), model.state.value.notes)
    }

    @Test
    fun `while a file is read nothing closes the sheet or starts another`() {
        val gate = CompletableDeferred<Unit>().also { repository.parseGate = it }
        val model = model()
        model.pick()
        assertEquals(ImportBusy.Reading, model.state.value.busy)
        assertTrue(model.state.value.isHeld)
        model.pick()
        model.send(PlanImportEvent.Back)
        model.send(PlanImportEvent.Close)
        assertEquals(1, repository.parsed.size)
        assertTrue(navigator.closed.isEmpty())
        gate.complete(Unit)
        settle()
        assertNull(model.state.value.busy)
        assertEquals(previewWorkout, model.workout)
    }

    @Test
    fun `a file that cannot be used says why and another can be picked`() {
        val model = model()
        harness.files.readable = false
        model.pick()
        assertEquals(ImportProblem.UnreadableFile, model.state.value.problem)
        model.pick(PlanSource.Kind.Photo)
        assertEquals(ImportProblem.UnreadablePhoto, model.state.value.problem)
        harness.files.readable = true
        harness.files.size = MAX_PLAN_BYTES + 1
        model.pick()
        assertEquals(ImportProblem.TooLarge, model.state.value.problem)
        harness.files.size = 1
        repository.parseResult = Outcome.Err(refused)
        model.pick()
        assertEquals(ImportProblem.Failed(refused), model.state.value.problem)
        assertFalse(model.state.value.isHeld)
        repository.parseResult = Outcome.Ok(PlanDrafts(ready))
        model.pick()
        assertNull(model.state.value.problem)
    }

    @Test
    fun `Back closes the start but asks before it drops a draft`() {
        val model = model()
        model.send(PlanImportEvent.Back)
        assertEquals(1, navigator.closed.size)
        model.pick()
        model.send(PlanImportEvent.Back)
        assertTrue(model.state.value.confirmsDiscard)
        model.send(PlanImportEvent.KeepChecking)
        assertFalse(model.state.value.confirmsDiscard)
        assertEquals(1, navigator.closed.size)
        model.send(PlanImportEvent.Back)
        model.send(PlanImportEvent.Discard)
        assertEquals(2, navigator.closed.size)
    }

    @Test
    fun `a workout saves as edited once it is ready, and only once`() {
        val gate = CompletableDeferred<Unit>().also { repository.saveGate = it }
        val model = model()
        model.pick()
        model.send(PlanImportEvent.Save)
        assertTrue(repository.workouts.isEmpty(), "a day has no weekday yet")
        model.send(PlanImportEvent.EditWorkout(WorkoutEdit.Weekday(previewWorkout.days[1].id, "Friday")))
        repeat(2) { model.send(PlanImportEvent.Save) }
        assertEquals(ImportBusy.Saving, model.state.value.busy)
        assertEquals(listOf("Monday", "Friday"), repository.workouts.single().days.map { it.weekday })
        gate.complete(Unit)
        settle()
        assertEquals(1, navigator.closed.size)
    }

    @Test
    fun `a save under way lands though the sheet is gone`() {
        val gate = CompletableDeferred<Unit>().also { repository.saveGate = it }
        repository.parseResult = Outcome.Ok(PlanDrafts(ready))
        val model = model()
        model.pick()
        model.send(PlanImportEvent.Save)
        model.viewModelScope.cancel()
        gate.complete(Unit)
        settle()
        assertEquals(listOf(DataScope.Training), bus.emitted)
        assertEquals(listOf(ready.name), harness.savedPlans.plans.value.map { it.name })
    }

    @Test
    fun `a refused workout stays as it was, with the reason`() {
        repository.parseResult = Outcome.Ok(PlanDrafts(ready))
        repository.workoutResult = Outcome.Err(refused)
        val model = model()
        model.pick()
        model.send(PlanImportEvent.Save)
        assertEquals(
            PlanImportUiState(ImportPage.Workout(ready), problem = ImportProblem.Failed(refused)),
            model.state.value,
        )
        assertTrue(navigator.closed.isEmpty() && bus.emitted.isEmpty())
    }

    @Test
    fun `only a change that moves a total asks for new ones`() {
        val model = reviewingMeal()
        model.edit(MealEdit.Name("Lean"))
        assertTrue(repository.previews.isEmpty())
        repository.previewResult = { Outcome.Ok(it.copy(canConfirm = false)) }
        model.edit(MealEdit.Mode(MealDraft.EASY))
        assertEquals("Lean" to MealDraft.EASY, repository.previews.single().let { it.name to it.mode })
        assertFalse(model.meal.canConfirm)
    }

    @Test
    fun `typed grams are asked about once the typing stops`() {
        val model = reviewingMeal()
        val id = previewMeal.food.id
        listOf(1.0, 15.0, 150.5).forEach { model.edit(MealEdit.Grams(id, it)) }
        assertTrue(repository.previews.isEmpty())
        main.dispatcher.scheduler.advanceTimeBy(501)
        assertEquals(listOf(150.5), repository.previews.map { it.food.grams })
    }

    @Test
    fun `cleared grams are asked about only once the field is left`() {
        val model = reviewingMeal()
        repository.previewResult = { Outcome.Ok(it.copy(days = previewMeal.days)) }
        model.edit(MealEdit.Grams(previewMeal.food.id, null))
        main.dispatcher.scheduler.advanceTimeBy(5_000)
        assertTrue(repository.previews.isEmpty())
        model.send(PlanImportEvent.NumberLeft)
        assertEquals(previewMeal.food.grams, model.meal.food.grams, "worked out again from the file's amount")
        model.send(PlanImportEvent.NumberLeft)
        assertEquals(1, repository.previews.size)
    }

    @Test
    fun `what is typed while totals are on their way is kept and counted`() {
        val gate = CompletableDeferred<Unit>().also { repository.previewGate = it }
        val model = reviewingMeal()
        repository.previewResult = { Outcome.Ok(it.copy(canConfirm = false)) }
        model.edit(MealEdit.Mode(MealDraft.EASY))
        model.edit(MealEdit.Name("Typed meanwhile"))
        gate.complete(Unit)
        settle()
        assertEquals("Typed meanwhile", model.meal.name)
        assertEquals(listOf("Autumn cut", "Typed meanwhile"), repository.previews.map { it.name })
        assertFalse(model.meal.canConfirm)
    }

    @Test
    fun `new totals keep the rows' ids, and clear an old problem`() {
        val model = reviewingMeal()
        repository.previewResult = { Outcome.Err(AppError.Network(interrupted = false)) }
        model.edit(MealEdit.Mode(MealDraft.EASY))
        assertEquals(ImportProblem.Failed(AppError.Network(false)), model.state.value.problem)
        repository.previewResult = { sent ->
            Outcome.Ok(sent.copy(days = sent.days.map { MealDraft.Day(it.label, it.meals, it.weekday) }))
        }
        model.edit(MealEdit.Mode(MealDraft.ADVANCED))
        assertNull(model.state.value.problem)
        assertEquals(previewMeal.days.map { it.id }, model.meal.days.map { it.id })
    }

    @Test
    fun `over its target, the plan is saved once confirmed`() {
        val over = PlanOverage(canConfirm = true, days = emptyList())
        val model = reviewingMeal()
        repository.mealResult = Outcome.Ok(MealSave.Over(over))
        model.send(PlanImportEvent.Save)
        assertEquals(over, model.state.value.overage)
        assertEquals(1, repository.previews.size, "the totals are refreshed under the question")
        model.send(PlanImportEvent.CloseOverage)
        assertNull(model.state.value.overage)
        assertTrue(navigator.closed.isEmpty())

        model.send(PlanImportEvent.Save)
        repository.mealResult = Outcome.Ok(MealSave.Saved)
        model.send(PlanImportEvent.SaveAnyway)
        assertEquals(listOf(false, false, true), repository.meals.map { it.second })
        assertNull(model.state.value.overage)
        assertEquals(listOf(DataScope.Nutrition), bus.emitted)
        assertEquals(1, navigator.closed.size)
    }

    @Test
    fun `a refusal shows the corrected draft and the reason`() {
        val model = reviewingMeal()
        val corrected = previewMeal.copy(canConfirm = false, days = previewMeal.days.map { it.copy(id = "server") })
        repository.mealResult = Outcome.Ok(MealSave.Refused(refused, corrected))
        model.send(PlanImportEvent.Save)
        assertFalse(model.meal.canConfirm)
        assertEquals(previewMeal.days.map { it.id }, model.meal.days.map { it.id })
        assertEquals(ImportProblem.Failed(refused), model.state.value.problem)
        assertTrue(repository.previews.isEmpty())
    }

    @Test
    fun `why a save failed outlives the refresh after it`() {
        val model = reviewingMeal()
        repository.mealResult = Outcome.Err(refused)
        model.send(PlanImportEvent.Save)
        assertEquals(1, repository.previews.size)
        assertEquals(ImportProblem.Failed(refused), model.state.value.problem)
    }

    @Test
    fun `without a target nothing is saved`() {
        val model = reviewingMeal(previewMeal.copy(hasTarget = false))
        model.send(PlanImportEvent.Save)
        assertTrue(repository.meals.isEmpty())
    }

    @Test
    fun `a sign-out under a save says nothing`() {
        val model = reviewingMeal()
        repository.mealResult = Outcome.Err(AppError.SignedOut)
        model.send(PlanImportEvent.Save)
        assertNull(model.state.value.problem)
        assertTrue(repository.previews.isEmpty())
    }

    @Test
    fun `a photo taken is read, even by a process started since`() {
        model().send(PlanImportEvent.TakePhoto)
        assertEquals(listOf(PlanImportEffect.OpenCamera("content://capture/1")), effects)
        val restored = model(saved = saved)
        restored.send(PlanImportEvent.CameraClosed(taken = true))
        assertEquals("content://capture/1", repository.parsed.single().first)
        assertEquals(listOf("content://capture/1"), harness.captures.discarded)
        restored.send(PlanImportEvent.CameraClosed(taken = true))
        assertEquals(1, repository.parsed.size)
    }

    @Test
    fun `a camera closed without a photo, or missing, leaves nothing behind`() {
        val model = model()
        model.send(PlanImportEvent.TakePhoto)
        model.send(PlanImportEvent.CameraClosed(taken = false))
        assertEquals(1, harness.captures.discarded.size)
        assertNull(model.state.value.problem)
        model.send(PlanImportEvent.TakePhoto)
        model.send(PlanImportEvent.CameraMissing)
        assertEquals(2, harness.captures.discarded.size)
        assertEquals(ImportProblem.NoCamera, model.state.value.problem)
        harness.captures.full = true
        model.send(PlanImportEvent.TakePhoto)
        assertEquals(ImportProblem.UnreadablePhoto, model.state.value.problem)
        assertEquals(2, effects.size)
    }
}
