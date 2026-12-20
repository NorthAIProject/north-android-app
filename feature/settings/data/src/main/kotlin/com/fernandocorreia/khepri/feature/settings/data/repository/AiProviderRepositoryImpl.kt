package com.fernandocorreia.khepri.feature.settings.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.SettingsApi
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.core.network.apiCallUnit
import com.fernandocorreia.khepri.feature.settings.data.remote.toAiSettings
import com.fernandocorreia.khepri.feature.settings.data.remote.toRequest
import com.fernandocorreia.khepri.feature.settings.domain.model.AiKey
import com.fernandocorreia.khepri.feature.settings.domain.model.AiSettings
import com.fernandocorreia.khepri.feature.settings.domain.repository.AiProviderRepository
import javax.inject.Inject

/** As iOS `SettingsService.getAI`, `saveAI` and `removeAI`: nothing is stored, so there is nothing to clear. */
internal class AiProviderRepositoryImpl @Inject constructor(private val api: SettingsApi) : AiProviderRepository {
    override suspend fun aiSettings(): Outcome<AiSettings> =
        apiCall(map = { it.toAiSettings() }) { api.getAISettings() }

    override suspend fun saveAiKey(key: AiKey): Outcome<AiSettings> =
        apiCall(map = { it.toAiSettings() }) { api.saveAIProvider(key.toRequest()) }

    override suspend fun removeAiKey(): Outcome<Unit> = apiCallUnit { api.removeAIProvider() }
}
