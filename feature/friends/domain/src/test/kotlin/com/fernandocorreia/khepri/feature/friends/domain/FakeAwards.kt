package com.fernandocorreia.khepri.feature.friends.domain

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.friends.domain.model.Award
import com.fernandocorreia.khepri.feature.friends.domain.model.Awards
import com.fernandocorreia.khepri.feature.friends.domain.model.PersonAwards
import com.fernandocorreia.khepri.feature.friends.domain.repository.AwardsRepository
import kotlinx.coroutines.CompletableDeferred

/** The server's side: what is unseen, until it is told. */
internal class FakeAwards(
    private val awards: Awards = Awards(emptyList(), emptyList(), challenge = null, handle = null),
    var unseen: List<Award> = emptyList(),
) : AwardsRepository {
    val marked = mutableListOf<String>()
    var reads = 0
    var marksStarted = 0
    var awardsRefusal: AppError? = null
    var unseenRefusal: AppError? = null
    val markRefusals = mutableMapOf<String, AppError>()

    /** When set, an answer is what it was when asked, and waits for it. */
    var unseenGate: CompletableDeferred<Unit>? = null
    var markGate: CompletableDeferred<Unit>? = null

    override suspend fun awards(): Outcome<Awards> = awardsRefusal?.let { Outcome.Err(it) } ?: Outcome.Ok(awards)

    override suspend fun awardsOf(handle: String): Outcome<PersonAwards> = error("not asked")

    override suspend fun unseen(): Outcome<List<Award>> {
        reads += 1
        val answer = unseenRefusal?.let { Outcome.Err(it) } ?: Outcome.Ok(unseen)
        unseenGate?.await()
        return answer
    }

    override suspend fun markSeen(id: String): Outcome<Unit> {
        marksStarted += 1
        markGate?.await()
        markRefusals[id]?.let {
            return Outcome.Err(it)
        }
        marked += id
        unseen = unseen.filter { it.id != id }
        return Outcome.Ok(Unit)
    }
}
