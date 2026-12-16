package com.fernandocorreia.khepri.feature.coach.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.MemoriesApi
import com.fernandocorreia.khepri.core.api.model.MemoryToggleRequestDto
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.core.network.apiCallUnit
import com.fernandocorreia.khepri.feature.coach.data.remote.toMemoryList
import com.fernandocorreia.khepri.feature.coach.data.remote.toRequest
import com.fernandocorreia.khepri.feature.coach.domain.model.MemoryChange
import com.fernandocorreia.khepri.feature.coach.domain.model.MemoryList
import com.fernandocorreia.khepri.feature.coach.domain.model.MemoryUse
import com.fernandocorreia.khepri.feature.coach.domain.repository.MemoryRepository
import javax.inject.Inject

internal class MemoryRepositoryImpl @Inject constructor(private val api: MemoriesApi) : MemoryRepository {
    override suspend fun memories(): Outcome<MemoryList> = apiCall(map = { it.toMemoryList() }) { api.listMemories() }

    override suspend fun change(change: MemoryChange): Outcome<Unit> =
        when (change) {
            is MemoryChange.Add -> apiCall(map = {}) { api.createMemory(change.draft.toRequest()) }
            is MemoryChange.Edit -> apiCall(map = {}) { api.updateMemory(change.id, change.draft.toRequest()) }
            is MemoryChange.Keep -> apiCall(map = {}) { api.approveMemory(change.id) }
            is MemoryChange.Discard -> apiCall(map = {}) { api.rejectMemory(change.id) }
            is MemoryChange.Use -> apiCall(map = {}) { use(change.id, change.use) }
            is MemoryChange.Forget -> apiCallUnit { api.deleteMemory(change.id) }
        }

    // Setting either flag clears the other, and clearing excluded clears both.
    private suspend fun use(id: String, use: MemoryUse) =
        when (use) {
            MemoryUse.Always -> api.setMemoryPinned(id, MemoryToggleRequestDto(true))
            MemoryUse.Never -> api.setMemoryExcluded(id, MemoryToggleRequestDto(true))
            MemoryUse.WhenRelevant -> api.setMemoryExcluded(id, MemoryToggleRequestDto(false))
        }
}
