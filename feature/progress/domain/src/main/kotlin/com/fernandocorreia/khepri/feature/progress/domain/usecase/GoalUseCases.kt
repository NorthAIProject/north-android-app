package com.fernandocorreia.khepri.feature.progress.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.domain.model.Goal
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalChange
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalDetail
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalDraft
import com.fernandocorreia.khepri.feature.progress.domain.repository.GoalRepository
import javax.inject.Inject
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class LoadGoals @Inject constructor(private val repository: GoalRepository) {
    suspend operator fun invoke(): Outcome<List<Goal>> = repository.goals()
}

class LoadGoal @Inject constructor(private val repository: GoalRepository) {
    suspend operator fun invoke(id: String): Outcome<GoalDetail> = repository.goal(id)
}

/** Creates a goal, or writes over the one with the `id`. Its words are trimmed. */
class SaveGoal
@Inject
constructor(
    private val repository: GoalRepository,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(id: String?, draft: GoalDraft): Outcome<Unit> = writes.run {
        val clean =
            draft.copy(
                title = draft.title.trim(),
                motivation = draft.motivation.trim(),
                success = draft.success.trim(),
            )
        val saved = if (id == null) repository.create(clean) else repository.update(id, clean)
        saved.also { if (it is Outcome.Ok) bus.changed(DataScope.Goals) }
    }
}

/**
 * Changes a goal and reads it again, so what shows is the server's. The answer is null when the change is made but the
 * goal could not be read back. The changes of one screen go one after another.
 */
class ChangeGoal
@Inject
constructor(
    private val repository: GoalRepository,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
) {
    private val turn = Mutex()

    suspend operator fun invoke(id: String, change: GoalChange): Outcome<GoalDetail?> = writes.run {
        turn.withLock {
            when (val made = repository.change(id, change)) {
                is Outcome.Err -> made
                is Outcome.Ok -> {
                    val now = (repository.goal(id) as? Outcome.Ok)?.value
                    bus.changed(DataScope.Goals)
                    Outcome.Ok(now)
                }
            }
        }
    }
}

class DeleteGoal
@Inject
constructor(
    private val repository: GoalRepository,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(id: String): Outcome<Unit> = writes.run {
        repository.delete(id).also { if (it is Outcome.Ok) bus.changed(DataScope.Goals) }
    }
}
