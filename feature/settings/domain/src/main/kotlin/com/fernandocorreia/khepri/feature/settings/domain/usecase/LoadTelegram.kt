package com.fernandocorreia.khepri.feature.settings.domain.usecase

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.model.TelegramSettings
import com.fernandocorreia.khepri.feature.settings.domain.repository.TelegramRepository
import javax.inject.Inject

class LoadTelegram @Inject constructor(private val repository: TelegramRepository) {
    suspend operator fun invoke(): Outcome<TelegramSettings> = repository.telegram()
}
