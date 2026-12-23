package com.fernandocorreia.khepri.feature.planimport.ui.generate

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealIntake
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealIntakeStart
import com.fernandocorreia.khepri.feature.planimport.domain.usecase.BuildMealPlan
import com.fernandocorreia.khepri.feature.planimport.ui.FakeNavigator
import com.fernandocorreia.khepri.feature.planimport.ui.PlanImportHarness
import com.fernandocorreia.khepri.feature.planimport.ui.sheet.ImportPage
import com.fernandocorreia.khepri.feature.planimport.ui.sheet.ImportProblem
import com.fernandocorreia.khepri.feature.planimport.ui.sheet.PlanReviewEvent
import com.fernandocorreia.khepri.feature.planimport.ui.sheet.previewMeal
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class MealBuildViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val bus = FakeDataChangeBus()
    private val harness = PlanImportHarness(bus)
    private val builder = harness.builder
    private val navigator = FakeNavigator()
    private val saved = SavedStateHandle()
    private val watching = CoroutineScope(SupervisorJob())
    private val offline = AppError.Network(interrupted = false)
    private val last = MealIntake("cutting", 5, 3, "low_carb", listOf("dairy", "peanuts"), "Quick breakfasts")

    private fun open() =
        MealBuildViewModel(harness.loadIntake, harness.build, harness.reviewing, navigator, saved, bus).also { model ->
            watching.launch(main.dispatcher) { model.state.collect {} }
            settle()
        }

    private fun settle() = main.dispatcher.scheduler.runCurrent()

    private fun MealBuildViewModel.send(vararg events: MealBuildEvent) = events.forEach {
        onEvent(it)
        settle()
    }

    @AfterEach fun stop() = watching.cancel()

    @Test
    fun `it opens with the last answers, and one tap builds from them`() {
        builder.start = Outcome.Ok(MealIntakeStart(hasTarget = true, last))
        val model = open()
        assertEquals("dairy, peanuts", model.state.value.form.exclusions)
        model.send(MealBuildEvent.Build)
        assertEquals(listOf(last), builder.asked)
        assertEquals(ImportPage.Meal(previewMeal), model.state.value.review.page)
        model.send(MealBuildEvent.Review(PlanReviewEvent.Save))
        assertEquals(listOf(previewMeal to false), harness.repository.meals)
        assertEquals(listOf<Route>(Sheet.BuildMealPlan), navigator.closed)
    }

    @Test
    fun `the last answers never replace what was typed meanwhile`() {
        builder.gate = CompletableDeferred()
        builder.start = Outcome.Ok(MealIntakeStart(hasTarget = true, last))
        val model = open()
        model.send(MealBuildEvent.Exclusions("mushrooms"))
        builder.gate?.complete(Unit)
        settle()
        assertEquals("mushrooms", model.state.value.form.exclusions)
        assertEquals(3, open().state.value.form.days)
    }

    @Test
    fun `foods to leave out are split on commas, semicolons and lines`() {
        val form = MealBuildForm(exclusions = "dairy, peanuts;mushrooms\n\n blue cheese ,", notes = " cheap ")
        assertEquals(listOf("dairy", "peanuts", "mushrooms", "blue cheese"), form.toIntake().exclusions)
        assertEquals("cheap", form.toIntake().notes)
    }

    @Test
    fun `a build that failed says why and keeps the answers`() {
        val model = open()
        builder.draft = Outcome.Err(offline)
        model.send(MealBuildEvent.Days(6), MealBuildEvent.Build)
        assertEquals(ImportProblem.Failed(offline), model.state.value.review.problem)
        assertEquals(6, model.state.value.form.days)
        assertNull(model.state.value.review.busy)
        assertFalse(model.state.value.review.isHeld)
    }

    @Test
    fun `answers that could not be read leave a form that still builds`() {
        builder.start = Outcome.Err(offline)
        val model = open()
        assertEquals(ImportProblem.Failed(offline), model.state.value.review.problem)
        model.send(MealBuildEvent.Build)
        assertEquals(ImportPage.Meal(previewMeal), model.state.value.review.page)
    }

    @Test
    fun `without a target it builds nothing until one is worked out`() {
        builder.start = Outcome.Ok(MealIntakeStart(hasTarget = false, null))
        val model = open()
        model.send(MealBuildEvent.Build, MealBuildEvent.SetGoal)
        assertEquals(emptyList<MealIntake>(), builder.asked)
        assertEquals(listOf<Route>(Route.BodyAndGoal), navigator.pushed)
        builder.start = Outcome.Ok(MealIntakeStart(hasTarget = true, null))
        bus.changed(DataScope.Nutrition)
        settle()
        assertEquals(true, model.state.value.hasTarget)
    }

    @Test
    fun `while it builds nothing else is taken, and Back waits`() {
        val model = open()
        builder.gate = CompletableDeferred()
        model.send(MealBuildEvent.Build, MealBuildEvent.Days(7), MealBuildEvent.Build)
        model.send(MealBuildEvent.Review(PlanReviewEvent.Back), MealBuildEvent.Review(PlanReviewEvent.Close))
        assertTrue(model.state.value.review.isHeld)
        assertEquals(1, builder.asked.size)
        assertEquals(3, model.state.value.form.days)
        assertEquals(emptyList<Route>(), navigator.closed)
    }
}
