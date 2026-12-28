package com.fernandocorreia.khepri.feature.nutrition.domain

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PlanOverage
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.nutrition.domain.model.LoggedPlate
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealOption
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlanEdit
import com.fernandocorreia.khepri.feature.nutrition.domain.model.NewMealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanDay
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanMeal
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanMode
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanOptions
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanWrite
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.FoodLogRepository
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.MealPlanRepository
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.MealPlansRepository
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.EditMealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.LoadLoggableMeals
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.LogIngredient
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.NutritionWrites
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class NutritionWritesTest {
    private val bus = FakeDataChangeBus()
    private val writes: AccountWrites = immediateAccountWrites()

    @Test
    fun `logged food changes nutrition and the day, a failure nothing`() = runTest {
        val log = FakeLog()
        LogIngredient(log, NutritionWrites(writes, bus))("oats", 50.0)
        assertEquals(listOf(DataScope.Nutrition, DataScope.Day), bus.emitted)
        log.answer = Outcome.Err(AppError.InvalidResponse)
        LogIngredient(log, NutritionWrites(writes, bus))("oats", 50.0)
        assertEquals(2, bus.emitted.size)
    }

    @Test
    fun `a refused edit announces nothing until it is confirmed`() = runTest {
        val over = PlanWrite.Over(PlanOverage(canConfirm = true, days = emptyList()))
        val plan = FakePlan(ArrayDeque(listOf(over, PlanWrite.Saved)))
        val edit = EditMealPlan(plan, writes, bus)
        val change = MealPlanEdit.MealOptional("m", optional = false)

        assertEquals(Outcome.Ok(over), edit("p", change))
        assertEquals(emptyList<DataScope>(), bus.emitted)
        assertEquals(Outcome.Ok(PlanWrite.Saved), edit("p", change, confirmOverage = true))
        assertEquals(listOf(change to false, change to true), plan.sent)
        assertEquals(listOf(DataScope.Nutrition), bus.emitted)
    }

    @Test
    fun `a write to something that is gone has the screens read again`() = runTest {
        val gone = Outcome.Err(AppError.NotFound("not found"))
        val plan = FakePlan(ArrayDeque()).also { it.failure = gone }
        assertEquals(gone, EditMealPlan(plan, writes, bus)("p", MealPlanEdit.RemoveDay("d")))
        assertEquals(listOf(DataScope.Nutrition), bus.emitted)
        val log = FakeLog().also { it.answer = gone }
        LogIngredient(log, NutritionWrites(writes, bus))("oats", 50.0)
        assertEquals(listOf(DataScope.Nutrition, DataScope.Nutrition, DataScope.Day), bus.emitted)
    }

    @Test
    fun `today is the account's day, not the phone's`() = runTest {
        val meal = PlanMeal("Breakfast", listOf(MealOption("wed", 1, 300.0, emptyList())))
        val days = listOf(PlanDay("d", weekday = 3, listOf(meal)), PlanDay("e", weekday = 2, listOf(meal)))
        val plans = FakePlans(listOf(MealPlan("p", "Week", "", "mid_carb", PlanMode.Easy, days)))
        // Tuesday evening in London is already Wednesday in Auckland.
        val clock = Clock.fixed(Instant.parse("2026-12-22T20:00:00Z"), ZoneId.of("Pacific/Auckland"))
        val meals = (LoadLoggableMeals(plans, clock)() as Outcome.Ok).value
        assertEquals(listOf("wed"), meals.map { it.id })
        assertEquals(listOf(null), meals.map { it.weekday })
    }

    private class FakeLog : FoodLogRepository {
        var answer: Outcome<Unit> = Outcome.Ok(Unit)

        override fun observe() = flowOf(null)

        override suspend fun refresh() = answer

        override suspend fun logIngredient(ingredientId: String, grams: Double) = answer

        override suspend fun logMeal(mealId: String) = answer

        override suspend fun logPlate(plate: LoggedPlate) = answer

        override suspend fun delete(entryId: String) = answer
    }

    private class FakePlan(private val answers: ArrayDeque<PlanWrite>) : MealPlanRepository {
        val sent = mutableListOf<Pair<MealPlanEdit, Boolean>>()
        var failure: Outcome.Err? = null

        override fun observe(planId: String) = flowOf(null)

        override suspend fun refresh(planId: String) = Outcome.Ok(Unit)

        override suspend fun edit(planId: String, change: MealPlanEdit, confirmOverage: Boolean): Outcome<PlanWrite> {
            sent += change to confirmOverage
            return failure ?: Outcome.Ok(answers.removeFirst())
        }
    }

    private class FakePlans(private val all: List<MealPlan>) : MealPlansRepository {
        override fun observe() = flowOf(null)

        override suspend fun refresh() = Outcome.Ok(Unit)

        override suspend fun options() = Outcome.Ok(PlanOptions(maxDays = 7, carbTypes = emptyList()))

        override suspend fun create(plan: NewMealPlan) = Outcome.Ok(Unit)

        override suspend fun delete(planId: String) = Outcome.Ok(Unit)

        override suspend fun everyPlan() = Outcome.Ok(all)
    }
}
