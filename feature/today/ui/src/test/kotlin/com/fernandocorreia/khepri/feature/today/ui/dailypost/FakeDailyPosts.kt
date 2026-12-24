package com.fernandocorreia.khepri.feature.today.ui.dailypost

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.today.domain.model.DailyPosts
import com.fernandocorreia.khepri.feature.today.domain.repository.DailyPostRepository
import kotlinx.coroutines.CompletableDeferred

/** The server's posts: kudos are recorded and kept, unless [refusal] says no. */
class FakeDailyPosts(var list: DailyPosts = previewPosts) : DailyPostRepository {
    val asked = mutableListOf<Pair<String, Boolean>>()
    var reads = 0
    var refusal: AppError? = null
    var refusedList: AppError? = null

    /** When set, this many kudos are taken and the next is refused for want of a connection. */
    var refuseAfter: Int? = null

    /** When set, kudos wait for it. */
    var gate: CompletableDeferred<Unit>? = null

    /** When set, a read has its answer and waits for this before giving it. */
    var readGate: CompletableDeferred<Unit>? = null

    override suspend fun posts(): Outcome<DailyPosts> {
        reads++
        val answer = refusedList?.let { Outcome.Err(it) } ?: Outcome.Ok(list)
        readGate?.await()
        return answer
    }

    override suspend fun kudos(id: String, given: Boolean): Outcome<Unit> {
        asked += id to given
        gate?.await()
        val error = refusal ?: AppError.Network(interrupted = false).takeIf { refuseAfter == 0 }
        refuseAfter = refuseAfter?.minus(1)
        if (error != null) return Outcome.Err(error)
        list =
            DailyPosts(
                list.today?.let { if (it.id == id) it.withKudos(given) else it },
                list.earlier.map { if (it.id == id) it.withKudos(given) else it },
            )
        return Outcome.Ok(Unit)
    }
}
