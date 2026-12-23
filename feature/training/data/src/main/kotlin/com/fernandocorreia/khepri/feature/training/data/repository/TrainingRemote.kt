package com.fernandocorreia.khepri.feature.training.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.TrainingApi
import com.fernandocorreia.khepri.core.api.model.PlanDetailDto
import com.fernandocorreia.khepri.core.api.model.PlanSummaryDto
import com.fernandocorreia.khepri.core.api.model.TrainingWeekDto
import com.fernandocorreia.khepri.core.common.AccountClock
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.map
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.training.data.local.StoredTraining
import com.fernandocorreia.khepri.feature.training.data.remote.toDto
import com.fernandocorreia.khepri.feature.training.data.remote.toPlan
import com.fernandocorreia.khepri.feature.training.data.remote.toWeek
import com.fernandocorreia.khepri.feature.training.domain.model.TrainingIntake
import com.fernandocorreia.khepri.feature.training.domain.model.WeekRequest
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import retrofit2.Response

/** The server's plan and week as they are stored; an answer this build cannot map is a failure, not a value. */
internal class TrainingRemote
@Inject
constructor(private val api: TrainingApi, @AccountClock private val clock: Clock) {
    /** The followed plan, the others and this week. [shown] is what is on screen now. */
    suspend fun everything(shown: StoredTraining?): Outcome<StoredTraining> =
        when (val answer = apiCall { api.listPlans() }) {
            is Outcome.Ok -> firstOf(answer.value.plans, shown)
            is Outcome.Err -> answer
        }

    suspend fun plan(id: String): Outcome<PlanDetailDto> = plan { api.getPlan(id) }

    /** Follows a saved plan; answers its newest version. */
    suspend fun followed(id: String): Outcome<PlanDetailDto> = plan { api.activatePlan(id) }

    suspend fun created(intake: TrainingIntake): Outcome<PlanDetailDto> = plan { api.createPlan(intake.toDto()) }

    suspend fun week(): Outcome<TrainingWeekDto> = week { api.getTrainingWeek() }

    suspend fun saveWeek(request: WeekRequest, next: Boolean): Outcome<TrainingWeekDto> = week {
        api.setTrainingWeek(request.toDto(), TrainingApi.WeekSetTrainingWeek.NEXT.takeIf { next })
    }

    suspend fun resetWeek(next: Boolean): Outcome<TrainingWeekDto> = week {
        api.resetTrainingWeek(TrainingApi.WeekResetTrainingWeek.NEXT.takeIf { next })
    }

    /** The server lists the followed plan first. */
    private suspend fun firstOf(plans: List<PlanSummaryDto>, shown: StoredTraining?): Outcome<StoredTraining> {
        val first = plans.firstOrNull() ?: return Outcome.Ok(StoredTraining())
        return coroutineScope {
            val week = async { week() }
            val plan = plan(first.id)
            if (plan is Outcome.Err) week.cancel()
            plan.map { StoredTraining(it, plans.drop(1), week.await().orKept(shown, it.id)) }
        }
    }

    /** A week that could not be read leaves the one on screen, while it is still this week and this plan's. */
    private fun Outcome<TrainingWeekDto>.orKept(shown: StoredTraining?, planId: String): TrainingWeekDto? =
        when (this) {
            is Outcome.Ok -> value
            is Outcome.Err -> {
                val today = LocalDate.now(clock)
                shown
                    ?.takeIf { it.plan?.id == planId }
                    ?.week
                    ?.takeIf { today >= it.weekStart && today < it.weekStart.plusWeeks(1) }
            }
        }

    private suspend fun plan(call: suspend () -> Response<PlanDetailDto>): Outcome<PlanDetailDto> =
        apiCall(map = { it.also(PlanDetailDto::toPlan) }, call)

    private suspend fun week(call: suspend () -> Response<TrainingWeekDto>): Outcome<TrainingWeekDto> =
        apiCall(map = { it.also(TrainingWeekDto::toWeek) }, call)
}
