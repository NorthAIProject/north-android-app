package com.fernandocorreia.khepri.feature.coach.ui.memories

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.coach.domain.model.Memory
import com.fernandocorreia.khepri.feature.coach.domain.model.MemoryChange
import com.fernandocorreia.khepri.feature.coach.domain.model.MemoryList
import com.fernandocorreia.khepri.feature.coach.domain.model.MemoryUse
import com.fernandocorreia.khepri.feature.coach.domain.repository.MemoryRepository
import kotlinx.coroutines.CompletableDeferred

internal class FakeMemoryRepository : MemoryRepository {
    var list = sampleMemories()
    var loadFailure: AppError? = null
    var changeFailure: AppError? = null
    var loadGate: CompletableDeferred<Unit>? = null
    var changeGate: CompletableDeferred<Unit>? = null
    val changes = mutableListOf<MemoryChange>()
    var loads = 0

    override suspend fun memories(): Outcome<MemoryList> {
        loads++
        loadGate?.await()
        return loadFailure?.let { Outcome.Err(it) } ?: Outcome.Ok(list)
    }

    override suspend fun change(change: MemoryChange): Outcome<Unit> {
        changes += change
        changeGate?.await()
        changeFailure?.let {
            return Outcome.Err(it)
        }
        list = list.after(change)
        return Outcome.Ok(Unit)
    }

    private fun MemoryList.after(change: MemoryChange): MemoryList =
        when (change) {
            is MemoryChange.Keep -> {
                val kept = pending.filter { it.id == change.id }
                copy(pending = pending - kept.toSet(), remembered = kept + remembered)
            }
            is MemoryChange.Discard -> copy(pending = pending.filterNot { it.id == change.id })
            is MemoryChange.Forget -> copy(remembered = remembered.filterNot { it.id == change.id })
            is MemoryChange.Use ->
                copy(remembered = remembered.map { if (it.id == change.id) it.copy(use = change.use) else it })
            is MemoryChange.Add ->
                copy(
                    remembered =
                        listOf(
                            Memory("new", change.draft.category, change.draft.content.trim(), MemoryUse.WhenRelevant)
                        ) + remembered
                )
            is MemoryChange.Edit ->
                copy(
                    remembered =
                        remembered.map {
                            if (it.id == change.id)
                                it.copy(category = change.draft.category, content = change.draft.content)
                            else it
                        }
                )
        }
}

internal fun sampleMemories() =
    MemoryList(
        pending = listOf(Memory("p1", "schedule", "Trains before work, around 6:30", MemoryUse.WhenRelevant)),
        remembered =
            listOf(
                Memory("m1", "injury", "Left knee: no deep squats since the 2024 meniscus repair", MemoryUse.Always),
                Memory(
                    "m2",
                    "equipment",
                    "Has a pair of adjustable dumbbells up to 24 kg at home",
                    MemoryUse.WhenRelevant,
                ),
                Memory("m3", "preference", "Would rather not be asked about weight", MemoryUse.Never),
            ),
        categories =
            listOf("preference", "constraint", "habit", "injury", "equipment", "schedule", "coaching", "general"),
    )
