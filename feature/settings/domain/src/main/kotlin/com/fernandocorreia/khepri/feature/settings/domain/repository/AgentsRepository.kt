package com.fernandocorreia.khepri.feature.settings.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.model.AgentActivity
import com.fernandocorreia.khepri.feature.settings.domain.model.AgentConnections
import com.fernandocorreia.khepri.feature.settings.domain.model.AgentKind
import com.fernandocorreia.khepri.feature.settings.domain.model.CreatedAgent

/** Agents connected over MCP and what they did. Live calls only; a token is answered once and never stored. */
interface AgentsRepository {
    suspend fun connections(): Outcome<AgentConnections>

    /** [kind] must not be [AgentKind.Unknown]. */
    suspend fun create(name: String, kind: AgentKind): Outcome<CreatedAgent>

    suspend fun revoke(id: String): Outcome<Unit>

    suspend fun activity(): Outcome<List<AgentActivity>>
}
