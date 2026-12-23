package com.fernandocorreia.khepri.feature.nutrition.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PlanMacros
import com.fernandocorreia.khepri.core.model.PlanOverage
import com.fernandocorreia.khepri.feature.nutrition.data.NutritionServer.Companion.golden
import com.fernandocorreia.khepri.feature.nutrition.data.repository.MealPlanRemote
import com.fernandocorreia.khepri.feature.nutrition.data.repository.MealPlanRepositoryImpl
import com.fernandocorreia.khepri.feature.nutrition.data.repository.MealPlansRepositoryImpl
import com.fernandocorreia.khepri.feature.nutrition.domain.model.DayTarget
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlanEdit
import com.fernandocorreia.khepri.feature.nutrition.domain.model.NewMealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.model.NewPortion
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanMode
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanWrite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MealPlanRepositoryTest {
    private val server = NutritionServer()
    private val kept = TestSnapshots()
    private val id = "33333333-bbbb-bbbb-bbbb-333333333333"
    private val read = "GET nutrition/plans/$id"
    private val repository = MealPlanRepositoryImpl(MealPlanRemote(server.nutrition), kept.snapshots())

    @After
    fun stop() {
        server.close()
        kept.close()
    }

    private suspend fun shown(): MealPlan? = repository.observe(id).first()?.value

    private fun named(name: String) = golden("nutrition-plan-with-options").replace("Plano do nutricionista", name)

    @Test
    fun `an imported plan keeps its options, its words and its advice, and nothing on disk`() = runBlocking {
        server.answer(read, golden("nutrition-plan-with-options").replace("Beber 2 L de água por dia.", "  Beber.\\n"))
        assertEquals(Outcome.Ok(Unit), repository.refresh(id))
        val plan = requireNotNull(shown())
        assertEquals("Beber.", plan.notes)
        assertEquals("mid_carb", plan.carbType)
        val meal = plan.days.single().meals.single()
        assertEquals(listOf("Opção 1", "Opção 2"), meal.options.map { it.label })
        assertEquals(listOf(1, 2), meal.options.map { it.place })
        val cod = meal.alternatives.single().portions.single()
        assertEquals("peixe branco à vontade", cod.source)
        assertTrue(cod.estimated)
        // A new process has nothing to show until the server answers.
        assertNull(MealPlanRepositoryImpl(MealPlanRemote(server.nutrition), kept.snapshots()).observe(id).first())
    }

    @Test
    fun `a blank advice is none, and a day's own target is read`() = runBlocking {
        server.answer(read, golden("nutrition-plan-with-options").replace("Beber 2 L de água por dia.", " "))
        repository.refresh(id)
        assertNull(shown()?.notes)
        server.answer(
            read,
            golden("nutrition-plan-with-options")
                .replaceFirst(
                    Regex(""""weekday": ?1"""),
                    """"weekday":1,"carbG":120,"fatG":50""",
                ),
        )
        repository.refresh(id)
        assertEquals(DayTarget(DayTarget.Carbs.Grams(120.0), fatG = 50.0), shown()?.days?.single()?.own)
    }

    @Test
    fun `a refused write is sent again as it was, once`() = runBlocking {
        val call = "POST nutrition/meals/m/ingredients/batch"
        server.answer(call, golden("nutrition-overage"), 409)
        val change = MealPlanEdit.AddPortions("m", listOf(NewPortion("oats", 50.0)))

        val over = (repository.edit(id, change, confirmOverage = false) as Outcome.Ok).value as PlanWrite.Over
        assertTrue(over.overage.canConfirm)
        assertEquals(
            listOf(PlanOverage.Excess(PlanOverage.Macro.Carbs, 14, 54, 40)),
            over.overage.days.single().excesses,
        )
        server.answer(call, golden("nutrition-portions"), 201)
        server.answer(read, named("Fresh"))
        assertEquals(Outcome.Ok(PlanWrite.Saved), repository.edit(id, change, confirmOverage = true))
        val line = """{"portions":[{"ingredientId":"oats","quantityGrams":50.0}],"confirmOverage":"""
        assertEquals(listOf(line + "false}", line + "true}"), server.sent(call))
        // The answer has only the portions, so the plan is read again.
        assertEquals("Fresh", shown()?.name)
    }

    @Test
    fun `a conflict that is no overage is an ordinary failure`() = runBlocking {
        server.answer("PUT nutrition/plan-days/d", """{"error":{"message":"No."}}""", 409)
        val answer = repository.edit(id, MealPlanEdit.ChangeDay("d", DayTarget()), confirmOverage = false)
        assertTrue((answer as Outcome.Err).error is AppError.Conflict)
    }

    @Test
    fun `an edit of a plan that is gone keeps it on screen`() = runBlocking {
        server.answer(read, named("Mine"))
        repository.refresh(id)
        val answer = repository.edit(id, MealPlanEdit.RemoveDay("gone"), confirmOverage = false)
        assertTrue(answer is Outcome.Err)
        assertEquals("Mine", shown()?.name)
    }

    @Test
    fun `a read that began before an edit does not bring the old plan back`() = runBlocking {
        server.answer(read, named("Old"))
        repository.refresh(id)
        val gate = server.hold(read)
        val slow = async(Dispatchers.IO) { repository.refresh(id) }
        while (server.sent(read).size < 2) kotlinx.coroutines.delay(5)
        server.answer("POST nutrition/plans/$id/days", named("New"), 201)
        assertEquals(
            Outcome.Ok(PlanWrite.Saved),
            repository.edit(id, MealPlanEdit.AddDay(null), confirmOverage = false),
        )
        server.answer(read, named("New"))
        gate.countDown()
        slow.await()
        assertEquals("New", shown()?.name)
        assertEquals("{}", server.sent("POST nutrition/plans/$id/days").single())
    }

    @Test
    fun `a day's target is sent as asked`() = runBlocking {
        server.answer("PUT nutrition/plan-days/d", named("New"))
        val band = DayTarget(DayTarget.Carbs.Band("high_carb"), proteinG = 120.0)
        repository.edit(id, MealPlanEdit.ChangeDay("d", band), confirmOverage = false)
        assertEquals(
            """{"carbType":"high_carb","proteinG":120.0,"confirmOverage":false}""",
            server.sent("PUT nutrition/plan-days/d").single(),
        )
    }

    @Test
    fun `a sign-out leaves nothing to show`() = runBlocking {
        server.answer(read, named("Mine"))
        repository.refresh(id)
        kept.signOut()
        assertNull(shown())
    }

    @Test
    fun `a new plan sends what its mode takes, and a deleted one leaves the list`() = runBlocking {
        val plans = MealPlansRepositoryImpl(server.nutrition, kept.snapshots())
        server.answer("POST nutrition/plans", golden("nutrition-plan"), 201)
        assertEquals(
            Outcome.Ok(Unit),
            plans.create(
                NewMealPlan("Week", PlanMode.Advanced, "custom", customCarbPct = 40.0, weekdays = listOf(1, 0))
            ),
        )
        assertEquals(
            """{"name":"Week","planType":"custom","mode":"advanced","customCarbPct":40.0,"weekdays":[1,0]}""",
            server.sent("POST nutrition/plans").single(),
        )
        server.answer("GET nutrition/plans", golden("nutrition-plans"))
        plans.refresh()
        val listed = requireNotNull(plans.observe().first()).value.single()
        assertEquals("Training days" to PlanMode.Advanced, listed.name to listed.mode)
        server.empty("DELETE nutrition/plans/${listed.id}")
        server.answer("GET nutrition/plans", """{"plans":[]}""")
        assertEquals(Outcome.Ok(Unit), plans.delete(listed.id))
        assertEquals(emptyList<Any>(), plans.observe().first()?.value)
    }

    @Test
    fun `the options are the server's bands`() = runBlocking {
        server.answer("GET nutrition/plan-options", golden("nutrition-plan-options"))
        val options = (MealPlansRepositoryImpl(server.nutrition, kept.snapshots()).options() as Outcome.Ok).value
        assertEquals(PlanMacros(2190.0, 130.0, 260.0, 70.0), options.target)
        assertEquals(listOf("mid_carb", "custom"), options.carbTypes.map { it.id })
        assertEquals(92.3, options.carbTypes.first().aboutGrams)
    }
}
