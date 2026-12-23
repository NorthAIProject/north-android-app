package com.fernandocorreia.khepri.feature.nutrition.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.NutritionApi
import com.fernandocorreia.khepri.core.api.model.MealPlanListDto
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.database.snapshot.AccountSnapshots
import com.fernandocorreia.khepri.core.database.snapshot.Snapshot
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.core.network.apiCallUnit
import com.fernandocorreia.khepri.feature.nutrition.data.remote.toDto
import com.fernandocorreia.khepri.feature.nutrition.data.remote.toMealPlan
import com.fernandocorreia.khepri.feature.nutrition.data.remote.toOptions
import com.fernandocorreia.khepri.feature.nutrition.data.remote.toSummaries
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlanSummary
import com.fernandocorreia.khepri.feature.nutrition.domain.model.NewMealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanOptions
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.MealPlansRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow

@Singleton
internal class MealPlansRepositoryImpl @Inject constructor(private val api: NutritionApi, snapshots: AccountSnapshots) :
    MealPlansRepository {
    private val page =
        MemoryPage(snapshots, Snapshot("meal_plans", MealPlanListDto.serializer(), MealPlanListDto::toSummaries))

    override fun observe(): Flow<Cached<List<MealPlanSummary>>?> = page.observe()

    override suspend fun refresh(): Outcome<Unit> = page.read { plans() }

    override suspend fun options(): Outcome<PlanOptions> =
        apiCall(map = { it.toOptions() }) { api.getMealPlanOptions() }

    override suspend fun create(plan: NewMealPlan): Outcome<Unit> =
        apiCall(map = {}) { api.createMealPlan(plan.toDto()) }.also { page.changed() }

    /** The list is read again before this answers, so a plan deleted is gone from it. */
    override suspend fun delete(planId: String): Outcome<Unit> = apiCallUnit {
        api.deleteMealPlan(planId)
    }
        .also {
            page.changed()
            if (it is Outcome.Ok) refresh()
        }

    override suspend fun everyPlan(): Outcome<List<MealPlan>> =
        when (val list = plans()) {
            is Outcome.Err -> list
            is Outcome.Ok ->
                coroutineScope {
                    val answers = list.value.plans.map { async { plan(it.id) } }.awaitAll()
                    answers.firstOrNull { it is Outcome.Err } as? Outcome.Err
                        ?: Outcome.Ok(answers.mapNotNull { (it as? Outcome.Ok)?.value })
                }
        }

    private suspend fun plans() = apiCall(map = { it.also(MealPlanListDto::toSummaries) }) { api.listMealPlans() }

    private suspend fun plan(id: String): Outcome<MealPlan> = apiCall(map = { it.toMealPlan() }) { api.getMealPlan(id) }
}
