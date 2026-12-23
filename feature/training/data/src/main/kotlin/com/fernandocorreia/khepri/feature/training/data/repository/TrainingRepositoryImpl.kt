package com.fernandocorreia.khepri.feature.training.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.TrainingApi
import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.map
import com.fernandocorreia.khepri.feature.training.domain.model.PlanEdit
import com.fernandocorreia.khepri.feature.training.domain.model.Training
import com.fernandocorreia.khepri.feature.training.domain.model.TrainingNotice
import com.fernandocorreia.khepri.feature.training.domain.model.newest
import com.fernandocorreia.khepri.feature.training.domain.repository.TrainingRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

/** iOS `TrainingStore`, over [TrainingShelf]. */
internal class TrainingRepositoryImpl
@Inject
constructor(
    private val api: TrainingApi,
    private val remote: TrainingRemote,
    private val shelf: TrainingShelf,
    private val holder: HeldTraining,
    private val writes: AccountWrites,
) : TrainingRepository {
    override fun observe(): Flow<Cached<Training>?> = shelf.observe()

    override suspend fun refresh(): Outcome<Unit> = holder.signedIn { account -> writes.run { shelf.load(account) } }

    override suspend fun loadPlan(planId: String): Outcome<Unit> = holder.signedIn { shelf.read(it, planId) }

    override suspend fun follow(planId: String): Outcome<Unit> = holder.signedIn { account ->
        remote
            .followed(planId)
            .also { if (it is Outcome.Err) fail(account, it.error) }
            .map { shelf.follow(account, it) }
    }

    override suspend fun edit(version: String, change: PlanEdit): Outcome<Boolean> = holder.signedIn { account ->
        val isFirst = holder.change(account) { it.copy(isEditing = true) }
        if (isFirst) editAlone(account, version, change) else Outcome.Ok(false)
    }

    private suspend fun editAlone(account: String, version: String, change: PlanEdit): Outcome<Boolean> {
        val result =
            try {
                send(account, version, change)
            } finally {
                holder.change(account) { it.copy(isEditing = false) }
            }
        if (result is Outcome.Err) fail(account, result.error)
        if (result == Outcome.Ok(true)) shelf.rereadWeek(account)
        return result
    }

    /** What is painted from disk may be an old version, so nothing is changed before the server said what is newest. */
    private suspend fun send(account: String, version: String, change: PlanEdit): Outcome<Boolean> {
        val loaded = if (holder.held.value.stored == null) shelf.load(account) else Outcome.Ok(Unit)
        val held = holder.held.value
        val plan = held.stored?.plan
        return when {
            held.stored == null && loaded is Outcome.Err -> loaded
            plan == null || plan.id != held.replacedBy.newest(version) -> {
                holder.change(account) { it.copy(notice = TrainingNotice.ChangedElsewhere) }
                Outcome.Ok(false)
            }
            else -> api.edit(plan.id, change).map { edited -> shelf.show(account, plan.id, edited).let { true } }
        }
    }

    private fun fail(account: String, error: AppError) {
        holder.change(account) { it.copy(notice = TrainingNotice.Failed(error)) }
    }
}
