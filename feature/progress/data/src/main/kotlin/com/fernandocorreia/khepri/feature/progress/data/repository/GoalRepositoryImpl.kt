package com.fernandocorreia.khepri.feature.progress.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.GoalsApi
import com.fernandocorreia.khepri.core.api.model.GoalStatusRequestDto
import com.fernandocorreia.khepri.core.api.model.GoalUpdateRequestDto
import com.fernandocorreia.khepri.core.api.model.MilestoneRequestDto
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.core.network.apiCallUnit
import com.fernandocorreia.khepri.feature.progress.data.remote.toGoal
import com.fernandocorreia.khepri.feature.progress.data.remote.toGoalDetail
import com.fernandocorreia.khepri.feature.progress.data.remote.toRequest
import com.fernandocorreia.khepri.feature.progress.data.remote.wire
import com.fernandocorreia.khepri.feature.progress.domain.model.Goal
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalChange
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalDetail
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalDraft
import com.fernandocorreia.khepri.feature.progress.domain.repository.GoalRepository
import javax.inject.Inject

/** iOS `GoalsService`. */
internal class GoalRepositoryImpl @Inject constructor(private val api: GoalsApi) : GoalRepository {
    override suspend fun goals(): Outcome<List<Goal>> =
        apiCall(map = { list -> list.goals.map { it.toGoal() } }) { api.listGoals() }

    override suspend fun goal(id: String): Outcome<GoalDetail> =
        apiCall(map = { it.toGoalDetail() }) { api.getGoal(id) }

    override suspend fun create(draft: GoalDraft): Outcome<Unit> =
        apiCall(map = {}) { api.createGoal(draft.toRequest()) }

    override suspend fun update(id: String, draft: GoalDraft): Outcome<Unit> =
        apiCall(map = {}) { api.updateGoal(id, draft.toRequest()) }

    override suspend fun change(id: String, change: GoalChange): Outcome<Unit> =
        when (change) {
            is GoalChange.SetStatus ->
                apiCall(map = {}) { api.setGoalStatus(id, GoalStatusRequestDto(change.status.wire)) }
            is GoalChange.AddMilestone ->
                apiCall(map = {}) { api.addMilestone(id, MilestoneRequestDto(change.title.trim())) }
            is GoalChange.MarkMilestone ->
                apiCall(map = {}) {
                    api.setMilestoneStatus(
                        id,
                        change.id,
                        GoalStatusRequestDto(if (change.done) "completed" else "open"),
                    )
                }
            is GoalChange.EditMilestone ->
                apiCall(map = {}) {
                    api.updateMilestone(
                        id,
                        change.id,
                        MilestoneRequestDto(change.title.trim(), change.due?.toString()),
                    )
                }
            is GoalChange.DeleteMilestone -> apiCallUnit { api.deleteMilestone(id, change.id) }
            is GoalChange.AddNote ->
                apiCall(map = {}) { api.addGoalUpdate(id, GoalUpdateRequestDto(change.text.trim(), change.progress)) }
        }

    override suspend fun delete(id: String): Outcome<Unit> = apiCallUnit { api.deleteGoal(id) }
}
