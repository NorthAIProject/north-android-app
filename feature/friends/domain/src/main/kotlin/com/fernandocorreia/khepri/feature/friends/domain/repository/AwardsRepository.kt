package com.fernandocorreia.khepri.feature.friends.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.friends.domain.model.Award
import com.fernandocorreia.khepri.feature.friends.domain.model.Awards
import com.fernandocorreia.khepri.feature.friends.domain.model.PersonAwards

interface AwardsRepository {
    suspend fun awards(): Outcome<Awards>

    suspend fun awardsOf(handle: String): Outcome<PersonAwards>

    /** Earned, and not celebrated on any device. */
    suspend fun unseen(): Outcome<List<Award>>

    /** Says an award was celebrated, so no other device repeats it. The server takes it twice. */
    suspend fun markSeen(id: String): Outcome<Unit>
}
