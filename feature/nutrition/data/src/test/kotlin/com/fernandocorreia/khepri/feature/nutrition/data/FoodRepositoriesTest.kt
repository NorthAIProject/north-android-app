package com.fernandocorreia.khepri.feature.nutrition.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PlanMacros
import com.fernandocorreia.khepri.feature.nutrition.data.NutritionServer.Companion.golden
import com.fernandocorreia.khepri.feature.nutrition.data.repository.BodyAndGoalRepositoryImpl
import com.fernandocorreia.khepri.feature.nutrition.data.repository.FoodLogRepositoryImpl
import com.fernandocorreia.khepri.feature.nutrition.data.repository.IngredientRepositoryImpl
import com.fernandocorreia.khepri.feature.nutrition.domain.model.GoalChoice
import com.fernandocorreia.khepri.feature.nutrition.domain.model.Measurements
import com.fernandocorreia.khepri.feature.nutrition.domain.model.NewIngredient
import java.time.Duration
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FoodRepositoriesTest {
    private val server = NutritionServer()
    private val kept = TestSnapshots()

    @After
    fun stop() {
        server.close()
        kept.close()
    }

    private fun log() = FoodLogRepositoryImpl(server.nutrition, kept.snapshots(), kept.clock)

    @Test
    fun `a logged food shows the log it answers, and is never kept on disk`() = runBlocking {
        server.answer("POST nutrition/log/ingredients", golden("nutrition-log"), 201)
        val repository = log()
        assertEquals(Outcome.Ok(Unit), repository.logIngredient("oats", 80.0))
        assertEquals(
            """{"ingredientId":"oats","quantityGrams":80.0}""",
            server.sent("POST nutrition/log/ingredients").single(),
        )
        val shown = requireNotNull(repository.observe().first()).value
        assertEquals(LocalDate.of(2026, 9, 24), shown.date)
        assertEquals("Rolled oats", shown.eaten.single().label)
        assertEquals(80.0, shown.eaten.single().grams)
        assertEquals(2200.0, shown.goal?.calories)
        assertEquals("Your goal fits a maintenance phase.", shown.recommendation)
        assertNull(log().observe().first())
    }

    @Test
    fun `a new day reads its own log`() = runBlocking {
        server.answer("GET nutrition/log", golden("nutrition-log"))
        val repository = log()
        repository.refresh()
        assertEquals(1, repository.observe().first()?.value?.eaten?.size)
        kept.clock.forward(Duration.ofDays(1))
        assertNull(repository.observe().first())
        repository.refresh()
        assertEquals(1, repository.observe().first()?.value?.eaten?.size)
    }

    @Test
    fun `yesterday's log goes at midnight from a screen that is open`() = runBlocking {
        server.answer("GET nutrition/log", golden("nutrition-log"))
        val repository = log()
        repository.refresh()
        // A second before the next minute, which is when the date is looked at again.
        kept.clock.forward(Duration.ofMillis(60_000 - 1_000 - kept.clock.millis() % 60_000))
        val seen =
            async(Dispatchers.IO) {
                // The clock moves once the log is on screen.
                repository.observe().onEach { if (it != null) kept.clock.forward(Duration.ofDays(1)) }.take(2).toList()
            }
        assertEquals(listOf(1, null), withTimeout(10_000) { seen.await() }.map { it?.value?.eaten?.size })
    }

    @Test
    fun `ingredients are searched, added and deleted`() = runBlocking {
        val repository = IngredientRepositoryImpl(server.nutrition, server.capture)
        server.answer("GET nutrition/ingredients?q=oat", golden("nutrition-ingredients"))
        val oats = (repository.search("oat") as Outcome.Ok).value.single()
        assertEquals("Rolled oats", oats.name)
        assertEquals(PlanMacros(379.0, 13.2, 67.7, 6.5), oats.per100g)
        server.answer("GET nutrition/ingredients", golden("nutrition-ingredients"))
        assertTrue(repository.search("") is Outcome.Ok)

        val one = golden("nutrition-ingredients").substringAfter('[').substringBeforeLast(']')
        server.answer("POST nutrition/ingredients", one, 201)
        assertEquals(Outcome.Ok(Unit), repository.create(NewIngredient("Bread", PlanMacros(250.0, 9.0, 49.0, 3.0))))
        assertEquals(
            """{"name":"Bread","per100g":{"calories":250.0,"proteinG":9.0,"fatG":3.0,"carbG":49.0}}""",
            server.sent("POST nutrition/ingredients").single(),
        )
        server.empty("DELETE nutrition/ingredients/x")
        assertEquals(Outcome.Ok(Unit), repository.delete("x"))
    }

    @Test
    fun `a sentence is read into foods, with what was left out`() = runBlocking {
        server.answer("POST capture/foods", golden("foods"))
        val repository = IngredientRepositoryImpl(server.nutrition, server.capture)
        val meal = (repository.read("chicken") as Outcome.Ok).value
        assertEquals("""{"text":"chicken"}""", server.sent("POST capture/foods").single())
        val (chicken, egg, dragonfruit) = meal.foods
        assertEquals("11111111-1111-1111-1111-111111111111", chicken.ingredientId)
        assertNull(egg.ingredientId)
        assertTrue(egg.uncertain)
        assertTrue(dragonfruit.candidates.isEmpty())
        assertEquals(listOf("a glass of water"), meal.unparsed)
    }

    @Test
    fun `the goal is worked out from the measurements, and neither is kept on disk`() = runBlocking {
        val repository = BodyAndGoalRepositoryImpl(server.calculator, kept.snapshots())
        server.answer("PUT calculator/biometrics", golden("calculator"))
        val body = Measurements(72.0, 175.0, LocalDate.of(1990, 5, 1), Measurements.FEMALE)
        assertEquals(Outcome.Ok(Unit), repository.save(body))
        assertEquals(
            """{"weightKg":72.0,"heightCm":175.0,"dateOfBirth":"1990-05-01","sex":"female"}""",
            server.sent("PUT calculator/biometrics").single(),
        )
        val shown = requireNotNull(repository.observe().first()).value
        assertEquals(body, shown.measurements)
        assertEquals(GoalChoice("moderate", "maintenance", "moderate_carb"), shown.goal?.choice)
        assertEquals(2274.0, shown.goal?.maintenance)
        server.answer("POST calculator/plan", golden("calculator"), 201)
        repository.workOut(GoalChoice("light", "cutting", "low_carb"))
        assertEquals(
            """{"activityLevel":"light","goal":"cutting","macroSplit":"low_carb"}""",
            server.sent("POST calculator/plan").single(),
        )
        assertNull(BodyAndGoalRepositoryImpl(server.calculator, kept.snapshots()).observe().first())
    }
}
