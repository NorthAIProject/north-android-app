package com.fernandocorreia.khepri.feature.crews.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.BlocksApi
import com.fernandocorreia.khepri.core.api.endpoint.CrewsApi
import com.fernandocorreia.khepri.core.api.model.CreateCrewRequestDto
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.core.network.apiCallUnit
import com.fernandocorreia.khepri.feature.crews.data.remote.toBoard
import com.fernandocorreia.khepri.feature.crews.data.remote.toCrew
import com.fernandocorreia.khepri.feature.crews.data.remote.toDto
import com.fernandocorreia.khepri.feature.crews.domain.model.Challenge
import com.fernandocorreia.khepri.feature.crews.domain.model.Crew
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewBoard
import com.fernandocorreia.khepri.feature.crews.domain.repository.CrewsRepository
import javax.inject.Inject

/** iOS `CrewsService`. */
internal class CrewsRepositoryImpl @Inject constructor(private val crews: CrewsApi, private val blocks: BlocksApi) :
    CrewsRepository {
    override suspend fun crews(): Outcome<List<Crew>> =
        apiCall(map = { list -> list.crews.map { it.toCrew() } }) { crews.listCrews() }

    override suspend fun create(name: String): Outcome<Crew> =
        apiCall(map = { it.toCrew() }) { crews.createCrew(CreateCrewRequestDto(name)) }

    override suspend fun preview(code: String): Outcome<Crew> =
        apiCall(map = { it.toCrew() }) { crews.previewCrew(code) }

    override suspend fun join(code: String): Outcome<Crew> = apiCall(map = { it.toCrew() }) { crews.joinCrew(code) }

    override suspend fun board(crewId: String): Outcome<CrewBoard> =
        apiCall(map = { it.toBoard() }) { crews.getCrewBoard(crewId) }

    override suspend fun remove(crewId: String, memberId: String): Outcome<Unit> = apiCallUnit {
        crews.removeCrewMember(crewId, memberId)
    }

    override suspend fun setChallenge(crewId: String, challenge: Challenge?): Outcome<Unit> =
        if (challenge == null) apiCallUnit { crews.clearCrewChallenge(crewId) }
        else apiCall(map = {}) { crews.setCrewChallenge(crewId, challenge.toDto()) }

    override suspend fun block(personId: String): Outcome<Unit> = apiCallUnit { blocks.block(personId) }
}
