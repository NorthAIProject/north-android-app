package com.fernandocorreia.khepri.feature.settings.domain.usecase

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.model.AiSettings
import com.fernandocorreia.khepri.feature.settings.domain.repository.AiProviderRepository
import javax.inject.Inject

class LoadAiSettings @Inject constructor(private val repository: AiProviderRepository) {
    suspend operator fun invoke(): Outcome<AiSettings> = repository.aiSettings()
}
