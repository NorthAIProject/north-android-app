package com.fernandocorreia.khepri.feature.coach.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.coach.domain.model.Decision
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionDraft
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionLog
import com.fernandocorreia.khepri.feature.coach.domain.repository.DecisionRepository
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** The list and its calibration side by side; a calibration that fails is left out, a list that fails fails. */
class LoadDecisions @Inject constructor(private val repository: DecisionRepository) {
    suspend operator fun invoke(): Outcome<DecisionLog> = coroutineScope {
        val calibration = async { repository.calibration() }
        when (val list = repository.decisions()) {
            is Outcome.Ok -> Outcome.Ok(DecisionLog(list.value, (calibration.await() as? Outcome.Ok)?.value))
            is Outcome.Err -> list.also { calibration.cancel() }
        }
    }
}

class LoadDecision @Inject constructor(private val repository: DecisionRepository) {
    suspend operator fun invoke(id: String): Outcome<Decision> = repository.decision(id)
}

/** A new decision when [id] is null, else an edit. The list hears of it through [DataScope.Decisions]. */
class SaveDecision
@Inject
constructor(
    private val repository: DecisionRepository,
    private val writes: AccountWrites,
    private val bus: DataChangeBus,
) {
    suspend operator fun invoke(id: String?, draft: DecisionDraft): Outcome<Unit> = writes.run {
        val saved = if (id == null) repository.create(draft) else repository.update(id, draft)
        saved.also { if (it is Outcome.Ok) bus.changed(DataScope.Decisions) }
    }
}

class DeleteDecision
@Inject
constructor(
    private val repository: DecisionRepository,
    private val writes: AccountWrites,
    private val bus: DataChangeBus,
) {
    suspend operator fun invoke(id: String): Outcome<Unit> = writes.run {
        repository.delete(id).also { if (it is Outcome.Ok) bus.changed(DataScope.Decisions) }
    }
}
