package com.fernandocorreia.khepri.feature.today.ui.nudges

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.today.domain.model.Nudge
import com.fernandocorreia.khepri.feature.today.domain.model.Nudges
import com.fernandocorreia.khepri.feature.today.domain.repository.NudgeRepository
import kotlinx.coroutines.CompletableDeferred

/** The server's nudges: changes are recorded and made, unless [refusal] or [refusedList] says no. */
class FakeNudges(var list: Nudges = previewNudges) : NudgeRepository {
    val asked = mutableListOf<String>()
    var reads = 0
    var refusal: AppError? = null
    var refusedList: AppError? = null

    /** When set, changes wait for it. */
    var gate: CompletableDeferred<Unit>? = null

    /** When set, a read of the list has its answer and waits for this before giving it. */
    var readGate: CompletableDeferred<Unit>? = null

    override suspend fun nudges(): Outcome<Nudges> {
        reads++
        val answer = refusedList?.let { Outcome.Err(it) } ?: Outcome.Ok(list)
        readGate?.await()
        return answer
    }

    override suspend fun open(id: String): Outcome<Nudge> = change("open", id) { it.copy(unread = false) }

    override suspend fun read(id: String): Outcome<Unit> = change("read", id) { it.copy(unread = false) }.unit()

    override suspend fun dismiss(id: String): Outcome<Unit> = change("dismiss", id) { null }.unit()

    private suspend fun change(what: String, id: String, to: (Nudge) -> Nudge?): Outcome<Nudge> {
        asked += "$what $id"
        gate?.await()
        refusal?.let {
            return Outcome.Err(it)
        }
        val was = list.items.first { it.id == id }
        val items = list.items.mapNotNull { if (it.id == id) to(it) else it }
        list = Nudges(items, items.count { it.unread })
        return Outcome.Ok(to(was) ?: was)
    }

    private fun Outcome<Nudge>.unit(): Outcome<Unit> =
        when (this) {
            is Outcome.Ok -> Outcome.Ok(Unit)
            is Outcome.Err -> this
        }
}
