package com.fernandocorreia.khepri.feature.nutrition.data.repository

import com.fernandocorreia.khepri.core.api.model.MealPlanDetailDto
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.database.snapshot.AccountSnapshots
import com.fernandocorreia.khepri.core.database.snapshot.Snapshot
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.macroOverage
import com.fernandocorreia.khepri.feature.nutrition.data.remote.toMealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlanEdit
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanWrite
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.MealPlanRepository
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

@Singleton
internal class MealPlanRepositoryImpl
@Inject
constructor(private val remote: MealPlanRemote, private val snapshots: AccountSnapshots) : MealPlanRepository {
    @Suppress("AccountStateNeedsCleaner") // Counts of writes by plan id; the plans are in AccountSnapshots.
    private val pages = ConcurrentHashMap<String, MemoryPage<MealPlanDetailDto, MealPlan>>()

    override fun observe(planId: String): Flow<Cached<MealPlan>?> = page(planId).observe()

    override suspend fun refresh(planId: String): Outcome<Unit> = page(planId).read { remote.plan(planId) }

    override suspend fun edit(planId: String, change: MealPlanEdit, confirmOverage: Boolean): Outcome<PlanWrite> =
        when (val answer = remote.send(planId, change, confirmOverage)) {
            is Outcome.Err -> answer.error.macroOverage()?.let { Outcome.Ok(PlanWrite.Over(it)) } ?: answer
            is Outcome.Ok -> {
                val left = answer.value
                page(planId).changed()
                // A read that fails leaves the plan as it was on screen, marked as not the newest.
                if (left != null) page(planId).show(left) else refresh(planId)
                Outcome.Ok(PlanWrite.Saved)
            }
        }

    private fun page(planId: String) =
        // Not getOrPut, which can make two pages for one plan, each counting its own writes.
        pages.computeIfAbsent(planId) {
            MemoryPage(
                snapshots,
                Snapshot("meal_plan:$planId", MealPlanDetailDto.serializer(), MealPlanDetailDto::toMealPlan),
            )
        }
}
