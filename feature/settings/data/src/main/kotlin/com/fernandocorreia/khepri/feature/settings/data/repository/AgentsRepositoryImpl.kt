package com.fernandocorreia.khepri.feature.settings.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.SettingsApi
import com.fernandocorreia.khepri.core.api.model.CreateConnectionRequestDto
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.core.network.apiCallUnit
import com.fernandocorreia.khepri.feature.settings.data.remote.toAgentActivity
import com.fernandocorreia.khepri.feature.settings.data.remote.toAgentConnections
import com.fernandocorreia.khepri.feature.settings.data.remote.toCreatedAgent
import com.fernandocorreia.khepri.feature.settings.data.remote.toRequestKind
import com.fernandocorreia.khepri.feature.settings.domain.model.AgentActivity
import com.fernandocorreia.khepri.feature.settings.domain.model.AgentConnections
import com.fernandocorreia.khepri.feature.settings.domain.model.AgentKind
import com.fernandocorreia.khepri.feature.settings.domain.model.CreatedAgent
import com.fernandocorreia.khepri.feature.settings.domain.repository.AgentsRepository
import com.fernandocorreia.khepri.feature.settings.domain.repository.UNKNOWN_VALUE
import com.fernandocorreia.khepri.feature.settings.domain.repository.UnknownField
import javax.inject.Inject

/** As iOS `SettingsService`'s connection calls: nothing is stored, so there is nothing to clear. */
internal class AgentsRepositoryImpl @Inject constructor(private val api: SettingsApi) : AgentsRepository {
    override suspend fun connections(): Outcome<AgentConnections> =
        apiCall(map = { it.toAgentConnections() }) { api.listConnections() }

    override suspend fun create(name: String, kind: AgentKind): Outcome<CreatedAgent> {
        val wire =
            kind.toRequestKind()
                ?: return Outcome.Err(
                    AppError.FieldValidation(UNKNOWN_VALUE, mapOf(UnknownField.AGENT_KIND to UNKNOWN_VALUE))
                )
        return apiCall(map = { it.toCreatedAgent() }) { api.createConnection(CreateConnectionRequestDto(name, wire)) }
    }

    override suspend fun revoke(id: String): Outcome<Unit> = apiCallUnit { api.revokeConnection(id) }

    override suspend fun activity(): Outcome<List<AgentActivity>> =
        apiCall(map = { list -> list.executions.map { it.toAgentActivity() } }) { api.listActivity() }
}
