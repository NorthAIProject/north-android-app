package com.fernandocorreia.khepri.feature.crews.domain.repository

import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.crews.domain.model.Challenge
import com.fernandocorreia.khepri.feature.crews.domain.model.Crew
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewBoard
import kotlinx.coroutines.flow.Flow

/**
 * Your crews. The list is kept, to reach a crew without a network; a board is not: it is what other people did today. A
 * crew you are not in does not exist.
 */
interface CrewsRepository {
    /** The list as it was last read. */
    fun observe(): Flow<Cached<List<Crew>>?>

    suspend fun crews(): Outcome<List<Crew>>

    /** Not safe to repeat: each call makes a crew. */
    suspend fun create(name: String): Outcome<Crew>

    /** The crew behind a join link. */
    suspend fun preview(code: String): Outcome<Crew>

    /** Safe to repeat. */
    suspend fun join(code: String): Outcome<Crew>

    suspend fun board(crewId: String): Outcome<CrewBoard>

    /** Your own id leaves; another member's removes them. */
    suspend fun remove(crewId: String, memberId: String): Outcome<Unit>

    /** Null takes the challenge away. */
    suspend fun setChallenge(crewId: String, challenge: Challenge?): Outcome<Unit>

    /** Everywhere, not only in the crew. */
    suspend fun block(personId: String): Outcome<Unit>
}
