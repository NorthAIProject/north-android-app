package com.fernandocorreia.khepri.feature.coach.ui.decisions

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.coach.domain.model.Decision
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionCalibration
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionDraft
import com.fernandocorreia.khepri.feature.coach.domain.repository.DecisionRepository
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred

internal class FakeDecisionRepository : DecisionRepository {
    var list = listOf(sampleDecision())
    var calibration: Outcome<DecisionCalibration> = Outcome.Ok(DecisionCalibration(4, 2, 1))
    var listFailure: AppError? = null
    var oneFailure: AppError? = null
    var saveFailure: AppError? = null
    var deleteFailure: AppError? = null
    var saveGate: CompletableDeferred<Unit>? = null
    val saves = mutableListOf<Pair<String?, DecisionDraft>>()
    val deletes = mutableListOf<String>()
    var loads = 0

    override suspend fun decisions(): Outcome<List<Decision>> {
        loads++
        return listFailure?.let { Outcome.Err(it) } ?: Outcome.Ok(list)
    }

    override suspend fun decision(id: String): Outcome<Decision> =
        oneFailure?.let { Outcome.Err(it) }
            ?: list.firstOrNull { it.id == id }?.let { Outcome.Ok(it) }
            ?: Outcome.Err(AppError.NotFound("gone"))

    override suspend fun calibration(): Outcome<DecisionCalibration> = calibration

    override suspend fun create(draft: DecisionDraft): Outcome<Unit> = save(null, draft)

    override suspend fun update(id: String, draft: DecisionDraft): Outcome<Unit> = save(id, draft)

    override suspend fun delete(id: String): Outcome<Unit> {
        deletes += id
        deleteFailure?.let {
            return Outcome.Err(it)
        }
        list = list.filterNot { it.id == id }
        return Outcome.Ok(Unit)
    }

    private suspend fun save(id: String?, draft: DecisionDraft): Outcome<Unit> {
        saves += id to draft
        saveGate?.await()
        saveFailure?.let {
            return Outcome.Err(it)
        }
        val saved =
            sampleDecision().copy(id = id ?: "new", title = draft.title, outcome = draft.outcome, held = draft.held)
        list = if (id == null) listOf(saved) + list else list.map { if (it.id == id) saved else it }
        return Outcome.Ok(Unit)
    }
}

internal fun sampleDecision() =
    Decision(
        id = "d1",
        title = "Run the half in December or March",
        options = "December: sooner, colder. March: more base.",
        rationale = "The knee needs the extra weeks.",
        outcome = "",
        decidedAt = Instant.parse("2026-09-20T12:00:00Z"),
        held = null,
    )
