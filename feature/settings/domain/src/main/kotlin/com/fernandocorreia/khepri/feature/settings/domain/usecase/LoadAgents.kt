package com.fernandocorreia.khepri.feature.settings.domain.usecase

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.model.AgentConnections
import com.fernandocorreia.khepri.feature.settings.domain.repository.AgentsRepository
import javax.inject.Inject

class LoadAgents @Inject constructor(private val repository: AgentsRepository) {
    suspend operator fun invoke(): Outcome<AgentConnections> = repository.connections()
}
