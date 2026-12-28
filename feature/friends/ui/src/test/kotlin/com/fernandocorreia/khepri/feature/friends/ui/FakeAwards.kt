package com.fernandocorreia.khepri.feature.friends.ui

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.friends.domain.model.Award
import com.fernandocorreia.khepri.feature.friends.domain.model.Awards
import com.fernandocorreia.khepri.feature.friends.domain.model.PersonAwards
import com.fernandocorreia.khepri.feature.friends.domain.repository.AwardsRepository
import com.fernandocorreia.khepri.feature.friends.ui.awards.previewAwards
import com.fernandocorreia.khepri.feature.friends.ui.awards.previewFirstWorkout
import com.fernandocorreia.khepri.feature.friends.ui.awards.previewPersonAwards
import kotlinx.coroutines.CompletableDeferred

class FakeAwards : AwardsRepository {
    val asked = mutableListOf<String>()
    var mine: Awards = previewAwards
    var theirs: PersonAwards = previewPersonAwards
    var fresh: List<Award> = listOf(previewFirstWorkout)
    var refusal: AppError? = null

    /** Holds what is asked for your awards until completed. */
    var gate: CompletableDeferred<Unit>? = null

    private fun <T> answer(name: String, value: T): Outcome<T> {
        asked += name
        return refusal?.let { Outcome.Err(it) } ?: Outcome.Ok(value)
    }

    override suspend fun awards(): Outcome<Awards> {
        gate?.await()
        return answer("awards", mine)
    }

    override suspend fun awardsOf(handle: String) = answer("awards of $handle", theirs)

    override suspend fun unseen() = answer("unseen", fresh)

    override suspend fun markSeen(id: String) = answer("seen $id", Unit)
}
