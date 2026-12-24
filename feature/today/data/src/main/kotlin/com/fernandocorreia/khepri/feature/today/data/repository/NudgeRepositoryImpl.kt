package com.fernandocorreia.khepri.feature.today.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.NudgesApi
import com.fernandocorreia.khepri.core.api.model.BellNudgeDto
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.today.domain.model.Nudge
import com.fernandocorreia.khepri.feature.today.domain.model.Nudges
import com.fernandocorreia.khepri.feature.today.domain.repository.NudgeRepository
import javax.inject.Inject

/** iOS `NudgesService`. Opening sends no `from`: the server credits the bell unless a push tap says otherwise. */
internal class NudgeRepositoryImpl @Inject constructor(private val api: NudgesApi) : NudgeRepository {
    override suspend fun nudges(): Outcome<Nudges> =
        apiCall(map = { list -> Nudges(list.nudges.map { it.toNudge() }, list.unread) }) { api.listNudges() }

    override suspend fun open(id: String): Outcome<Nudge> = apiCall(map = { it.toNudge() }) { api.openNudge(id) }

    override suspend fun read(id: String): Outcome<Unit> = apiCall(map = {}) { api.readNudge(id) }

    override suspend fun dismiss(id: String): Outcome<Unit> = apiCall(map = {}) { api.dismissNudge(id) }

    private fun BellNudgeDto.toNudge() = Nudge(id, title, body, href, unread, createdAt)
}
